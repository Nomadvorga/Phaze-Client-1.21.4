package vorga.phazeclient.api.system.shape;

import com.mojang.blaze3d.systems.RenderSystem;
import vorga.phazeclient.api.system.shape.batched.GuiClipState;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2f;
import org.joml.Matrix4f;
import vorga.phazeclient.api.system.draw.GuiProjection;
import vorga.phazeclient.api.system.hud.HudCapture;
import vorga.phazeclient.api.system.shape.batched.BatchedRectangle;
import vorga.phazeclient.api.system.shape.batched.GuiBatch;
import vorga.phazeclient.api.system.shape.batched.GuiDrawStats;
import vorga.phazeclient.base.util.render.Render2DUtil;
import vorga.phazeclient.testsupport.ClientGpu;

public final class NativeGuiStreamClientTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext context) {
        context.waitFor(client -> client.getOverlay() == null);
        context.runOnClient(client -> {
            GuiBatch.flush();
            float inverseScale = (float) (1.0 / client.getWindow().getScaleFactor());
            Matrix4f pose = new Matrix4f().scale(inverseScale, inverseScale, 1);
            Matrix3x2f shapePose = new Matrix3x2f().scale(inverseScale);
            SimpleFramebuffer target = ClientGpu.framebuffer("mixed-gui-test", 64, 64, false);
            SimpleFramebuffer[] textures = new SimpleFramebuffer[9];
            int[] textureColors = {0xFFFFFFFF, 0xFFFF0000, 0xFF00FF00, 0xFF0000FF, 0xFFFFFF00,
                    0xFF00FFFF, 0xFFFF00FF, 0xFF808080, 0xFFFF8000};
            try {
                for (int slot = 0; slot < textures.length; slot++) {
                    textures[slot] = ClientGpu.framebuffer("mixed-gui-slot-" + slot, 2, 2, false);
                    ClientGpu.clear(textures[slot], textureColors[slot]);
                }
                ClientGpu.clear(target, 0xFF000000);
                try (TargetProjection projection = new TargetProjection(64 * inverseScale);
                     HudCapture capture = HudCapture.begin(target)) {
                    GuiDrawStats.reset();
                    BatchedRectangle.beginScope();
                    try {
                        rect(shapePose, 0, 0, 64, 64, 0xFF0000FF);
                        GuiBatch.msdf(textures[0].getColorAttachment(), 12, 0, .3F, 0, 0, 0, 0, 0)
                                .quad(pose, 8, 8, 32, 32, 0, 0, 0, 1, 1, 0xFFFF0000, 0);
                        image(textures[0], pose, 16, 16, 32, 32, 0xFF00FF00);
                        clip(0, 0, 8, 64);
                        image(textures[0], pose, 0, 0, 64, 64, 0xFFFFFF00);
                        clip(56, 0, 8, 64);
                        GuiBatch.msdf(textures[0].getColorAttachment(), 12, 0, .3F, 0, 0, 0, 0, 0)
                                .quad(pose, 0, 0, 64, 64, 0, 0, 0, 1, 1, 0xFFFF00FF, 0);
                        unclip();
                        rect(shapePose, 24, 24, 16, 16, 0xFFFFFFFF);
                        check(GuiDrawStats.rectDraws == 0, "primitive/atlas/clip switches do not flush");
                    } finally { BatchedRectangle.endScope(); }
                    check(GuiDrawStats.rectDraws == 1 && GuiDrawStats.batchInstances == 6, "six mixed primitives, one native draw");
                    capture.commit();
                }
                byte[] pixels = ClientGpu.readRgba(target);
                rgb(pixels, 2, 32, 0xFFFF00, "first local clip");
                rgb(pixels, 60, 32, 0xFF00FF, "second local clip");
                rgb(pixels, 12, 12, 0xFF0000, "MSDF covers earlier rectangle");
                rgb(pixels, 20, 20, 0x00FF00, "image covers earlier MSDF");
                rgb(pixels, 32, 32, 0xFFFFFF, "last rectangle covers image");
                rgb(pixels, 50, 32, 0x0000FF, "clip does not bleed");

                try (TargetProjection projection = new TargetProjection(64 * inverseScale);
                     HudCapture capture = HudCapture.begin(target)) {
                    GuiDrawStats.reset();
                    BatchedRectangle.beginScope();
                    try {
                        for (int slot = 0; slot < 9; slot++) image(textures[slot], pose, slot * 6, 0, 6, 6, 0xFFFFFFFF);
                    } finally { BatchedRectangle.endScope(); }
                    check(GuiDrawStats.rectDraws == 2 && GuiDrawStats.batchInstances == 9,
                            "only the ninth distinct texture splits the stream");
                    capture.commit();
                }
                pixels = ClientGpu.readRgba(target);
                for (int slot = 0; slot < 9; slot++) rgb(pixels, slot * 6 + 2, 2,
                        textureColors[slot], "slot " + slot + " preserves its texture through rollover");

                ClientGpu.clear(target, 0xFF000000);
                GuiDrawStats.reset();
                try (TargetProjection projection = new TargetProjection(64 * inverseScale);
                     HudCapture capture = HudCapture.begin(target)) {
                    BatchedRectangle.beginScope();
                    try {
                        rect(shapePose, 0, 0, 64, 64, 0xFFFFFFFF);
                        capture.close(false);
                    } finally { BatchedRectangle.endScope(); }
                }
                check(GuiDrawStats.rectDraws == 0 && !GuiBatch.hasPending(), "aborted capture never submits stale geometry");
                rgb(ClientGpu.readRgba(target), 32, 32, 0x000000, "aborted target remains clear");
            } finally {
                GuiBatch.discardMsdf();
                for (SimpleFramebuffer texture : textures) if (texture != null) texture.delete();
                target.delete();
            }
            nativeCaptureOwnership(client);
            RoundedPhoto.checkPixels(client);
        });
        System.out.println("Native mixed GUI stream client checks passed");
    }

    /** Pure native queues must commit/abort without consulting a stale custom GUI context. */
    private static void nativeCaptureOwnership(MinecraftClient client) {
        float inverseScale = (float) (1.0 / client.getWindow().getScaleFactor());
        var target = ClientGpu.framebuffer("native-capture-owner", 64, 64, false);
        var later = ClientGpu.framebuffer("unrelated-native-queue", 64, 64, false);
        var previous = GuiBatch.currentContext();
        try (var staleMemory = new net.minecraft.client.util.BufferAllocator(4096);
             var captureMemory = new net.minecraft.client.util.BufferAllocator(4096)) {
            var stale = new net.minecraft.client.gui.DrawContext(client,
                    net.minecraft.client.render.VertexConsumerProvider.immediate(staleMemory));
            stale.getMatrices().scale(inverseScale, inverseScale, 1);
            GuiBatch.use(stale);
            stale.fill(32, 32, 48, 48, 0xFFFF0000);
            ClientGpu.clear(target, 0xFF000000);
            var captured = new net.minecraft.client.gui.DrawContext(client,
                    net.minecraft.client.render.VertexConsumerProvider.immediate(captureMemory));
            captured.getMatrices().scale(inverseScale, inverseScale, 1);
            captured.fill(24, 24, 32, 32, 0xFF0000FF);
            try (TargetProjection projection = new TargetProjection(64 * inverseScale);
                 HudCapture capture = HudCapture.begin(target)) {
                captured.fill(4, 4, 20, 20, 0xFF00FFFF);
                capture.commit();
            }
            rgb(ClientGpu.readRgba(target), 8, 8, 0x00FFFF, "native-only final queue commits without custom registration");
            rgb(ClientGpu.readRgba(target), 40, 40, 0x000000, "unrelated stale context is not captured");
            rgb(ClientGpu.readRgba(target), 28, 28, 0x000000, "same-context preexisting native queue is not captured");
            ClientGpu.clear(later, 0xFF000000);
            try (var state = vorga.phazeclient.api.system.hud.Render2DState.capture();
                 LogicalMainTarget mainTarget = new LogicalMainTarget(client, later);
                 TargetProjection projection = new TargetProjection(64 * inverseScale)) {
                later.beginWrite(false); RenderSystem.viewport(0, 0, 64, 64);
                stale.draw();
            }
            rgb(ClientGpu.readRgba(later), 40, 40, 0xFF0000, "unrelated native queue survives capture for later rendering");
            try (var state = vorga.phazeclient.api.system.hud.Render2DState.capture();
                 LogicalMainTarget mainTarget = new LogicalMainTarget(client, later);
                 TargetProjection projection = new TargetProjection(64 * inverseScale)) {
                later.beginWrite(false); RenderSystem.viewport(0, 0, 64, 64);
                captured.draw();
            }
            rgb(ClientGpu.readRgba(later), 28, 28, 0x0000FF, "same-context original queue survives scoped commit");

            ClientGpu.clear(target, 0xFF000000);
            net.minecraft.client.gui.DrawContext late;
            try (TargetProjection projection = new TargetProjection(64 * inverseScale);
                 HudCapture capture = HudCapture.begin(target)) {
                late = new net.minecraft.client.gui.DrawContext(client,
                        net.minecraft.client.render.VertexConsumerProvider.immediate(captureMemory));
                late.getMatrices().scale(inverseScale, inverseScale, 1);
                late.fill(8, 8, 24, 24, 0xFFFFFFFF);
                capture.close(false);
            }
            rgb(ClientGpu.readRgba(target), 12, 12, 0x000000, "late native-only aborted capture writes no pixels");
            ClientGpu.clear(later, 0xFF000000);
            try (var state = vorga.phazeclient.api.system.hud.Render2DState.capture();
                 LogicalMainTarget mainTarget = new LogicalMainTarget(client, later);
                 TargetProjection projection = new TargetProjection(64 * inverseScale)) {
                later.beginWrite(false); RenderSystem.viewport(0, 0, 64, 64);
                late.fill(40, 40, 48, 48, 0xFF00FF00);
                late.draw();
            }
            rgb(ClientGpu.readRgba(later), 12, 12, 0x000000, "aborted native vertices cannot leak into a later target");
            rgb(ClientGpu.readRgba(later), 44, 44, 0x00FF00, "same native context remains usable after capture abort");

            ClientGpu.clear(target, 0xFF000000); ClientGpu.clear(later, 0xFF000000);
            try (TargetProjection projection = new TargetProjection(64 * inverseScale);
                 HudCapture parent = HudCapture.begin(target)) {
                captured.fill(2, 2, 10, 10, 0xFF00FF00);
                try (HudCapture child = HudCapture.begin(later)) {
                    captured.fill(16, 16, 24, 24, 0xFFFF0000);
                    child.commit();
                }
                captured.fill(32, 32, 40, 40, 0xFF0000FF);
                parent.commit();
            }
            rgb(ClientGpu.readRgba(target), 6, 6, 0x00FF00, "parent native queue drains before child target switch");
            rgb(ClientGpu.readRgba(target), 36, 36, 0x0000FF, "parent native queue resumes after child commit");
            rgb(ClientGpu.readRgba(target), 20, 20, 0x000000, "child native queue does not leak to parent");
            rgb(ClientGpu.readRgba(later), 20, 20, 0xFF0000, "child native queue commits only to child");
            rgb(ClientGpu.readRgba(later), 6, 6, 0x000000, "parent native queue is not retargeted into child");

            ClientGpu.clear(target, 0xFF000000); ClientGpu.clear(later, 0xFF000000);
            try (TargetProjection projection = new TargetProjection(64 * inverseScale);
                 HudCapture parent = HudCapture.begin(target)) {
                captured.fill(2, 2, 10, 10, 0xFF00FF00);
                try (HudCapture child = HudCapture.begin(later)) {
                    captured.fill(16, 16, 24, 24, 0xFFFF0000);
                    child.close(false);
                }
                captured.fill(32, 32, 40, 40, 0xFF0000FF);
                parent.commit();
            }
            rgb(ClientGpu.readRgba(target), 6, 6, 0x00FF00, "parent pending native queue survives child abort");
            rgb(ClientGpu.readRgba(target), 36, 36, 0x0000FF, "same native context resumes in parent after child abort");
            rgb(ClientGpu.readRgba(target), 20, 20, 0x000000, "aborted child cannot escape into parent");
            rgb(ClientGpu.readRgba(later), 20, 20, 0x000000, "aborted child never submits its native queue");

            // Fixed native layers drain in their declared order, even when submitted in reverse.
            try (var fallbackMemory = new net.minecraft.client.util.BufferAllocator(4096);
                 var guiMemory = new net.minecraft.client.util.BufferAllocator(4096);
                 var overlayMemory = new net.minecraft.client.util.BufferAllocator(4096)) {
                var layers = new java.util.LinkedHashMap<net.minecraft.client.render.RenderLayer,
                        net.minecraft.client.util.BufferAllocator>();
                var gui = net.minecraft.client.render.RenderLayer.getGui();
                var overlay = net.minecraft.client.render.RenderLayer.getGuiOverlay();
                layers.put(overlay, overlayMemory); layers.put(gui, guiMemory);
                var fixed = new net.minecraft.client.gui.DrawContext(client,
                        net.minecraft.client.render.VertexConsumerProvider.immediate(layers, fallbackMemory));
                fixed.getMatrices().scale(inverseScale, inverseScale, 1);
                ClientGpu.clear(later, 0xFF000000);
                try (var state = vorga.phazeclient.api.system.hud.Render2DState.capture();
                 LogicalMainTarget mainTarget = new LogicalMainTarget(client, later);
                     TargetProjection projection = new TargetProjection(64 * inverseScale)) {
                    later.beginWrite(false); RenderSystem.viewport(0, 0, 64, 64);
                    fixed.fill(gui, 8, 8, 24, 24, 0, 0xFFFF0000);
                    fixed.fill(overlay, 8, 8, 24, 24, 0, 0xFF00FF00);
                    fixed.draw();
                }
                rgb(ClientGpu.readRgba(later), 12, 12, 0xFF0000, "native fixed-layer reference respects declared order");
                ClientGpu.clear(target, 0xFF000000);
                try (TargetProjection projection = new TargetProjection(64 * inverseScale);
                     HudCapture capture = HudCapture.begin(target)) {
                    fixed.fill(gui, 8, 8, 24, 24, 0, 0xFFFF0000);
                    fixed.fill(overlay, 8, 8, 24, 24, 0, 0xFF00FF00);
                    capture.commit();
                }
                rgb(ClientGpu.readRgba(target), 12, 12, 0xFF0000, "capture preserves fixed-layer order rather than submission order");
            }
        } finally {
            GuiBatch.use(previous);
            target.delete(); later.delete();
        }
        System.out.println("Native capture ownership passed: native-only final commit, late abort, same-context/foreign pending queues and nested target ownership");
    }

    /** Native RenderLayer MAIN_TARGET resolves the client field again at draw time. */
    private static final class LogicalMainTarget implements AutoCloseable {
        private final MinecraftClient client;
        private final java.lang.reflect.Field field;
        private final Object previous;

        LogicalMainTarget(MinecraftClient client, SimpleFramebuffer target) {
            check(!HudCapture.isActive(), "logical main target changes outside capture ownership");
            this.client = client;
            try {
                field = MinecraftClient.class.getDeclaredField("framebuffer");
                field.setAccessible(true);
                previous = field.get(client);
                field.set(client, target);
                if (client.getFramebuffer() != target) {
                    field.set(client, previous);
                    throw new AssertionError("native MAIN_TARGET resolves the fixture framebuffer");
                }
            } catch (ReflectiveOperationException failure) {
                throw new AssertionError("cannot scope the native logical main framebuffer", failure);
            }
        }

        @Override public void close() {
            try {
                field.set(client, previous);
                check(client.getFramebuffer() == previous, "native logical main framebuffer restored before fixture disposal");
            } catch (IllegalAccessException failure) {
                throw new AssertionError("cannot restore the native logical main framebuffer", failure);
            }
        }
    }

    private static void image(SimpleFramebuffer texture, Matrix4f pose, float x, float y, float w, float h, int color) {
        GuiBatch.texture(texture.getColorAttachment())
                .quad(pose, x, y, w, h, 0, 0, 0, 1, 1, color, 0);
    }
    private static void rect(Matrix3x2f pose, float x, float y, float w, float h, int color) {
        BatchedRectangle.submit(ShapeProperties.create(pose, x, y, w, h).color(color).build());
    }
    private static void rgb(byte[] pixels, int x, int y, int expected, String message) {
        int offset = ((63 - y) * 64 + x) * 4;
        for (int channel = 0; channel < 3; channel++) {
            int shift = 16 - 8 * channel;
            int actual = pixels[offset + channel] & 255, wanted = (expected >>> shift) & 255;
            if (Math.abs(actual - wanted) > 2)
                throw new AssertionError(message + " at " + x + "," + y + " channel=" + channel
                        + " expected=" + wanted + " actual=" + actual);
        }
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }


    /** Scope projection as well as viewport: these backends submit native matrices. */
    private static final class TargetProjection implements AutoCloseable {
        private final GuiProjection.TargetSize size;
        TargetProjection(float extent) {
            size = GuiProjection.targetSize(extent, extent);
            try { GuiProjection.begin(); }
            catch (RuntimeException | Error failure) { size.close(); throw failure; }
        }
        @Override public void close() { try { GuiProjection.end(); } finally { size.close(); } }
    }
    private static void clip(int x, int y, int w, int h) {
        RenderSystem.enableScissor(x, y, w, h);
    }
    private static void unclip() { RenderSystem.disableScissor(); }

    private static final class RoundedPhoto {
        private static final Identifier TEXTURE = Identifier.of("phaze", "test/rounded-photo-crop");
        private static final int CLEAR = 0xFF102030, RIM = 0xFF305070, TINT = 0x80C08040;
        private static final int[] SOURCE = {0xFF40C080, 0xFFC08040, 0x808040C0, 0xFFC0E0A0};
        private static final int CENTER = 0xFFB0D0F0;

        private static void checkPixels(MinecraftClient client) {
            var texture = new NativeImageBackedTexture(16, 16, false);
            SimpleFramebuffer target = null;
            boolean registered = false;
            try {
                var image = texture.getImage();
                check(image != null, "rounded photo fixture has a native image");
                for (int y = 0; y < 16; y++) {
                    for (int x = 0; x < 16; x++) {
                        int color = 0xFFFF00FF;
                        if (x >= 4 && x < 12 && y >= 4 && y < 12)
                            color = SOURCE[(y >= 8 ? 2 : 0) + (x >= 8 ? 1 : 0)];
                        if (x >= 7 && x <= 8 && y >= 7 && y <= 8) color = CENTER;
                        image.setColorArgb(x, y, color);
                    }
                }
                texture.setFilter(true, false);
                texture.upload();
                client.getTextureManager().registerTexture(TEXTURE, texture);
                registered = true;
                target = ClientGpu.framebuffer("rounded-photo-test", 64, 64, false);

                byte[] rim = render(client, target, null, 7, TINT, false, false);
                byte[] photo = render(client, target, TEXTURE, 7, TINT, false, false);
                byte[] square = render(client, target, TEXTURE, 0, TINT, false, false);
                for (int cornerY : new int[]{8, 54}) for (int cornerX : new int[]{8, 54}) {
                    for (int y = cornerY; y < cornerY + 2; y++) for (int x = cornerX; x < cornerX + 2; x++) {
                        rgb(photo, x, y, pixel(rim, x, y), "photo excludes rounded corner " + x + "," + y);
                        check(difference(square, rim, x, y) > 6, "square-photo negative control covers corner " + x + "," + y);
                    }
                }
                sample(photo, rim, 20, 20, SOURCE[0], "top-left cropped quadrant");
                sample(photo, rim, 44, 20, SOURCE[1], "top-right cropped quadrant");
                sample(photo, rim, 20, 44, SOURCE[2], "bottom-left crop with texture alpha");
                sample(photo, rim, 44, 44, SOURCE[3], "bottom-right cropped quadrant");
                sample(photo, rim, 32, 32, CENTER, "photo center retains tint and alpha");
                for (int[] edge : new int[][]{{32, 8}, {55, 32}, {32, 55}, {8, 32}}) {
                    int x = edge[0], y = edge[1];
                    rgb(photo, x, y, pixel(square, x, y), "straight photo edge retains cropped texture " + x + "," + y);
                    check(difference(photo, rim, x, y) > 6, "straight edge contains the photo, not only its rim");
                }
                byte[] transparent = render(client, target, TEXTURE, 7, TINT & 0x00FFFFFF, false, false);
                for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++)
                    rgb(transparent, x, y, pixel(rim, x, y), "zero photo tint alpha preserves the rim");

                byte[] movedRim = render(client, target, null, 7, TINT, true, false);
                byte[] moved = render(client, target, TEXTURE, 7, TINT, true, false);
                sample(moved, movedRim, 20, 19, SOURCE[0], "transformed crop top-left");
                sample(moved, movedRim, 38, 19, SOURCE[1], "transformed crop top-right");
                sample(moved, movedRim, 20, 31, SOURCE[2], "transformed crop bottom-left");
                sample(moved, movedRim, 38, 31, SOURCE[3], "transformed crop bottom-right");
                sample(moved, movedRim, 29, 25, CENTER, "transformed photo center");
                rgb(moved, 8, 25, CLEAR, "translation moves the photo away from its original bounds");
                rgb(moved, 49, 25, CLEAR, "nonuniform scale preserves transformed bounds");
                byte[] clipped = render(client, target, TEXTURE, 7, TINT, true, true);
                for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
                    boolean inside = x >= 20 && x < 38 && y >= 16 && y < 34;
                    rgb(clipped, x, y, inside ? pixel(moved, x, y) : CLEAR,
                            "native scissor preserves transformed photo only inside clip: " + x + "," + y);
                }
                System.out.println("Rounded photo Render2DUtil GPU pixel checks passed: four corners, center/edges, crop/tint/alpha, transform/scissor");
            } finally {
                try { GuiBatch.flush(); }
                finally {
                    if (target != null) target.delete();
                    if (registered) client.getTextureManager().destroyTexture(TEXTURE);
                    else texture.close();
                }
            }
        }

        private static byte[] render(MinecraftClient client, SimpleFramebuffer target, Identifier id,
                                     float radius, int tint, boolean transformed, boolean clipped) {
            ClientGpu.clear(target, CLEAR);
            float inverseScale = (float) (1.0 / client.getWindow().getScaleFactor());
            var draw = ClientGpu.context(client);
            var matrices = draw.getMatrices();
            matrices.scale(inverseScale, inverseScale, 1);
            if (transformed) {
                matrices.translate(5, 9, 0);
                matrices.scale(.75F, .5F, 1);
            }
            Matrix4f before = new Matrix4f(matrices.peek().getPositionMatrix());
            try (TargetProjection projection = new TargetProjection(64 * inverseScale);
                 HudCapture capture = HudCapture.begin(target)) {
                if (clipped) clip(20, 64 - 16 - 18, 18, 18);
                Render2DUtil.drawTexture(draw, id, 8, 8, 48, radius, 4, 8, 16, RIM, tint);
                check(matrices.peek().getPositionMatrix().equals(before), "rounded photo preserves the caller's matrix");
                capture.commit();
            }
            return ClientGpu.readRgba(target);
        }

        private static void sample(byte[] photo, byte[] rim, int x, int y, int source, String label) {
            int background = pixel(rim, x, y);
            double alpha = (source >>> 24) / 255.0 * (TINT >>> 24) / 255.0;
            int expected = 0xFF000000;
            for (int shift : new int[]{16, 8, 0}) {
                double foreground = ((source >>> shift) & 255) * ((TINT >>> shift) & 255) / 255.0;
                int channel = (int) Math.round(foreground * alpha + ((background >>> shift) & 255) * (1 - alpha));
                expected |= channel << shift;
            }
            rgb(photo, x, y, expected, label);
        }

        private static int pixel(byte[] pixels, int x, int y) {
            int offset = ((63 - y) * 64 + x) * 4;
            return 0xFF000000 | ((pixels[offset] & 255) << 16)
                    | ((pixels[offset + 1] & 255) << 8) | (pixels[offset + 2] & 255);
        }

        private static int difference(byte[] first, byte[] second, int x, int y) {
            int a = pixel(first, x, y), b = pixel(second, x, y), maximum = 0;
            for (int shift : new int[]{16, 8, 0})
                maximum = Math.max(maximum, Math.abs(((a >>> shift) & 255) - ((b >>> shift) & 255)));
            return maximum;
        }
    }
}
