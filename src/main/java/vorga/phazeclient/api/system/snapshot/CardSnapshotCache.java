package vorga.phazeclient.api.system.snapshot;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.gl.ShaderProgramKey;
import net.minecraft.client.gl.Defines;
import net.minecraft.util.Identifier;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL40C;
import vorga.phazeclient.api.system.shape.ShapeProperties;
import vorga.phazeclient.api.system.draw.GuiProjection;
import vorga.phazeclient.api.system.shape.implement.Rectangle;
import vorga.phazeclient.api.system.shape.batched.BatchedRectangle;
import vorga.phazeclient.api.system.hud.Render2DState;

import java.util.ArrayList;
import java.nio.ByteBuffer;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

public final class CardSnapshotCache {
    private static final ShaderProgramKey SATURATION_SHADER = new ShaderProgramKey(
            Identifier.of("phaze", "core/snapshot_saturation"), VertexFormats.POSITION_TEXTURE_COLOR, Defines.EMPTY);
    private static final Rectangle RECTANGLE = new Rectangle();
    private static final Map<Object, Snapshot> CACHE = new IdentityHashMap<>();

    private static CaptureState active = null;

    private CardSnapshotCache() {
    }

    public static final class Snapshot {
        Framebuffer fbo;
        int fbWidth;
        int fbHeight;
        boolean useDepth;
        public int hash;
        public boolean populated;
    }

    private static final class CaptureState {
        Snapshot snapshot;
        float savedTargetHeight;
        Render2DState renderState;
        GuiProjection.TargetSize targetSize;
    }

    private static final class FramebufferState implements AutoCloseable {
        private final int draw = GL11.glGetInteger(GL30C.GL_DRAW_FRAMEBUFFER_BINDING);
        private final int read = GL11.glGetInteger(GL30C.GL_READ_FRAMEBUFFER_BINDING);
        private final int[] viewport = new int[4];

        private FramebufferState() {
            GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        }

