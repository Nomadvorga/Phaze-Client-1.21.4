package vorga.phazeclient.implement.menu;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.util.Identifier;
import org.lwjgl.system.MemoryUtil;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.lwjgl.opengl.GL11C.*;
import static org.lwjgl.opengl.GL13C.*;
import static org.lwjgl.opengl.GL15C.glBindBuffer;
import static org.lwjgl.opengl.GL21C.*;

/** Run only in an isolated game-test directory; this class owns and removes its ZIP fixture. */
public final class PanoramaTextureClientTest implements FabricClientGameTest {
    private int checks;

    @Override
    public void runTest(ClientGameTestContext context) {
        context.waitFor(client -> client.getOverlay() == null);
        context.runOnClient(this::verifyImmutablePreview);
        Path fixture = context.computeOnClient(client -> createFixture());
        String id = "custom:" + fixture.getFileName().toString().toLowerCase(Locale.ROOT);
        try {
            Snapshot initial = context.computeOnClient(client -> {
                MenuPanoramaRegistry.reload();
                var panorama = MenuPanoramaRegistry.findById(id);
                check(panorama.isCustom(), "fixture is discovered");
                // Reproduce bootstrap discovery without a registered preview. Startup tasks
                // must repair that state even if the descriptor already exists.
                int oldPreview = client.getTextureManager().getTexture(panorama.previewTexture()).getGlId();
                client.getTextureManager().destroyTexture(panorama.previewTexture());
                check(!glIsTexture(oldPreview), "destroying the preview frees its GL allocation");
                setField(panorama, "previewTexture", null);
                MenuPanoramaRegistry.startupTextureTasks().forEach(Runnable::run);
                return snapshot(client, id, 0);
            });
            context.runOnClient(client -> {
                MenuPanoramaRegistry.reload();
                verifySame(client, id, initial, "unchanged archive scan");
            });
            for (int cycle = 0; cycle < 2; cycle++) {
                var reload = context.computeOnClient(MinecraftClient::reloadResources);
                context.waitFor(client -> reload.isDone() && client.getOverlay() == null);
                check(!reload.isCompletedExceptionally(), "real pack reload succeeds");
                context.runOnClient(client -> verifySame(client, id, initial, "resource-pack reload"));
            }
            Snapshot changed = context.computeOnClient(client -> {
                rewriteFixture(fixture, 1, false);
                MenuPanoramaRegistry.reload();
                check(initial.closed(),
                        "file changes release the previous preview and cubemap");
                Snapshot replacement = snapshot(client, id, 1);
                check(replacement.descriptor != initial.descriptor, "file changes replace the descriptor");
                return replacement;
            });
            context.runOnClient(client -> {
                rewriteFixture(fixture, 2, true);
                MenuPanoramaRegistry.reload();
                check(changed.closed(),
                        "replacement closes the previous resources before a decode failure");
                var broken = MenuPanoramaRegistry.findById(id);
                broken.getRenderer().prepareTextures(client);
                check(Boolean.TRUE.equals(field(broken, "faceLoadAttempted")), "failed face decode finishes its attempt");
                check(Boolean.FALSE.equals(field(broken, "facesLoaded")) && field(broken, "faceTextures") == null,
                        "partial decode failure retains no cubemap");
                assertNoCpuCopies(broken);
                for (int retry = 0; retry < 3; retry++) {
                    check(!MenuPanoramaRegistry.prepareDynamicCubeMap(client, (Identifier) field(broken, "cubeMapBase")),
                            "unchanged invalid archive is not repeatedly decoded");
                }
                rewriteFixture(fixture, 3, false);
                MenuPanoramaRegistry.reload();
                Snapshot recovered = snapshot(client, id, 3);
                var staleTasks = MenuPanoramaRegistry.startupTextureTasks();
                try {
                    Files.delete(fixture);
                } catch (IOException error) { throw new AssertionError(error); }
                MenuPanoramaRegistry.reload();
                check(recovered.closed(),
                        "external file deletion closes all GPU resources");
                check(!MenuPanoramaRegistry.findById(id).isCustom(), "external deletion removes the descriptor");
                // A task captured before deletion cannot resurrect that archive's textures.
                staleTasks.forEach(Runnable::run);
                check(field(recovered.descriptor, "faceTextures") == null,
                        "closed descriptor cannot re-upload pixels");
                check(glGetError() == GL_NO_ERROR, "panorama lifecycle leaves no GL errors");
            });
        } finally {
            context.runOnClient(client -> {
                try { Files.deleteIfExists(fixture); }
                catch (IOException error) { throw new AssertionError(error); }
                MenuPanoramaRegistry.reload();
            });
        }
        System.out.println("Panorama texture lifecycle checks passed: " + checks);
    }

