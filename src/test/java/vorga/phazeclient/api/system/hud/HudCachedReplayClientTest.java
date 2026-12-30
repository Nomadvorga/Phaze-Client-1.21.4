package vorga.phazeclient.api.system.hud;

import com.mojang.blaze3d.systems.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11C;
import com.mojang.blaze3d.platform.GlStateManager;
import vorga.phazeclient.api.system.draw.GuiProjection;
import vorga.phazeclient.testsupport.ClientGpu;

import java.lang.reflect.Field;

public final class HudCachedReplayClientTest implements FabricClientGameTest {
    private static int checks;

    @Override
    public void runTest(ClientGameTestContext context) {
        checks = 0;
        context.waitFor(client -> client.getOverlay() == null);
        context.runOnClient(client -> {
            int width = client.getWindow().getFramebufferWidth(), height = client.getWindow().getFramebufferHeight();
            HudBuffer source = new HudBuffer(GL11C.GL_LINEAR), neighbour = new HudBuffer();
            try (Render2DState original = Render2DState.capture()) {
                boolean dither = GL11C.glIsEnabled(GL11C.GL_DITHER);
                GL11C.glDisable(GL11C.GL_DITHER);
                SimpleFramebuffer target = ClientGpu.framebuffer("hud-replay-target", width, height, true);
                int sentinel = GlStateManager._genTexture();
                RenderSystem.bindTexture(sentinel);
                GL11C.glTexImage2D(GL11C.GL_TEXTURE_2D, 0, GL11C.GL_RGBA8, 4, 4, 0, GL11C.GL_RGBA, GL11C.GL_UNSIGNED_BYTE, (java.nio.ByteBuffer) null);
                GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_MIN_FILTER, GL11C.GL_NEAREST);
                try {
                    Framebuffer pixels;
                    try (HudCapture capture = source.openCapture()) {
                        check(capture != null, "isolated cache capture ready");
                        pixels = client.getFramebuffer();
                        check(pixels == HudBuffer.getActiveCaptureFramebuffer(), "entity/item render layers see the child target");
                        clearRect(pixels, 32, 48, 16, 12, 1, 0, 0, 1);
                        clearRect(pixels, 48, 48, 16, 12, 0, 0, 1, 1);
                        clearRect(pixels, 32, 60, 16, 12, 0, 1, 0, 1);
                        clearRect(pixels, 48, 60, 16, 12, 0.5F, 0.25F, 0, 0.5F);
                        clearRect(pixels, 220, 24, 12, 12, 1, 0, 1, 1);
                        capture.commit();
                    }
                    try (HudCapture capture = neighbour.openCapture()) {
                        check(capture != null, "ordinary neighbour capture ready");
                        check(policy(neighbour) == GL11C.GL_NEAREST, "ordinary HUD textures remain nearest");
                        capture.commit();
                    }
                    byte[] reference = read(pixels);
                    HudCachedTransform transform = HudCachedTransform.capture(32, 48, 32, 24, 2, 4, width, height);
                    check(policy(source) == GL11C.GL_LINEAR, "only the isolated editor texture is linear");
                    for (float[] live : new float[][]{{143, 91, 2}, {153.25F, 93.25F, 3}, {210.125F, 141.375F, 1.5F}}) {
                        ClientGpu.clear(target, 0);
                        try (HudCapture capture = HudCapture.begin(target)) {
                            RenderSystem.setProjectionMatrix(new Matrix4f().ortho2D(0, 17, 23, 0), ProjectionType.ORTHOGRAPHIC);
                            RenderSystem.getModelViewStack().identity().translate(3, 5, 7);
                            Matrix4f projection = new Matrix4f(RenderSystem.getProjectionMatrix());
                            Matrix4f modelView = new Matrix4f(RenderSystem.getModelViewMatrix());
                            check(source.drawCached(transform, live[0], live[1], live[2]), "transformed replay submitted");
                            check(projection.equals(RenderSystem.getProjectionMatrix())
                                            && modelView.equals(RenderSystem.getModelViewMatrix()),
                                    "replay restores projection and model-view matrices");
                            RenderSystem.bindTexture(sentinel);
                            check(GL11C.glIsTexture(sentinel) && GL11C.glGetTexLevelParameteri(GL11C.GL_TEXTURE_2D, 0, GL11C.GL_TEXTURE_WIDTH) == 4
                                            && GL11C.glGetTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_MIN_FILTER) == GL11C.GL_NEAREST,
                                    "replay preserves foreign texture storage and filtering");
                            capture.commit();
                        }
                        compare(read(target), reference, width, height, transform, live);
                        RenderSystem.getModelViewStack().identity();
                        ClientGpu.clear(target, 0);
                        var draw = ClientGpu.gameContext(client);
                        float guiScale = (float) client.getWindow().getScaleFactor();
                        try (HudCapture capture = HudCapture.begin(target);
                             var ignored = GuiProjection.targetSize(width / guiScale, height / guiScale)) {
                            check(source.queueCached(draw, transform, live[0], live[1], live[2]), "editor replay uses synchronous native boundary");
                            draw.draw();
                            draw.draw();
                            capture.commit();
                        }
                        compare(read(target), reference, width, height, transform, live);
                    }
                    check(policy(source) == GL11C.GL_LINEAR, "replay does not mutate its own allocation policy");
                    check(GL11C.glGetError() == GL11C.GL_NO_ERROR, "cropped replay introduces no GL errors");
                    regionalReplay(client);
                } finally {
                    source.cleanup();
                    neighbour.cleanup();
                    target.delete();
                    GlStateManager._deleteTexture(sentinel);
                    if (dither) GL11C.glEnable(GL11C.GL_DITHER);
                }
            }
        });
        System.out.println("HUD transformed replay GL checks passed: " + checks);
    }

    private static void clearRect(Framebuffer framebuffer, int x, int y, int width, int height, float r, float g, float b, float a) {
        ClientGpu.fillRect(framebuffer, x, y, width, height, r, g, b, a);
    }

    private static void regionalReplay(net.minecraft.client.MinecraftClient client) {
        for (int[] size : new int[][]{{256, 192}, {321, 181}}) {
            int width = size[0], height = size[1];
            SimpleFramebuffer pixels = ClientGpu.framebuffer("hud-region-source", width, height, false);
            SimpleFramebuffer target = ClientGpu.framebuffer("hud-region-target", width, height, false);
            try (Render2DState state = Render2DState.capture()) {
                ClientGpu.clear(pixels, 0);
                var draw = ClientGpu.gameContext(client);
                float guiScale = (float) client.getWindow().getScaleFactor();
                try (HudCapture capture = HudCapture.begin(pixels);
                     var ignored = vorga.phazeclient.api.system.draw.GuiProjection.targetSize(width / guiScale, height / guiScale)) {
                    draw.getMatrices().push();
                    try {
                        draw.getMatrices().scale(1 / guiScale, 1 / guiScale, 1);
                        draw.fill(13, 17, 53, 46, 0x80CC6633);
                        draw.fill(31, 30, 81, 61, 0x99338055);
                        draw.fill(width - 10, height - 11, width, height, 0x80FF0000);
                    } finally { draw.getMatrices().pop(); }
                    capture.commit();
                }
                HudBlitRegions coverage = new HudBlitRegions(width, height);
                coverage.add(13, 17, 40, 29, 2);
                coverage.add(31, 30, 50, 31, 2);
                coverage.add(width - 10, height - 11, 12, 13, 2);
                var regions = coverage.snapshot();
                for (int iteration = 0; iteration < 3; iteration++) {
                    check(regions == coverage.snapshot(), "stable native coverage snapshot reused");
                    check(!regions.isEmpty() && regions.stream().allMatch(r -> r.x() >= 0 && r.y() >= 0
                            && r.x() + r.width() <= width && r.y() + r.height() <= height),
                            "regional replay coverage remains clipped to attachment dimensions");
                    byte[] reference = null;
                    for (int mode = 0; mode < 4; mode++) {
                        ClientGpu.clear(target, 0xFF203040);
                        try (HudCapture capture = HudCapture.begin(target);
                             var ignored = vorga.phazeclient.api.system.draw.GuiProjection.targetSize(width / guiScale, height / guiScale)) {
                            draw.fill(3, 4, 30, 20, 0x802244CC);
                            draw.draw();
                            if (mode == 0 || mode == 2) check(HudBlit.draw(pixels), "native full replay");
                            else check(HudBlit.drawRegions(pixels, regions), "native regional replay");
                            draw.fill(11, 11, 28, 16, 0xACFFDD11); // editor outline
                            draw.draw(); // native synchronous layer boundary
                            draw.fill(10, 10, 25, 18, 0xA0111122); // translucent chat above it
                            draw.draw();
                            capture.commit();
                        }
                        byte[] actual = read(target);
                        if (reference == null) reference = actual;
                        else for (int i = 0; i < actual.length; i++) check(actual[i] == reference[i],
                                "replay mode " + mode + " is pixel-exact for overlap, alpha and resize at " + width + " byte " + i
                                        + ": " + (actual[i] & 255) + " vs " + (reference[i] & 255));
                    }
                    if (iteration == 1) {
                        coverage.begin(width, height);
                        for (var region : regions) coverage.add(region.x(), region.y(), region.width(), region.height(), 0);
                        regions = coverage.snapshot();
                    }
                }
                check(GL11C.glGetError() == GL11C.GL_NO_ERROR, "persistent regional replay survives disposal/recreation");
            } finally { pixels.delete(); target.delete(); }
        }
        System.out.println("Regional HUD replay passed: exact fullscreen pixels, overlapping alpha, clipped edges and recreated buffers");
    }

    private static int policy(HudBuffer buffer) {
        try {
            Field field = HudBuffer.class.getDeclaredField("textureFilter");
            field.setAccessible(true);
            return field.getInt(buffer);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError("editor filter policy is not readable", failure);
        }
    }

    private static byte[] read(Framebuffer framebuffer) {
        return ClientGpu.readRgba(framebuffer);
    }

    private static void compare(byte[] actual, byte[] source, int width, int height, HudCachedTransform captured, float[] live) {
        float ratio = live[2] / captured.scale();
        float left = captured.mapX(captured.left(), live[0], live[2]);
        float right = captured.mapX(captured.right(), live[0], live[2]);
        float top = captured.mapY(captured.top(), live[1], live[2]);
        float bottom = captured.mapY(captured.bottom(), live[1], live[2]);
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
            boolean inside = x + 0.5F >= left && x + 0.5F < right && y + 0.5F >= top && y + 0.5F < bottom;
            float sx = captured.x() + (x + 0.5F - live[0]) / ratio - 0.5F;
            float sy = captured.y() + (y + 0.5F - live[1]) / ratio - 0.5F;
            int ix = (int) Math.floor(sx), iy = (int) Math.floor(sy);
            float fx = sx - ix, fy = sy - iy;
            for (int channel = 0; channel < 4; channel++) {
                float expected = 0;
                if (inside) {
                    expected = sample(source, width, height, ix, iy, channel) * (1 - fx) * (1 - fy)
                            + sample(source, width, height, ix + 1, iy, channel) * fx * (1 - fy)
                            + sample(source, width, height, ix, iy + 1, channel) * (1 - fx) * fy
                            + sample(source, width, height, ix + 1, iy + 1, channel) * fx * fy;
                }
                int value = sample(actual, width, height, x, y, channel);
                checks++;
                if (Math.abs(value - expected) > 2) {
                    StringBuilder around = new StringBuilder();
                    for (int dx = -2; dx <= 2; dx++) {
                        around.append(" x").append(x + dx).append('=');
                        for (int c = 0; c < 4; c++) around.append(sample(actual, width, height, x + dx, y, c)).append(c < 3 ? "," : "");
                    }
                    throw new AssertionError("bilinear/crop/premultiplied mismatch at " + x + "," + y + "/" + channel
                            + ": " + value + " vs " + expected + " live=" + java.util.Arrays.toString(live)
                            + " crop=" + left + ".." + right + "," + top + ".." + bottom + around);
                }
            }
        }
    }

    private static int sample(byte[] pixels, int width, int height, int x, int y, int channel) {
        x = Math.clamp(x, 0, width - 1);
        y = Math.clamp(y, 0, height - 1);
        return pixels[((height - 1 - y) * width + x) * 4 + channel] & 255;
    }

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }
}