        @Override
        public void close() {
            GlStateManager._glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, draw);
            GlStateManager._glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, read);
            RenderSystem.viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
        }
    }

    public static Snapshot getOrCreate(Object key, int fbWidth, int fbHeight) {
        return getOrCreate(key, fbWidth, fbHeight, false);
    }

    public static Snapshot getOrCreate(
            Object key,
            int fbWidth,
            int fbHeight,
            boolean useDepth
    ) {
        if (fbWidth <= 0 || fbHeight <= 0) {
            throw new IllegalArgumentException("Snapshot framebuffer dimensions must be positive");
        }
        Snapshot snap = CACHE.computeIfAbsent(key, k -> new Snapshot());
        if (snap.fbo == null
                || snap.fbWidth != fbWidth
                || snap.fbHeight != fbHeight
                || snap.useDepth != useDepth) {
            if (active != null && active.snapshot == snap) {
                throw new IllegalStateException("Cannot resize an active snapshot");
            }
            try (FramebufferState ignored = new FramebufferState()) {
                if (snap.fbo != null) {
                    vorga.phazeclient.api.system.render.FramebufferDisposal.delete(snap.fbo);
                    snap.fbo = null;
                }
                snap.populated = false;
                snap.fbo = new SimpleFramebuffer(fbWidth, fbHeight, useDepth);
                snap.fbo.setTexFilter(GL11C.GL_LINEAR);
                snap.fbWidth = fbWidth;
                snap.fbHeight = fbHeight;
                snap.useDepth = useDepth;
            }
        }
        return snap;
    }

    public static void invalidate(Object key) {
        Snapshot snap = CACHE.get(key);
        if (active != null && active.snapshot == snap) {
            endCapture(false);
        }
        CACHE.remove(key);
        if (snap != null && snap.fbo != null) {
            try (FramebufferState ignored = new FramebufferState()) {
                vorga.phazeclient.api.system.render.FramebufferDisposal.delete(snap.fbo);
                snap.fbo = null;
                snap.populated = false;
            }
        }
    }

    public static void clearAll() {
        endCapture(false);
        List<Snapshot> snapshots = new ArrayList<>(CACHE.values());
        CACHE.clear();
        if (snapshots.isEmpty()) return;
        try (FramebufferState ignored = new FramebufferState()) {
            for (Snapshot s : snapshots) {
                if (s.fbo != null) {
                    vorga.phazeclient.api.system.render.FramebufferDisposal.delete(s.fbo);
                    s.fbo = null;
                    s.populated = false;
                }
            }
        }
    }

    public static void beginCapture(Snapshot snapshot, float widthGui, float heightGui) {
        if (active != null) throw new IllegalStateException("Snapshot captures cannot be nested");
        if (!(widthGui > 0) || !(heightGui > 0) || !Float.isFinite(widthGui) || !Float.isFinite(heightGui)) {
            throw new IllegalArgumentException("Snapshot dimensions must be positive");
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getFramebuffer() == null || snapshot == null || snapshot.fbo == null) {
            return;
        }

        BatchedRectangle.flushIfBatching();

        CaptureState s = new CaptureState();
        s.snapshot = snapshot;
        s.renderState = Render2DState.capture();
        s.savedTargetHeight = BatchedRectangle.getRenderTargetFbHeight();
        active = s;
        snapshot.populated = false;
        try {
            s.targetSize = GuiProjection.targetSize(widthGui, heightGui);
            RenderSystem.disableScissor();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            snapshot.fbo.setClearColor(0.0F, 0.0F, 0.0F, 0.0F);
            snapshot.fbo.clear();
            snapshot.fbo.beginWrite(true);
            RenderSystem.viewport(0, 0, snapshot.fbWidth, snapshot.fbHeight);

            Matrix4f cardProj = new Matrix4f().setOrtho(0.0F, widthGui, heightGui, 0.0F, 1000.0F, 21000.0F);
            RenderSystem.setProjectionMatrix(cardProj, ProjectionType.ORTHOGRAPHIC);
            BatchedRectangle.setRenderTargetFbHeight(snapshot.fbHeight);
        } catch (RuntimeException | Error failure) {
            try {
                endCapture(false);
            } catch (RuntimeException | Error cleanupFailure) {
                failure.addSuppressed(cleanupFailure);
            }
            throw failure;
        }
    }

    public static void endCapture() {
        endCapture(true);
    }

    public static void endCapture(boolean completed) {
        if (active == null) {
            return;
        }
        CaptureState s = active;
        active = null;

        boolean flushed = false;
        try {
            if (completed) {
                BatchedRectangle.flushIfBatching();
                flushed = true;
            } else {
                BatchedRectangle.discardPending();
            }
        } finally {
            try {
                BatchedRectangle.restoreRenderTargetFbHeight(s.savedTargetHeight);
            } finally {
                restoreCaptureState(s);
                s.snapshot.populated = completed && flushed;
            }
        }
    }

    private static void restoreCaptureState(CaptureState s) {
        try {
            if (s.targetSize != null) s.targetSize.close();
        } finally {
            s.renderState.close();
        }
    }

    public static Framebuffer getActiveCaptureFramebuffer() {
        CaptureState capture = active;
        return capture == null || capture.snapshot == null ? null : capture.snapshot.fbo;
    }

    public static void rebindActiveCaptureTarget() {
        if (active == null || active.snapshot == null
                || active.snapshot.fbo == null) {
            return;
        }
        active.snapshot.fbo.beginWrite(false);
        RenderSystem.viewport(
                0, 0, active.snapshot.fbWidth, active.snapshot.fbHeight
        );
    }

    public static boolean hasVisiblePixels(Snapshot snapshot) {
        if (snapshot == null || snapshot.fbo == null
                || snapshot.fbWidth <= 0 || snapshot.fbHeight <= 0) {
            return false;
        }
        int previousRead = GL11.glGetInteger(
                GL30C.GL_READ_FRAMEBUFFER_BINDING
        );
        int readWidth = Math.min(snapshot.fbWidth, 32);
        int readHeight = Math.min(snapshot.fbHeight, 32);
        int readX = (snapshot.fbWidth - readWidth) / 2;
        int readY = (snapshot.fbHeight - readHeight) / 2;
        ByteBuffer pixels = BufferUtils.createByteBuffer(
                readWidth * readHeight * 4
        );
        try {
            GlStateManager._glBindFramebuffer(
                    GL30C.GL_READ_FRAMEBUFFER, snapshot.fbo.fbo
            );
            GL11.glReadPixels(
                    readX, readY, readWidth, readHeight,
                    GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels
            );
            for (int i = 3; i < pixels.capacity(); i += 4) {
                if ((pixels.get(i) & 0xFF) > 2) {
                    return true;
                }
            }
            return false;
        } finally {
            GlStateManager._glBindFramebuffer(
                    GL30C.GL_READ_FRAMEBUFFER, previousRead
            );
        }
    }

    public static void blit(DrawContext context, Snapshot snapshot, float x, float y, float widthGui, float heightGui, float alpha) {
        blitSaturation(context, snapshot, x, y, widthGui, heightGui, alpha, -1.0F);
    }

    public static void blitSaturation(DrawContext context, Snapshot snapshot, float x, float y,
                                     float widthGui, float heightGui, float alpha, float saturation) {
        blitSaturation(context, snapshot, x, y, widthGui, heightGui, alpha, saturation, 0.0F);
    }

    public static void blitSaturation(DrawContext context, Snapshot snapshot, float x, float y,
                                     float widthGui, float heightGui, float alpha, float saturation, float cornerRadius) {
        if (snapshot == null || snapshot.fbo == null || !snapshot.populated) {
            return;
        }

        BatchedRectangle.flushIfBatching();

        Matrix4f matrix = context.getMatrices().peek().getPositionMatrix();

        int alphaByte = Math.max(0, Math.min(255, Math.round(alpha * 255.0F)));
        int color = (alphaByte << 24) | 0x00FFFFFF;

        RenderSystem.enableBlend();
        vorga.phazeclient.api.system.hud.HudCapture.guiBlendFunc();
        RenderSystem.setShaderTexture(0, snapshot.fbo.getColorAttachment());
        if (saturation < 0) {
            RenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
        } else {
            var shader = RenderSystem.setShader(SATURATION_SHADER);
            if (shader == null) return;
            shader.getUniformOrDefault("Saturation").set(saturation);
            shader.getUniformOrDefault("CornerRadius").set(cornerRadius);
        }

        BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        buffer.vertex(matrix, x, y, 0.0F).texture(0.0F, 1.0F).color(color);
        buffer.vertex(matrix, x, y + heightGui, 0.0F).texture(0.0F, 0.0F).color(color);
        buffer.vertex(matrix, x + widthGui, y + heightGui, 0.0F).texture(1.0F, 0.0F).color(color);
        buffer.vertex(matrix, x + widthGui, y, 0.0F).texture(1.0F, 1.0F).color(color);

        BufferRenderer.drawWithGlobalProgram(buffer.end());
        RenderSystem.disableBlend();
    }

    public static void blitPremultiplied(DrawContext context, Snapshot snapshot, float x, float y,
                                         float widthGui, float heightGui, float alpha) {
        if (snapshot == null || snapshot.fbo == null || !snapshot.populated) {
            return;
        }
        BatchedRectangle.flushIfBatching();
        Matrix4f matrix = context.getMatrices().peek().getPositionMatrix();
        int channel = Math.max(0, Math.min(255, Math.round(alpha * 255.0F)));
        int color = channel << 24 | channel << 16 | channel << 8 | channel;

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.ONE, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
        RenderSystem.setShaderTexture(0, snapshot.fbo.getColorAttachment());
        RenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);

        BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        buffer.vertex(matrix, x, y, 0.0F).texture(0.0F, 1.0F).color(color);
        buffer.vertex(matrix, x, y + heightGui, 0.0F).texture(0.0F, 0.0F).color(color);
        buffer.vertex(matrix, x + widthGui, y + heightGui, 0.0F).texture(1.0F, 0.0F).color(color);
        buffer.vertex(matrix, x + widthGui, y, 0.0F).texture(1.0F, 1.0F).color(color);

        BufferRenderer.drawWithGlobalProgram(buffer.end());
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    public static void blitRounded(
            DrawContext context,
            Snapshot snapshot,
            float x,
            float y,
            float widthGui,
            float heightGui,
            float alpha,
            float round,
            int backgroundColor
    ) {
        if (snapshot == null || snapshot.fbo == null || !snapshot.populated) {
            return;
        }

        BatchedRectangle.flushIfBatching();
        RECTANGLE.render(ShapeProperties.create(context.getMatrices(), x, y, widthGui, heightGui)
                .round(round)
                .color(backgroundColor)
                .build());
        BatchedRectangle.flushIfBatching();

        Matrix4f matrix = context.getMatrices().peek().getPositionMatrix();
        int alphaByte = Math.max(0, Math.min(255, Math.round(alpha * 255.0F)));
        int color = (alphaByte << 24) | 0x00FFFFFF;

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GL40C.GL_DST_ALPHA, GL40C.GL_ONE_MINUS_DST_ALPHA);
        RenderSystem.setShaderTexture(0, snapshot.fbo.getColorAttachment());
        RenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);

        BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        buffer.vertex(matrix, x, y, 0.0F).texture(0.0F, 1.0F).color(color);
        buffer.vertex(matrix, x, y + heightGui, 0.0F).texture(0.0F, 0.0F).color(color);
        buffer.vertex(matrix, x + widthGui, y + heightGui, 0.0F).texture(1.0F, 0.0F).color(color);
        buffer.vertex(matrix, x + widthGui, y, 0.0F).texture(1.0F, 1.0F).color(color);

        BufferRenderer.drawWithGlobalProgram(buffer.end());
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    public static void copyRegionFromFramebuffer(Snapshot snapshot, Framebuffer source, int srcX, int srcY, int srcWidth, int srcHeight) {
        if (snapshot == null || snapshot.fbo == null || source == null || srcWidth <= 0 || srcHeight <= 0) {
            return;
        }

        BatchedRectangle.flushIfBatching();

        int previousRead = GL11.glGetInteger(GL30C.GL_READ_FRAMEBUFFER_BINDING);
        int previousDraw = GL11.glGetInteger(GL30C.GL_DRAW_FRAMEBUFFER_BINDING);

        GlStateManager._glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, source.fbo);
        GlStateManager._glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, snapshot.fbo.fbo);
        GL30C.glBlitFramebuffer(
                srcX,
                srcY,
                srcX + srcWidth,
                srcY + srcHeight,
                0,
                0,
                snapshot.fbWidth,
                snapshot.fbHeight,
                GL11C.GL_COLOR_BUFFER_BIT,
                GL11C.GL_LINEAR
        );
        GlStateManager._glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, previousRead);
        GlStateManager._glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, previousDraw);
        snapshot.populated = true;
    }
}
