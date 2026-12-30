package vorga.phazeclient.api.system.hud;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.Defines;
import net.minecraft.client.gl.ShaderProgramKey;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.render.*;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;

public final class HudBlit {
    // Cached RGBA may retain RGB at zero alpha; replay it without an alpha discard.
    private static final ShaderProgramKey REPLAY = new ShaderProgramKey(
            Identifier.of("phaze", "core/hud_blit"), VertexFormats.POSITION_TEXTURE_COLOR, Defines.EMPTY);
    private HudBlit() {}

    public static boolean draw(Framebuffer source) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (source == null || mc == null || mc.getWindow() == null) return false;
        Framebuffer target = HudBuffer.getActiveCaptureFramebuffer();
        int width = target == null ? mc.getWindow().getFramebufferWidth() : target.textureWidth;
        int height = target == null ? mc.getWindow().getFramebufferHeight() : target.textureHeight;
        if (width <= 0 || height <= 0) return false;
        try (Render2DState state = Render2DState.capture()) {
            RenderSystem.enableBlend();
            RenderSystem.blendFunc(GlStateManager.SrcFactor.ONE, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.viewport(0, 0, width, height);
            ShaderProgram shader = RenderSystem.setShader(ShaderProgramKeys.BLIT_SCREEN);
            if (shader == null) return false;
            shader.addSamplerTexture("InSampler", source.getColorAttachment());
            BufferBuilder builder = Render2DBuffers.begin(VertexFormats.BLIT_SCREEN);
            try {
                builder.vertex(0, 0, 0);
                builder.vertex(1, 0, 0);
                builder.vertex(1, 1, 0);
                builder.vertex(0, 1, 0);
                try (BuiltBuffer built = builder.end()) {
                    BufferRenderer.drawWithGlobalProgram(built);
                }
            } catch (RuntimeException | Error failure) {
                Render2DBuffers.discardImmediate();
                throw failure;
            }
            return true;
        }
    }

    public static boolean drawRegions(Framebuffer source, java.util.List<HudBlurPlanner.Rect> regions) {
        if (regions == null) return draw(source);
        if (regions.isEmpty()) return true;
        var mc = MinecraftClient.getInstance();
        if (source == null || mc == null || mc.getWindow() == null) return false;
        Framebuffer target = HudBuffer.getActiveCaptureFramebuffer();
        int width = target == null ? mc.getWindow().getFramebufferWidth() : target.textureWidth;
        int height = target == null ? mc.getWindow().getFramebufferHeight() : target.textureHeight;
        if (width <= 0 || height <= 0) return false;
        try (Render2DState state = Render2DState.capture()) {
            RenderSystem.enableBlend();
            RenderSystem.blendFunc(GlStateManager.SrcFactor.ONE, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
            RenderSystem.disableDepthTest(); RenderSystem.depthMask(false); RenderSystem.disableCull();
            RenderSystem.setShaderColor(1, 1, 1, 1); RenderSystem.viewport(0, 0, width, height);
            RenderSystem.setProjectionMatrix(new Matrix4f().ortho2D(0, width, height, 0), ProjectionType.ORTHOGRAPHIC);
            RenderSystem.getModelViewStack().identity();
            if (RenderSystem.setShader(REPLAY) == null) return false;
            RenderSystem.setShaderTexture(0, source.getColorAttachment());
            BufferBuilder builder = Render2DBuffers.begin(VertexFormats.POSITION_TEXTURE_COLOR);
            try {
                for (var region : regions) {
                    float l = region.x(), t = region.y(), r = l + region.width(), b = t + region.height();
                    float u0 = l / source.textureWidth, u1 = r / source.textureWidth;
                    float v0 = 1 - t / source.textureHeight, v1 = 1 - b / source.textureHeight;
                    builder.vertex(l, t, 0).texture(u0, v0).color(-1);
                    builder.vertex(l, b, 0).texture(u0, v1).color(-1);
                    builder.vertex(r, b, 0).texture(u1, v1).color(-1);
                    builder.vertex(r, t, 0).texture(u1, v0).color(-1);
                }
                try (BuiltBuffer built = builder.end()) { BufferRenderer.drawWithGlobalProgram(built); }
            } catch (RuntimeException | Error failure) { Render2DBuffers.discardImmediate(); throw failure; }
            return true;
        }
    }

    static boolean drawTransformed(Framebuffer source, HudCachedTransform captured, float x, float y, float scale) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (source == null || captured == null || mc == null || mc.getWindow() == null
                || !Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(scale) || scale <= 0) return false;
        Framebuffer target = HudBuffer.getActiveCaptureFramebuffer();
        int width = target == null ? mc.getWindow().getFramebufferWidth() : target.textureWidth;
        int height = target == null ? mc.getWindow().getFramebufferHeight() : target.textureHeight;
        if (width <= 0 || height <= 0) return false;
        try (Render2DState state = Render2DState.capture()) {
            RenderSystem.enableBlend();
            RenderSystem.blendFunc(GlStateManager.SrcFactor.ONE, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.viewport(0, 0, width, height);
            RenderSystem.setProjectionMatrix(new Matrix4f().ortho2D(0, width, height, 0), ProjectionType.ORTHOGRAPHIC);
            RenderSystem.getModelViewStack().identity();
            if (RenderSystem.setShader(REPLAY) == null) return false;
            RenderSystem.setShaderTexture(0, source.getColorAttachment());
            float left = captured.mapX(captured.left(), x, scale), right = captured.mapX(captured.right(), x, scale);
            float top = captured.mapY(captured.top(), y, scale), bottom = captured.mapY(captured.bottom(), y, scale);
            float u0 = captured.left() / (float) source.textureWidth, u1 = captured.right() / (float) source.textureWidth;
            float v0 = 1 - captured.top() / (float) source.textureHeight, v1 = 1 - captured.bottom() / (float) source.textureHeight;
            BufferBuilder builder = Render2DBuffers.begin(VertexFormats.POSITION_TEXTURE_COLOR);
            try {
                builder.vertex(left, top, 0).texture(u0, v0).color(-1);
                builder.vertex(left, bottom, 0).texture(u0, v1).color(-1);
                builder.vertex(right, bottom, 0).texture(u1, v1).color(-1);
                builder.vertex(right, top, 0).texture(u1, v0).color(-1);
                try (BuiltBuffer built = builder.end()) { BufferRenderer.drawWithGlobalProgram(built); }
            } catch (RuntimeException | Error failure) {
                Render2DBuffers.discardImmediate();
                throw failure;
            }
            return true;
        }
    }
}
