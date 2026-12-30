package vorga.phazeclient.api.system.hud;

import vorga.phazeclient.api.system.render.FramebufferDisposal;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import org.lwjgl.opengl.GL11C;
import vorga.phazeclient.api.system.shape.batched.BatchedRectangle;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

public class HudBuffer {
    public static volatile int activeCaptureTarget = -1;
    private static Framebuffer activeCaptureFramebuffer;
    private static Framebuffer realMainFramebuffer;
    private static final Set<HudBuffer> BUFFERS = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
    private HudCapture capture;

    private final int textureFilter;

    public HudBuffer() { this(GL11C.GL_NEAREST); }

    public HudBuffer(int textureFilter) {
        this.textureFilter = textureFilter;
        BUFFERS.add(this);
    }

    public static Framebuffer getActiveCaptureFramebuffer() {
        return activeCaptureFramebuffer != null && activeCaptureTarget == activeCaptureFramebuffer.fbo
                ? activeCaptureFramebuffer : null;
    }

    public static Framebuffer getRealMainFramebuffer() { return realMainFramebuffer; }

    static void activateCaptureTarget(Framebuffer framebuffer) {
        if (activeCaptureTarget < 0) realMainFramebuffer = MinecraftClient.getInstance().getFramebuffer();
        activeCaptureFramebuffer = framebuffer;
        activeCaptureTarget = framebuffer.fbo;
    }

    static void restoreCaptureTarget(int target, Framebuffer framebuffer) {
        activeCaptureTarget = target;
        activeCaptureFramebuffer = framebuffer;
    }

    static void resetCaptureTarget() {
        restoreCaptureTarget(-1, null);
        realMainFramebuffer = null;
    }

    public static void cleanupAll() {
        RuntimeException failure = null;
        for (HudBuffer buffer : BUFFERS.toArray(HudBuffer[]::new)) {
            try { buffer.cleanup(); } catch (RuntimeException e) {
                if (failure == null) failure = e; else failure.addSuppressed(e);
            }
        }
        if (failure != null) throw failure;
    }

    public static void abortAllCaptures() {
        HudCapture.abortAll();
    }

    private SimpleFramebuffer framebuffer;
    private boolean hasContent = false;
    private int lastScreenWidth = 0;
    private int lastScreenHeight = 0;

    public void beginCapture() {
        openCapture();
    }

    public HudCapture openCapture() {
        if (capture != null && capture.isClosed()) { capture = null; hasContent = false; }
        if (capture != null) throw new IllegalStateException("HUD capture already open");
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getWindow() == null) return null;
        int width = mc.getWindow().getFramebufferWidth();
        int height = mc.getWindow().getFramebufferHeight();
        if (width <= 0 || height <= 0) return null;
        BatchedRectangle.flushIfBatching();
        Render2DState state = Render2DState.capture();
        HudCapture next = new HudCapture(state, () -> {
            capture = null;
            hasContent = true;
        }, () -> { capture = null; hasContent = false; });
        try {
            if (framebuffer == null || lastScreenWidth != width || lastScreenHeight != height) {
                if (framebuffer != null) {
                    SimpleFramebuffer old = framebuffer;
                    framebuffer = null;
                    FramebufferDisposal.delete(old);
                }
                framebuffer = new SimpleFramebuffer(width, height, true);
                framebuffer.setTexFilter(textureFilter);
                lastScreenWidth = width;
                lastScreenHeight = height;
                hasContent = false;
            }
            GlStateManager._disableScissorTest();
            GlStateManager._colorMask(true, true, true, true);
            GlStateManager._depthMask(true);
            framebuffer.setClearColor(0, 0, 0, 0);
            framebuffer.clear();
            framebuffer.beginWrite(false);
            RenderSystem.viewport(0, 0, width, height);
            BatchedRectangle.setRenderTargetFbHeight(height);
            activateCaptureTarget(framebuffer);
            capture = next;
            return next;
        } catch (RuntimeException | Error failure) {
            try { next.close(); } catch (RuntimeException | Error cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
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

    public void bindCaptureTarget() {
        if (capture != null && framebuffer != null) {
            framebuffer.beginWrite(false);
            activateCaptureTarget(framebuffer);
        }
    }

    public boolean hasContent() {
        return hasContent;
    }

    public boolean queueCached(net.minecraft.client.gui.DrawContext context, HudCachedTransform captured, float x, float y, float scale) {
        if (context == null) return false;
        context.draw();
        return drawCached(captured, x, y, scale);
    }

    public boolean drawCached() {
        return framebuffer != null && hasContent && HudBlit.draw(framebuffer);
    }

    public boolean drawCached(HudCachedTransform captured, float x, float y, float scale) {
        return framebuffer != null && hasContent && captured != null
                && HudBlit.drawTransformed(framebuffer, captured, x, y, scale);
    }

    public void invalidate() {
        hasContent = false;
    }

    public void cleanup() {
        abortCapture();
        invalidate();
        lastScreenWidth = lastScreenHeight = 0;
        if (framebuffer != null) {
            SimpleFramebuffer target = framebuffer;
            framebuffer = null;
            hasContent = false;
            FramebufferDisposal.delete(target);
        }
        hasContent = false;
    }
}
