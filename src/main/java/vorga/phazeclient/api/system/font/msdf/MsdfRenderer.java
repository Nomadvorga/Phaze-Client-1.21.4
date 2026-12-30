package vorga.phazeclient.api.system.font.msdf;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.Defines;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.ShaderProgramKey;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL13;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vorga.phazeclient.api.system.shape.batched.BatchedRectangle;
import vorga.phazeclient.api.system.shape.batched.GuiBatch;
import vorga.phazeclient.api.system.shape.batched.GuiDrawStats;

public final class MsdfRenderer {
    private static final MinecraftClient MC = MinecraftClient.getInstance();
    private static final Logger LOGGER = LoggerFactory.getLogger("PhazeMsdfText");
    private static Throwable lastFailure;
    private static BufferAllocator glyphAllocator;

    public static final ShaderProgramKey MSDF_FONT_SHADER_KEY = new ShaderProgramKey(
            Identifier.of("phaze", "core/msdf_font"),
            VertexFormats.POSITION_TEXTURE_COLOR,
            Defines.EMPTY
    );

    public record TextEffects(boolean outline, float outlineThickness, int outlineColor,
                              boolean fadeout, float fadeStart, float fadeEnd, float maxWidth,
                              float left, float right, float fadeWidth, float leftStrength, float rightStrength) {
        public static final TextEffects NONE = new TextEffects(false, 0, 0, false, 0, 1, 0, 0, 0, 0, 0, 0);
    }

    private MsdfRenderer() {
    }

    public static void renderText(MsdfFont font, String text, float size, int color, Matrix4f matrix, float x, float y, float z) {
        renderText(font, text, size, color, matrix, x, y, z, MsdfTextMetrics.DEFAULT_THICKNESS, 0.5F);
    }

    public static void renderText(MsdfFont font, String text, float size, int color, Matrix4f matrix, float x, float y, float z, float thickness, float smoothness) {
        render(font, text, size, color, matrix, x, y, z, thickness, smoothness, 0, 0, 0, 0, 0, TextEffects.NONE);
    }

    public static void renderTextFaded(MsdfFont font, String text, float size, int color, Matrix4f matrix,
                                       float x, float y, float z, float left, float right,
                                       float fadeWidth, float leftStrength, float rightStrength) {
        render(font, text, size, color, matrix, x, y, z, MsdfTextMetrics.DEFAULT_THICKNESS, 0.5F,
                left, right, fadeWidth, leftStrength, rightStrength, TextEffects.NONE);
    }

    public static boolean isUsingFallback() {
        return lastFailure != null;
    }

    public static Throwable getLastFailure() {
        return lastFailure;
    }

    public static void onResourcesReloaded() {
        RenderSystem.assertOnRenderThread();
        if (lastFailure != null) LOGGER.info("Resources reloaded; retrying MSDF text rendering");
        lastFailure = null;
        MsdfBatch.cleanup();
        close();
    }

    public static void close() {
        RenderSystem.assertOnRenderThread();
        if (glyphAllocator != null) {
            glyphAllocator.close();
            glyphAllocator = null;
        }
    }

    static void reportFailure(Exception failure) {
        if (lastFailure == null) {
            lastFailure = failure;
            LOGGER.error("MSDF text rendering failed; using sized vanilla text until resources reload (F3+T)", failure);
        }
    }


    public static void renderText(MsdfFont font,String text,float size,int color,Matrix4f matrix,
                                  float x,float y,float z,float thickness,float smoothness,TextEffects effects) {
        if(effects==null) effects=TextEffects.NONE;
        render(font,text,size,color,matrix,x,y,z,thickness,smoothness,
                effects.left(),effects.right(),effects.fadeWidth(),effects.leftStrength(),effects.rightStrength(),effects);
    }

