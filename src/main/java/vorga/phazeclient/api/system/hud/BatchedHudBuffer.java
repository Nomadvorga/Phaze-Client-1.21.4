package vorga.phazeclient.api.system.hud;

import vorga.phazeclient.api.system.render.FramebufferDisposal;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import org.lwjgl.opengl.GL11C;
import vorga.phazeclient.api.system.shape.batched.BatchedRectangle;

public final class BatchedHudBuffer {
    public static final BatchedHudBuffer INSTANCE = new BatchedHudBuffer();

    private SimpleFramebuffer fbo;
    private int lastWidth = -1;
    private int lastHeight = -1;
    private final HudAnimationRefreshClock refreshClock = new HudAnimationRefreshClock();
    private boolean dirty = true;
    private boolean eventDriven;
    private java.util.List<HudBlurPlanner.Rect> blitRegions;
    private boolean hasContent = false;
    private int targetFps = 30;
    private Framebuffer realMainFramebuffer;
    private HudCapture capture;

    private BatchedHudBuffer() {
    }

    public void setTargetFps(int fps) {
        this.targetFps = Math.max(1, Math.min(360, fps));

    }

    public int getTargetFps() {
        return targetFps;
    }

    public void setEventDriven(boolean value) {
        if (eventDriven == value) return;
        eventDriven = value;
        if (!value) refreshClock.reset();
    }

    public void discardContent() {
        hasContent = false; blitRegions = null; eventDriven = false; refreshClock.reset(); dirty = true;
    }

    public void setBlitRegions(java.util.List<HudBlurPlanner.Rect> regions) { blitRegions = regions; }

    public void invalidate() {
        dirty = true;
    }

    public boolean hasContent() {
        return hasContent;
    }

    public SimpleFramebuffer getActiveCaptureFramebuffer() {
        return fbo != null && HudBuffer.activeCaptureTarget == fbo.fbo ? fbo : null;
    }

    public Framebuffer getRealMainFramebuffer() {
        return realMainFramebuffer;
    }

    public boolean shouldRefresh(boolean force) { return shouldRefresh(force, System.nanoTime()); }

    public boolean shouldRefresh(boolean force, long frameNanos) {
        MinecraftClient client = MinecraftClient.getInstance();
        boolean resized = client != null && client.getWindow() != null
                && (lastWidth != client.getWindow().getFramebufferWidth()
                || lastHeight != client.getWindow().getFramebufferHeight());
        if (force || dirty || !hasContent || resized) {
            return true;
        }
        return !eventDriven && refreshClock.due(frameNanos);
    }

    public boolean ensureFramebuffer() {
        try (Render2DState state = Render2DState.capture()) {
            return ensureFramebufferInternal();
        }
    }

    private boolean ensureFramebufferInternal() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getWindow() == null) {
            return false;
        }
        int w = mc.getWindow().getFramebufferWidth();
        int h = mc.getWindow().getFramebufferHeight();
        if (w <= 0 || h <= 0) {
            return false;
        }

        if (fbo == null || w != lastWidth || h != lastHeight) {
            if (fbo != null) {
                SimpleFramebuffer old = fbo;
                fbo = null;
                FramebufferDisposal.delete(old);
            }
            fbo = new SimpleFramebuffer(w, h, true);
            fbo.setTexFilter(GL11C.GL_NEAREST);
            lastWidth = w;
            lastHeight = h;
            hasContent = false;
            dirty = true;
        }
        return true;
    }

    public void beginCapture(long frameNanos) { beginCapture(); }

    public void beginCapture() {
        openCapture();
    }

    public HudCapture openCapture() {
        if (capture != null && capture.isClosed()) { capture = null; dirty = true; hasContent = false; }
        if (capture != null) throw new IllegalStateException("HUD capture already open");
        BatchedRectangle.flushIfBatching();
        Render2DState state = Render2DState.capture();
        long refreshStarted = System.nanoTime();
        HudCapture next = new HudCapture(state, () -> {
            capture = null;
            hasContent = true;
            dirty = false;
            refreshClock.captured(refreshStarted);
        }, () -> {
            capture = null;
            hasContent = false;
            dirty = true;
        });
        try {
            if (!ensureFramebufferInternal()) {
                next.close();
                return null;
            }
            MinecraftClient mc = MinecraftClient.getInstance();
            if (HudBuffer.activeCaptureTarget < 0) realMainFramebuffer = mc != null ? mc.getFramebuffer() : null;
            clearCaptureTarget();
            capture = next;
            return next;
        } catch (RuntimeException | Error failure) {
            try { next.close(); } catch (RuntimeException | Error cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
    }

    private void clearCaptureTarget() {
        GlStateManager._disableScissorTest();
        GlStateManager._colorMask(true, true, true, true);
        GlStateManager._depthMask(true);

        fbo.setClearColor(0.0F, 0.0F, 0.0F, 0.0F);
        fbo.clear();
        fbo.beginWrite(false);
        RenderSystem.viewport(0, 0, fbo.textureWidth, fbo.textureHeight);
        BatchedRectangle.setRenderTargetFbHeight(fbo.textureHeight);
        HudBuffer.activateCaptureTarget(fbo);
    }

    public void endCapture(boolean successful) {
        if (successful) endCapture(); else abortCapture();
    }

    public boolean isCaptureActive() { return capture != null && !capture.isClosed(); }

    public void endCapture() {
        if (capture == null) return;
        capture.commit();
        capture.close();
    }

    public void abortCapture() {
        if (capture != null) capture.abort();
    }

    public void blit(net.minecraft.client.gui.DrawContext context) {
        if (context != null) context.draw();
        blit();
    }

    public void blit() {
        if (fbo != null && hasContent) HudBlit.drawRegions(fbo, blitRegions);
    }

    public void cleanup() {
        abortCapture();
        realMainFramebuffer = null;
        refreshClock.reset();
        hasContent = false;
        dirty = true;
        lastWidth = -1;
        lastHeight = -1;
        if (fbo != null) {
            SimpleFramebuffer target = fbo;
            fbo = null;
            FramebufferDisposal.delete(target);
        }
    }
}
