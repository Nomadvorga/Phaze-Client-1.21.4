package vorga.phazeclient.implement.features.modules.hud;

import com.mojang.blaze3d.platform.GlStateManager;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import org.lwjgl.opengl.GL11C;
import vorga.phazeclient.api.system.hud.Render2DState;

import java.util.Arrays;

/** Real GPU regression for repeated atlas rectangles, wrap edges and reload ownership. */
public final class MinimapSurfaceClientTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext context) {
        context.waitFor(client -> client.getOverlay() == null);
        context.runOnClient(client -> {
            int[] stores = { GL11C.GL_UNPACK_ROW_LENGTH, GL11C.GL_UNPACK_SKIP_PIXELS, GL11C.GL_UNPACK_SKIP_ROWS,
                    GL11C.GL_UNPACK_ALIGNMENT, GL11C.GL_PACK_ROW_LENGTH, GL11C.GL_PACK_SKIP_PIXELS,
                    GL11C.GL_PACK_SKIP_ROWS, GL11C.GL_PACK_ALIGNMENT };
            int[] oldStores = Arrays.stream(stores).map(GL11C::glGetInteger).toArray();
            int checks = 0;
            try (Render2DState state = Render2DState.capture()) {
                GlStateManager._pixelStore(GL11C.GL_PACK_ROW_LENGTH, 0);
                GlStateManager._pixelStore(GL11C.GL_PACK_SKIP_PIXELS, 0);
                GlStateManager._pixelStore(GL11C.GL_PACK_SKIP_ROWS, 0);
                var field = MinimapSurface.class.getDeclaredField("texture");
                field.setAccessible(true);
                var dirty = MinimapSurface.class.getDeclaredMethod("markDirty", int.class, int.class);
                dirty.setAccessible(true);
                var upload = MinimapSurface.class.getDeclaredMethod("uploadChanges");
                upload.setAccessible(true);
                MinimapSurface surface = new MinimapSurface();
                for (int generation = 0; generation < 3; generation++) {
                    NativeImageBackedTexture texture = new NativeImageBackedTexture(512, 512, false);
                    NativeImage image = texture.getImage();
                    int[] expected = new int[512 * 512];
                    Arrays.fill(expected, 0xFF151821);
                    image.fillRect(0, 0, 512, 512, expected[0]);
                    client.getTextureManager().registerTexture(Identifier.of("phaze", "dynamic/minimap"), texture);
                    field.set(surface, texture);
                    try {
                        texture.upload();
                        try (NativeImage downloaded = new NativeImage(512, 512, false)) {
                            for (int frame = 0; frame < 16; frame++) {
                                int row = (frame * 7) & 31;
                                int[] columns = frame == 15 ? java.util.stream.IntStream.range(0, 32).toArray()
                                        : new int[] {0, 1, 4, 31};
                                for (int col : columns) {
                                    int color = 0xFF102030 + generation * 0x10000 + frame * 0x100 + col;
                                    image.fillRect(col * 16, row * 16, 16, 16, color);
                                    for (int y = row * 16; y < row * 16 + 16; y++)
                                        Arrays.fill(expected, y * 512 + col * 16, y * 512 + col * 16 + 16, color);
                                    dirty.invoke(surface, col == 31 ? -1 : col, row);
                                }
                                upload.invoke(surface); // Actual production rectangle uploader, never a substitute.
                                upload.invoke(surface); // No pending tiles must leave existing GPU pixels unchanged.
                                texture.bindTexture();
                                downloaded.loadFromTextureImage(0, false);
                                for (int y = 0; y < 512; y++) for (int x = 0; x < 512; x++) {
                                    if (downloaded.getColorArgb(x, y) != expected[y * 512 + x])
                                        throw new AssertionError("Minimap atlas differs at generation=" + generation
                                                + " frame=" + frame + " x=" + x + " y=" + y);
                                    checks++;
                                }
                                if (image.getColorArgb(0, row * 16) != expected[row * 16 * 512])
                                    throw new AssertionError("Upload retired or changed the resident CPU atlas");
                            }
                        }
                    } finally {
                        surface.reset(client); // Actual texture manager disposal and reset of dirty/world references.
                    }
                    if (texture.getImage() != null || field.get(surface) != null)
                        throw new AssertionError("Minimap reset must retire the old image and texture owner");
                    surface.reset(client); // Repeated lifecycle cleanup must be harmless.
                }
                System.out.println("Minimap repeated upload GPU checks passed: " + checks + " (3 generations,48 flushes)");
            } catch (ReflectiveOperationException failure) {
                throw new AssertionError("Cannot exercise production minimap upload", failure);
            } finally {
                for (int i = 0; i < stores.length; i++) GlStateManager._pixelStore(stores[i], oldStores[i]);
            }
        });
    }
}