    private static void render(MsdfFont font, String text, float size, int color, Matrix4f matrix,
                               float x, float y, float z, float thickness, float smoothness,
                               float left, float right, float fadeWidth, float leftStrength, float rightStrength, TextEffects effects) {
        color = vorga.phazeclient.api.system.draw.PhazeAlpha.tint(color);
        if (text == null || text.isEmpty() || (color >>> 24) == 0 || !Float.isFinite(size) || size <= 0) return;
        RenderSystem.assertOnRenderThread();
        if (isUsingFallback() || font == null) {
            BatchedRectangle.flushIfBatching();
            fallback(font, text, size, thickness, color, matrix, x, y, z);
            return;
        }

        if (MsdfBatch.canDefer()) {
            defer(font, text, size, color, matrix, x, y, z, thickness, smoothness,
                    left, right, fadeWidth, leftStrength, rightStrength, effects);
            return;
        }

        BatchedRectangle.flushIfBatching();
        GuiDrawStats.msdfDraws++;

        try (TextRenderState state = new TextRenderState()) {
            RenderSystem.enableBlend();
            vorga.phazeclient.api.system.hud.HudCapture.guiBlendFunc();
            RenderSystem.disableCull();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager._activeTexture(GL13.GL_TEXTURE0);
            RenderSystem.setShaderTexture(0, font.getTextureId());

            ShaderProgram shader = RenderSystem.setShader(MSDF_FONT_SHADER_KEY);
            if (shader == null) throw new IllegalStateException("Missing MSDF shader: " + MSDF_FONT_SHADER_KEY);
            uniform(shader, "Range").set(font.getAtlas().range());
            uniform(shader, "Thickness").set(thickness);
            uniform(shader, "Smoothness").set(smoothness);
            uniform(shader, "Outline").set(effects.outline()?1:0);
            uniform(shader, "OutlineThickness").set(effects.outlineThickness());
            uniform(shader, "OutlineColor").set(((effects.outlineColor()>>>16)&255)/255F,((effects.outlineColor()>>>8)&255)/255F,(effects.outlineColor()&255)/255F,(effects.outlineColor()>>>24)/255F);
            uniform(shader, "EnableFadeout").set(effects.fadeout()?1:0);
            uniform(shader, "FadeoutStart").set(effects.fadeStart());
            uniform(shader, "FadeoutEnd").set(effects.fadeEnd());
            uniform(shader, "MaxWidth").set(effects.maxWidth());
            uniform(shader, "TextPosX").set(x);
            uniform(shader, "LabelFadeEnabled").set(fadeWidth > 0 ? 1 : 0);
            uniform(shader, "LabelFadeBounds").set(left, right, fadeWidth, 0.0F);
            uniform(shader, "LabelFadeStrength").set(leftStrength, rightStrength);
            uniform(shader, "ColorModulator").set(1.0F, 1.0F, 1.0F, 1.0F);

            drawGlyphs(font, text, size, thickness, color, matrix, x, y, z);
        } catch (Exception failure) {
            reportFailure(failure);
            fallback(font, text, size, thickness, color, matrix, x, y, z);
        }
    }

    private static void defer(MsdfFont font, String text, float size, int color, Matrix4f matrix,
                              float x, float y, float z, float thickness, float smoothness,
                              float left, float right, float fadeWidth, float leftStrength, float rightStrength, TextEffects effects) {
        float penX = x - MsdfTextMetrics.PEN_OFFSET_X;
        float baseline = y + size * MsdfTextMetrics.BASELINE_EM;
        float spacing = thickness * 0.5F * size;
        GuiBatch.Run run = MsdfBatch.begin(font.getTextureId(), font.getAtlas().range(), thickness, smoothness,
                new TextEffects(effects.outline(), effects.outlineThickness(), effects.outlineColor(), effects.fadeout(),effects.fadeStart(),effects.fadeEnd(),effects.maxWidth(),left,right,Math.max(0.0F,fadeWidth),leftStrength,rightStrength), x);
        try {
            font.applyGlyphs(matrix, run, text, size, spacing, 0.0F, penX, baseline, z, color);
        } catch (RuntimeException | Error failure) {
            BatchedRectangle.discardPending();
            throw failure;
        }
    }

    private static GlUniform uniform(ShaderProgram shader, String name) {
        GlUniform uniform = shader.getUniform(name);
        if (uniform == null) throw new IllegalStateException("MSDF shader is missing uniform: " + name);
        return uniform;
    }

    private static void drawGlyphs(MsdfFont font, String text, float size, float thickness, int color,
                                   Matrix4f matrix, float x, float y, float z) {
        if (glyphAllocator == null) glyphAllocator = new BufferAllocator(4096);
        try {
            BufferBuilder builder = new BufferBuilder(glyphAllocator, VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
            font.applyGlyphs(matrix, builder, text, size, thickness * 0.5F * size, 0.0F, x - MsdfTextMetrics.PEN_OFFSET_X, y + size * MsdfTextMetrics.BASELINE_EM, z, color);
            BuiltBuffer builtBuffer = builder.endNullable();
            if (builtBuffer != null) BufferRenderer.drawWithGlobalProgram(builtBuffer);
        } finally {
            try (var unused = glyphAllocator.getAllocated()) {
            }
            glyphAllocator.clear();
        }
    }

    private static void fallback(MsdfFont font, String text, float size, float thickness, int color,
                                 Matrix4f matrix, float x, float y, float z) {
        TextRenderer textRenderer = MC.textRenderer;
        if (textRenderer == null) return;
        float scaleY = MsdfTextMetrics.fallbackScaleY(size, textRenderer.fontHeight);
        float targetWidth = font == null ? 0 : font.getRenderedWidth(text, size, thickness);
        float scaleX = MsdfTextMetrics.fallbackScaleX(targetWidth, textRenderer.getWidth(text), scaleY);
        Matrix4f scaled = new Matrix4f(matrix).translate(x, y, z).scale(scaleX, scaleY, 1);
        try (TextRenderState state = new TextRenderState(true); BufferAllocator allocator = new BufferAllocator(4096)) {
            RenderSystem.setShaderColor(1, 1, 1, (color >>> 24) / 255.0F);
            VertexConsumerProvider.Immediate consumers = VertexConsumerProvider.immediate(allocator);
            textRenderer.draw(text, 0, 0, color | 0xFF000000, false, scaled, consumers, TextRenderer.TextLayerType.NORMAL, 0, 15728880);
            consumers.draw();
        }
    }
}
