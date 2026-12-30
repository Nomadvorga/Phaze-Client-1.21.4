package vorga.phazeclient.testsupport;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL12C;
import org.lwjgl.opengl.GL21C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL33C;
import org.lwjgl.system.MemoryUtil;
import vorga.phazeclient.api.system.hud.HudCapture;
import vorga.phazeclient.api.system.hud.Render2DState;
import vorga.phazeclient.api.system.shape.implement.BlurSamplerProbe;
import java.nio.ByteBuffer;

/** Real OpenGL test IO. Raw RGBA uses a lower-left origin; screenshots use a top-left origin. */
public final class ClientGpu {
    private static final ShaderProgramKey COMPOSITE = new ShaderProgramKey(
            Identifier.of("phaze", "core/blur"), VertexFormats.POSITION_COLOR, Defines.EMPTY);
    private ClientGpu() {}

    public static SimpleFramebuffer framebuffer(String name, int width, int height, boolean depth) {
        return new SimpleFramebuffer(Math.max(1, width), Math.max(1, height), depth);
    }
    public static DrawContext context(MinecraftClient client) {
        return new DrawContext(client, client.getBufferBuilders().getEntityVertexConsumers());
    }
    public static DrawContext gameContext(MinecraftClient client) { return context(client); }
    public static Matrix4f orthoYUp(float width, float height) {
        return new Matrix4f().setOrtho(0, width, 0, height, -1000, 1000);
    }
    public static Matrix4f orthoYDown(float width, float height) {
        return new Matrix4f().setOrtho(0, width, height, 0, -1000, 1000);
    }
    public static void useOrtho(Matrix4f matrix, boolean yDown) {
        RenderSystem.setProjectionMatrix(matrix, ProjectionType.ORTHOGRAPHIC);
    }
    public static void clear(Framebuffer target, int argb) {
        try (Render2DState ignored = Render2DState.capture()) {
            target.beginWrite(false);
            RenderSystem.disableScissor();
            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.clearColor(((argb >>> 16) & 255) / 255F, ((argb >>> 8) & 255) / 255F,
                    (argb & 255) / 255F, (argb >>> 24) / 255F);
            GL11C.glClear(GL11C.GL_COLOR_BUFFER_BIT);
        }
    }
    public static byte[] readRgba(Framebuffer target) {
        int bytes = Math.multiplyExact(Math.multiplyExact(target.textureWidth, target.textureHeight), 4);
        ByteBuffer data = MemoryUtil.memAlloc(bytes);
        try (Render2DState ignored = Render2DState.capture(); PixelStore pixels = new PixelStore(true)) {
            GlStateManager._glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, target.fbo);
            GL11C.glReadBuffer(GL30C.GL_COLOR_ATTACHMENT0);
            GL11C.glReadPixels(0, 0, target.textureWidth, target.textureHeight,
                    GL11C.GL_RGBA, GL11C.GL_UNSIGNED_BYTE, data);
            byte[] result = new byte[bytes];
            data.get(result);
            return result;
        } finally { MemoryUtil.memFree(data); }
    }
    public static NativeImage screenshot(Framebuffer target) {
        try (Render2DState ignored = Render2DState.capture(); PixelStore pixels = new PixelStore(true)) {
            return ScreenshotRecorder.takeScreenshot(target);
        }
    }
    public static void uploadRgba(Framebuffer target, byte[] rgbaBottomUp) {
        int bytes = Math.multiplyExact(Math.multiplyExact(target.textureWidth, target.textureHeight), 4);
        if (rgbaBottomUp.length != bytes) throw new AssertionError("RGBA upload size does not match target");
        ByteBuffer data = MemoryUtil.memAlloc(bytes);
        try (Render2DState ignored = Render2DState.capture(); PixelStore pixels = new PixelStore(false)) {
            data.put(rgbaBottomUp).flip();
            GlStateManager._bindTexture(target.getColorAttachment());
            GL11C.glTexSubImage2D(GL11C.GL_TEXTURE_2D, 0, 0, 0, target.textureWidth, target.textureHeight,
                    GL11C.GL_RGBA, GL11C.GL_UNSIGNED_BYTE, data);
        } finally { MemoryUtil.memFree(data); }
    }
    public static void fillRect(Framebuffer target, int x, int y, int width, int height,
                                float red, float green, float blue, float alpha) {
        byte[] data = readRgba(target);
        for (int row = 0; row < height; row++) {
            int py = target.textureHeight - y - height + row;
            if (py < 0 || py >= target.textureHeight) continue;
            for (int col = 0; col < width; col++) {
                int px = x + col;
                if (px < 0 || px >= target.textureWidth) continue;
                int i = (py * target.textureWidth + px) * 4;
                data[i] = (byte) Math.round(red * 255);
                data[i + 1] = (byte) Math.round(green * 255);
                data[i + 2] = (byte) Math.round(blue * 255);
                data[i + 3] = (byte) Math.round(alpha * 255);
            }
        }
        uploadRgba(target, data);
    }
    /** Reference submission through the native shader, independent of Blur's planner/cache. */
    public static void drawBlurComposite(BuiltBuffer built, Integer blurred, Integer previous,
                                         float sizeX, float sizeY, Vector4f radius, float smoothness,
                                         float blurRadius, int blurMode, Vector4f tint, float frameMix,
                                         boolean rectMask, float maskPadX, float maskPadY,
                                         float screenWidth, float screenHeight) {
        boolean submitted = false;
        try (Render2DState ignored = Render2DState.capture(); LinearSampling sampling = new LinearSampling(blurred, previous == null ? blurred : previous)) {
            RenderSystem.enableBlend();
            HudCapture.guiBlendFunc();
            RenderSystem.disableDepthTest();
            RenderSystem.disableCull();
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.setShaderTexture(0, blurred);
            RenderSystem.setShaderTexture(1, previous == null ? blurred : previous);
            ShaderProgram shader = RenderSystem.setShader(COMPOSITE);
            if (shader == null) throw new AssertionError("Native blur shader is unavailable");
            shader.getUniformOrDefault("Size").set(sizeX, sizeY);
            shader.getUniformOrDefault("Radius").set(radius);
            shader.getUniformOrDefault("Smoothness").set(smoothness);
            shader.getUniformOrDefault("BlurRadius").set(blurRadius);
            shader.getUniformOrDefault("BlurMode").set(blurMode);
            shader.getUniformOrDefault("TintColor").set(tint);
            shader.getUniformOrDefault("FrameMix").set(previous == null ? 1 : frameMix);
            shader.getUniformOrDefault("RectMask").set(rectMask ? 1 : 0);
            shader.getUniformOrDefault("BlurScreenSize").set(screenWidth, screenHeight);
            shader.getUniformOrDefault("MaskPadding").set(maskPadX, maskPadY);
            shader.getUniformOrDefault("CompositePanel").set(0);
            submitted = true;
            BufferRenderer.drawWithGlobalProgram(built);
        } finally { if (!submitted) built.close(); }
    }

    /** Source composites explicitly sample linearly; keep caller samplers and textures unchanged. */
    private static final class LinearSampling implements AutoCloseable {
        private int previous0, previous1, sampler;
        private BlurSamplerProbe fallback;

        LinearSampling(int source, int secondary) {
            var capabilities = GL.getCapabilities();
            if (!capabilities.OpenGL33 && !capabilities.GL_ARB_sampler_objects) {
                fallback = new BlurSamplerProbe(source, secondary);
                return;
            }
            previous0 = GL30C.glGetIntegeri(GL33C.GL_SAMPLER_BINDING, 0);
            previous1 = GL30C.glGetIntegeri(GL33C.GL_SAMPLER_BINDING, 1);
            sampler = GL33C.glGenSamplers();
            GL33C.glSamplerParameteri(sampler, GL11C.GL_TEXTURE_MIN_FILTER, GL11C.GL_LINEAR);
            GL33C.glSamplerParameteri(sampler, GL11C.GL_TEXTURE_MAG_FILTER, GL11C.GL_LINEAR);
            GL33C.glSamplerParameteri(sampler, GL11C.GL_TEXTURE_WRAP_S, GL12C.GL_CLAMP_TO_EDGE);
            GL33C.glSamplerParameteri(sampler, GL11C.GL_TEXTURE_WRAP_T, GL12C.GL_CLAMP_TO_EDGE);
            GL33C.glBindSampler(0, sampler);
            GL33C.glBindSampler(1, sampler);
        }

        @Override public void close() {
            if (fallback != null) {
                fallback.close();
                return;
            }
            GL33C.glBindSampler(0, previous0);
            GL33C.glBindSampler(1, previous1);
            GL33C.glDeleteSamplers(sampler);
        }
    }

    /** Pixel transfer state is independent of the ordinary draw-state snapshot. */
    private static final class PixelStore implements AutoCloseable {
        private final int target, previousBuffer;
        private final int[] keys, values;
        PixelStore(boolean read) {
            target = read ? GL21C.GL_PIXEL_PACK_BUFFER : GL21C.GL_PIXEL_UNPACK_BUFFER;
            int binding = read ? GL21C.GL_PIXEL_PACK_BUFFER_BINDING : GL21C.GL_PIXEL_UNPACK_BUFFER_BINDING;
            previousBuffer = GL11C.glGetInteger(binding);
            keys = read
                    ? new int[]{GL11C.GL_PACK_ALIGNMENT, GL11C.GL_PACK_ROW_LENGTH, GL11C.GL_PACK_SKIP_ROWS, GL11C.GL_PACK_SKIP_PIXELS}
                    : new int[]{GL11C.GL_UNPACK_ALIGNMENT, GL11C.GL_UNPACK_ROW_LENGTH, GL11C.GL_UNPACK_SKIP_ROWS, GL11C.GL_UNPACK_SKIP_PIXELS};
            values = new int[keys.length];
            for (int i = 0; i < keys.length; i++) values[i] = GL11C.glGetInteger(keys[i]);
            GlStateManager._glBindBuffer(target, 0);
            for (int i = 0; i < keys.length; i++) GL11C.glPixelStorei(keys[i], i == 0 ? 1 : 0);
        }
        @Override public void close() {
            for (int i = 0; i < keys.length; i++) GL11C.glPixelStorei(keys[i], values[i]);
            GlStateManager._glBindBuffer(target, previousBuffer);
        }
    }
}