    private void verifyImmutablePreview(MinecraftClient client) {
        Identifier id = Identifier.of("phaze", "test/panorama-preview");
        NativeImage image = new NativeImage(8, 8, false);
        image.fillRect(0, 0, 8, 8, 0xFF4F9D76);
        image.setColorArgb(0, 0, 0xFF4F9D76);
        PanoramaTexture texture = new PanoramaTexture(image);
        int gpu = texture.getGlId();
        try {
            assertImageClosed(image, "successful preview upload releases native pixels");
            assertNoCpuCopies(texture);
            check(texture.getImage() == null && glIsTexture(gpu), "preview retains only GPU pixels");
            int previous = glGetInteger(GL_TEXTURE_BINDING_2D);
            ByteBuffer pixels = MemoryUtil.memAlloc(8 * 8 * 4);
            try (PixelPackState ignored = new PixelPackState()) {
                glBindTexture(GL_TEXTURE_2D, gpu);
                glGetTexImage(GL_TEXTURE_2D, 0, GL_RGBA, GL_UNSIGNED_BYTE, pixels);
                check((pixels.get(0) & 255) == 0x4F && (pixels.get(1) & 255) == 0x9D
                                && (pixels.get(2) & 255) == 0x76 && (pixels.get(3) & 255) == 0xFF,
                        "GPU preview contains the pixels after its CPU image closes");
            } finally {
                glBindTexture(GL_TEXTURE_2D, previous);
                MemoryUtil.memFree(pixels);
            }
        } finally { texture.close(); }
        texture.close();
        check(!glIsTexture(gpu), "double close safely releases a GPU-only preview");

        // Exercise vanilla shutdown independently of the real client's TextureManager.
        TextureManager manager = new TextureManager(client.getResourceManager());
        PanoramaTexture managed = new PanoramaTexture(new NativeImage(8, 8, false));
        int managedGpu = managed.getGlId();
        try {
            manager.registerTexture(id, managed);
        } finally { manager.close(); }
        manager.close();
        check(!glIsTexture(managedGpu), "TextureManager shutdown releases immutable panorama previews");
    }

    private Snapshot snapshot(MinecraftClient client, String id, int seed) {
        var descriptor = MenuPanoramaRegistry.findById(id);
        descriptor.getRenderer().prepareTextures(client);
        Identifier[] ids = (Identifier[]) field(descriptor, "faceTextureIds");
        var registered = (PanoramaTexture) client.getTextureManager().getTexture(descriptor.previewTexture());
        check(registered.getImage() == null && descriptor.hasPreviewTexture(), "preview is GPU-only");
        check(Boolean.TRUE.equals(field(descriptor, "facesLoaded")), "all six faces finish uploading");
        assertNoCpuCopies(descriptor);
        var faces = (Object[]) field(descriptor, "faceTextures");
        int[] textures = new int[6];
        for (int face = 0; face < 6; face++) {
            var texture = (PanoramaTexture) client.getTextureManager().getTexture(ids[face]);
            check(texture == faces[face] && texture.getImage() == null, "face is registered without CPU pixels");
            textures[face] = texture.getGlId();
            verifyFacePixels(textures[face], face, seed);
        }
        return new Snapshot(descriptor, faces, registered, textures, registered.getGlId());
    }

    private void verifySame(MinecraftClient client, String id, Snapshot previous, String trigger) {
        Snapshot current = snapshot(client, id, 0);
        check(current.descriptor == previous.descriptor && current.faces == previous.faces
                        && current.preview == previous.preview && current.previewGpu == previous.previewGpu
                        && java.util.Arrays.equals(current.textures, previous.textures),
                trigger + " preserves existing descriptors, textures and GPU allocations");
        check(glIsTexture(previous.previewGpu), trigger + " keeps preview live");
        check(Boolean.TRUE.equals(field(current.descriptor.getRenderer(), "cubeMapReady")),
                trigger + " keeps the renderer ready without CPU pixels");
    }

    private void verifyFacePixels(int texture, int face, int seed) {
        int width = 32 + face * 2, height = 24 + face * 2;
        int previous = glGetInteger(GL_TEXTURE_BINDING_2D);
        ByteBuffer pixels = MemoryUtil.memAlloc(width * height * 4);
        try (PixelPackState ignored = new PixelPackState()) {
            glBindTexture(GL_TEXTURE_2D, texture);
            check(glGetTexLevelParameteri(GL_TEXTURE_2D, 0, GL_TEXTURE_WIDTH) == width
                            && glGetTexLevelParameteri(GL_TEXTURE_2D, 0, GL_TEXTURE_HEIGHT) == height,
                    "1.21.4 preserves individual face dimensions");
            glGetTexImage(GL_TEXTURE_2D, 0, GL_RGBA, GL_UNSIGNED_BYTE, pixels);
            for (int y : new int[]{0, 12, height - 1}) for (int x : new int[]{0, 12, width - 1}) {
                int offset = (y * width + x) * 4;
                int actual = (pixels.get(offset + 3) & 255) << 24 | (pixels.get(offset) & 255) << 16
                        | (pixels.get(offset + 1) & 255) << 8 | pixels.get(offset + 2) & 255;
                check(actual == faceColor(face, x, y, seed), "face order and orientation survive pixel release");
            }
        } finally {
            glBindTexture(GL_TEXTURE_2D, previous);
            MemoryUtil.memFree(pixels);
        }
    }

