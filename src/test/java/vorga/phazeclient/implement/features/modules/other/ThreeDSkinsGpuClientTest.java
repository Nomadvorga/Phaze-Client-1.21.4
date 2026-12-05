package vorga.phazeclient.implement.features.modules.other;

import com.mojang.blaze3d.systems.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import vorga.phazeclient.api.system.hud.Render2DState;

/** Explicit client/GPU positive control; not part of the normal game-test suite. */
public final class ThreeDSkinsGpuClientTest implements FabricClientGameTest {
    private static final Identifier SKIN = Identifier.of("phaze", "three_d_skins_gpu_fixture");
    private static final int SIZE = 96;

    @Override
    public void runTest(ClientGameTestContext context) {
        context.waitFor(client -> client.getOverlay() == null);
        context.runOnClient(this::verifyMeshReadback);
    }

    private void verifyMeshReadback(MinecraftClient client) {
        ThreeDSkinsVoxelizer.clearCache();
        NativeImage source = new NativeImage(64, 64, true);
        source.fillRect(0, 0, 64, 64, 0);
        for (int v = 0; v < 64; v++) for (int u = 0; u < 64; u++) {
            if (((u + v) & 1) == 0) source.setColorArgb(u, v, 0xFFFF35C5);
        }
        ThreeDSkinsVoxelizer.capture(SKIN, source);
        var texture = new NativeImageBackedTexture(source);
        client.getTextureManager().registerTexture(SKIN, texture);

        SimpleFramebuffer target = new SimpleFramebuffer(SIZE, SIZE, true);
        try (BufferAllocator allocator = new BufferAllocator(1 << 20);
             Render2DState saved = Render2DState.capture()) {
            var baked = ThreeDSkinsVoxelizer.get(SKIN);
            check(baked != null && baked.hat.size() > 6, "captured live skin yields a shell and exposed geometry");

            target.setClearColor(0, 0, 0, 0);
            RenderSystem.disableScissor();
            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.depthMask(true);
            target.beginWrite(true);
            target.clear();
            target.beginWrite(true);
            RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(-1, 1, -1, 1, -10, 10), ProjectionType.ORTHOGRAPHIC);
            RenderSystem.getModelViewStack().identity();
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.disableDepthTest();
            RenderSystem.disableCull();

            MatrixStack matrices = new MatrixStack();
            SkinLayerPose.apply(matrices, SkinLayerPose.HEAD, false, false);
            // The menu has no world lightmap: use vanilla's emissive entity layer
            // for this geometry/texture-upload positive control, not a lighting test.
            RenderLayer layer = RenderLayer.getEntityTranslucentEmissive(SKIN);
            BufferBuilder buffer = new BufferBuilder(allocator, layer.getDrawMode(), layer.getVertexFormat());
            baked.hat.render(matrices.peek(), buffer, 0x00F000F0, OverlayTexture.DEFAULT_UV, -1);
            try (var built = buffer.end()) {
                layer.startDrawing();
                try {
                    // Vanilla entity layers bind the main framebuffer during setup.
                    // Rebind our target after setup, before submitting the native mesh.
                    target.beginWrite(true);
                    BufferRenderer.drawWithGlobalProgram(built);
                } finally {
                    layer.endDrawing();
                }
            }
            target.endWrite();

            try (NativeImage pixels = new NativeImage(SIZE, SIZE, false)) {
                // NativeImage reads the bound texture at a mip level, not a texture ID.
                RenderSystem.bindTexture(target.getColorAttachment());
                pixels.loadFromTextureImage(0, false);
                int colored = 0;
                int alphaPixels = 0;
                for (int y = 0; y < SIZE; y++) for (int x = 0; x < SIZE; x++) {
                    int argb = pixels.getColorArgb(x, y);
                    if ((argb >>> 24) != 0) alphaPixels++;
                    if (((argb >>> 24) & 255) != 0 && (argb & 0x00FFFFFF) != 0) colored++;
                }
                check(colored > 8, "offscreen GPU readback contains rendered skin-shell pixels; colored=" + colored
                        + ", alphaPixels=" + alphaPixels);
                System.out.println("3D Skins GPU readback passed: coloredPixels=" + colored);
            }
        } finally {
            target.delete();
            client.getTextureManager().destroyTexture(SKIN);
            ThreeDSkinsVoxelizer.clearCache();
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