    /** Screenshot/PBO reads can leave a row stride or buffer binding active. */
    private static final class PixelPackState implements AutoCloseable {
        private static final int[] PARAMETERS = {GL_PACK_ALIGNMENT, GL_PACK_ROW_LENGTH,
                GL_PACK_SKIP_ROWS, GL_PACK_SKIP_PIXELS, GL_PACK_IMAGE_HEIGHT, GL_PACK_SKIP_IMAGES,
                GL_PACK_SWAP_BYTES, GL_PACK_LSB_FIRST};
        private final int[] values = new int[PARAMETERS.length];
        private final int buffer = glGetInteger(GL_PIXEL_PACK_BUFFER_BINDING);

        private PixelPackState() {
            for (int i = 0; i < PARAMETERS.length; i++) {
                values[i] = glGetInteger(PARAMETERS[i]);
                glPixelStorei(PARAMETERS[i], i == 0 ? 1 : 0);
            }
            glBindBuffer(GL_PIXEL_PACK_BUFFER, 0);
        }

        @Override public void close() {
            for (int i = 0; i < PARAMETERS.length; i++) glPixelStorei(PARAMETERS[i], values[i]);
            glBindBuffer(GL_PIXEL_PACK_BUFFER, buffer);
        }
    }

    private void assertNoCpuCopies(Object owner) {
        for (Field member : owner.getClass().getDeclaredFields()) {
            if (Modifier.isStatic(member.getModifiers())) continue;
            Object value = field(owner, member.getName());
            check(!(value instanceof NativeImage) && !(value instanceof NativeImage[]),
                    owner.getClass().getSimpleName() + " retains no native image copies");
        }
    }

    private void assertImageClosed(NativeImage image, String message) {
        try {
            image.getColorArgb(0, 0);
            throw new AssertionError(message);
        } catch (IllegalStateException expected) { checks++; }
    }

    private static Path createFixture() {
        MenuPanoramaRegistry.ensureDirectoryExists();
        try {
            Path archive = Files.createTempFile(MenuPanoramaRegistry.getPanoramasDirectory(), "panorama-lifecycle-", ".zip");
            rewriteFixture(archive, 0, false);
            return archive;
        } catch (IOException error) { throw new AssertionError(error); }
    }

    private static void rewriteFixture(Path archive, int seed, boolean corruptFace) {
        try {
            long previousStamp = Files.getLastModifiedTime(archive).toMillis();
            Path png = Files.createTempFile(archive.getParent(), "panorama-lifecycle-face-", ".png");
            try (ZipOutputStream output = new ZipOutputStream(Files.newOutputStream(archive))) {
                for (int face = 0; face < 6; face++) {
                    output.putNextEntry(new ZipEntry("panorama_" + face + ".png"));
                    if (corruptFace && face == 3) output.write(new byte[]{0, 1, 2, 3});
                    else {
                        try (NativeImage image = new NativeImage(32 + face * 2, 24 + face * 2, false)) {
                            for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
                                image.setColorArgb(x, y, faceColor(face, x, y, seed));
                            }
                            image.writeTo(png);
                        }
                        output.write(Files.readAllBytes(png));
                    }
                    output.closeEntry();
                }
            } finally { Files.deleteIfExists(png); }
            Files.setLastModifiedTime(archive, FileTime.fromMillis(Math.max(System.currentTimeMillis(), previousStamp + 2000)));
        } catch (IOException error) { throw new AssertionError(error); }
    }

    private static int faceColor(int face, int x, int y, int seed) {
        return 0xFF000000 | (face * 32 + x) << 16 | (y * 5) << 8 | (seed * 40 + face);
    }

    private static Object field(Object owner, String name) {
        try {
            Field member = owner.getClass().getDeclaredField(name);
            member.setAccessible(true);
            return member.get(owner);
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }

    private static void setField(Object owner, String name, Object value) {
        try {
            Field member = owner.getClass().getDeclaredField(name);
            member.setAccessible(true);
            member.set(owner, value);
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }

    private void check(boolean result, String message) {
        if (!result) throw new AssertionError(message);
        checks++;
    }

    private record Snapshot(MenuUiSettings.PanoramaDescriptor descriptor, Object[] faces, PanoramaTexture preview,
                            int[] textures, int previewGpu) {
        boolean closed() {
            // A replacement can reuse deleted GL names in this same reload.
            try {
                Field id = net.minecraft.client.texture.AbstractTexture.class.getDeclaredField("glId");
                id.setAccessible(true);
                if (id.getInt(preview) != -1) return false;
                for (Object face : faces) if (id.getInt(face) != -1) return false;
                return true;
            } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
        }
    }
}
