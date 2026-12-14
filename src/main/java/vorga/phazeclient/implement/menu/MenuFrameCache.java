package vorga.phazeclient.implement.menu;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.resource.ReloadableResourceManagerImpl;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.SynchronousResourceReloader;
import org.joml.Matrix4f;
import vorga.phazeclient.api.system.animation.FrameRepaint;
import vorga.phazeclient.api.system.cursor.CursorManager;
import vorga.phazeclient.api.system.hud.HudBuffer;
import vorga.phazeclient.api.system.hud.Render2DState;
import vorga.phazeclient.api.system.snapshot.CardSnapshotCache;
import vorga.phazeclient.api.system.hud.HudCapture;
import vorga.phazeclient.api.system.shape.batched.BatchedRectangle;
import vorga.phazeclient.api.system.shape.batched.GuiClipState;
import vorga.phazeclient.api.system.shape.batched.GuiDrawStats;

import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Menu layers share the HUD framebuffer lifecycle and own their refresh schedule. Content is refreshed on
 * input, animation deadlines, published-data invalidation, or at most every 250 ms while idle.
 * A live island splits cached content into the original under/island/over draw order.
 */
public final class MenuFrameCache {
    static final long IDLE_REFRESH_NANOS = 250_000_000L;
    static final long INPUT_SETTLE_NANOS = 150_000_000L;
    private static final AtomicLong resources = new AtomicLong();
    private static ResourceManager registeredManager;
    private static boolean enabled = true;
    private static MenuFrameCache capturing;

    private final HudBuffer under = new HudBuffer();
    private final HudBuffer over = new HudBuffer();
    private final State state = new State();
    private long resourceVersion = resources.get();
    private int cursorShape = CursorManager.SHAPE_ARROW;
    private int cursorPriority;
    private HudCapture capture;
    private FrameTarget target;
    private Island island;

    /** Pure refresh policy, also exercised without a renderer or GPU. */
    static final class State {
        private long key, version, epoch, repaintAtNanos, liveUntilNanos;
        private boolean valid, settling;

        boolean mayReplay(long now, long nextKey, long nextVersion) {
            if (settling && now - liveUntilNanos >= 0) settling = false;
            return valid && !settling && nextKey == key && nextVersion == version
                    && repaintAtNanos != Long.MIN_VALUE && now - repaintAtNanos < 0;
        }

        long begin() {
            valid = false;
            return epoch;
        }

        void complete(long token, long key, long now, long deadline, long beforeVersion,
                      long afterVersion, boolean successful) {
            this.key = key;
            version = beforeVersion;
            repaintAtNanos = deadline == Long.MIN_VALUE ? Long.MIN_VALUE
                    : deadline == Long.MAX_VALUE || deadline - now > IDLE_REFRESH_NANOS
                    ? now + IDLE_REFRESH_NANOS : deadline;
            valid = successful && token == epoch && beforeVersion == afterVersion;
        }

        void invalidate(long now) {
            epoch++;
            valid = false;
            settling = true;
            liveUntilNanos = now + INPUT_SETTLE_NANOS;
        }

        void release() {
            epoch++;
            valid = settling = false;
        }
    }

    // 1.21.4 draws immediately. GlStateManagerScissorMixin mirrors the effective pixel clip.
    record Clip(boolean enabled, int x, int y, int width, int height) {
        static Clip current() {
            return new Clip(GuiClipState.isEnabled(), GuiClipState.boxX(), GuiClipState.boxY(),
                    GuiClipState.boxWidth(), GuiClipState.boxHeight());
        }

        boolean matches() {
            return enabled == GuiClipState.isEnabled() && (!enabled || x == GuiClipState.boxX()
                    && y == GuiClipState.boxY() && width == GuiClipState.boxWidth() && height == GuiClipState.boxHeight());
        }

        void apply() {
            if (enabled) RenderSystem.enableScissor(x, y, width, height);
            else RenderSystem.disableScissor();
        }
    }

    private record FrameTarget(Framebuffer main, int fbo, int color, int depth,
                               int width, int height, int scaledWidth, int scaledHeight,
                               double guiScale, Matrix4f matrix, Clip clip) {
        static FrameTarget current(DrawContext context) {
            MinecraftClient client = MinecraftClient.getInstance();
            Framebuffer main = client.getFramebuffer();
            var window = client.getWindow();
            return new FrameTarget(main, main.fbo, main.getColorAttachment(), main.getDepthAttachment(),
                    main.textureWidth, main.textureHeight, window.getScaledWidth(), window.getScaledHeight(),
                    window.getScaleFactor(), new Matrix4f(context.getMatrices().peek().getPositionMatrix()), Clip.current());
        }

        boolean matches(DrawContext context) {
            MinecraftClient client = MinecraftClient.getInstance();
            var window = client.getWindow();
            return main == client.getFramebuffer() && main.fbo == fbo && color == main.getColorAttachment()
                    && depth == main.getDepthAttachment() && width == main.textureWidth && height == main.textureHeight
                    && width == window.getFramebufferWidth() && height == window.getFramebufferHeight()
                    && scaledWidth == window.getScaledWidth() && scaledHeight == window.getScaledHeight()
                    && guiScale == window.getScaleFactor() && matrix.equals(context.getMatrices().peek().getPositionMatrix()) && clip.matches();
        }
    }

    record Island(Consumer<DrawContext> draw, MatrixStack.Entry transform, Clip clip) {
        void run(DrawContext context) {
            run(context, context.getMatrices(), Clip::apply, () -> flush(context), BatchedRectangle::discardPending);
        }

        // Separate the GPU operations so the real stack and failure paths can be exercised headlessly.
        void run(DrawContext context, MatrixStack matrices, Consumer<Clip> apply, Runnable drain, Runnable discard) {
            Clip outer = Clip.current();
            long parentDeadline = FrameRepaint.deadline();
            // Preserve Entry's normal-normalization flag as well as both matrices.
            int depth = matrices.stack.size();
            matrices.stack.addLast(transform.copy());
            try {
                apply.accept(clip);
                draw.accept(context);
                drain.run();
            } catch (RuntimeException | Error failure) {
                try { discard.run(); }
                catch (RuntimeException | Error cleanup) { failure.addSuppressed(cleanup); }
                throw failure;
            } finally {
                while (matrices.stack.size() > depth) matrices.pop();
                FrameRepaint.reset();
                FrameRepaint.at(parentDeadline);
                apply.accept(outer);
            }
        }
    }

    private static void flush(DrawContext context) {
        BatchedRectangle.flushIfBatching();
        context.draw();
    }

    static void setEnabled(boolean value) { enabled = value; }

    /** Safe on a reload thread; each owner releases old targets before its next render. */
    public static void onResourcesReloaded() {
        resources.incrementAndGet();
        FrameRepaint.invalidate();
    }

    private static void trackResources(ResourceManager manager) {
        if (manager == registeredManager || !(manager instanceof ReloadableResourceManagerImpl reloadable)) return;
        registeredManager = manager;
        reloadable.registerReloader((SynchronousResourceReloader) ignored -> onResourcesReloaded());
        onResourcesReloaded();
    }

    /** One live preview at its original place in the draw order; the callback must resolve current data. */
    public static void island(DrawContext context, Consumer<DrawContext> draw) {
        MenuFrameCache cache = capturing;
        if (cache == null || cache.island != null) {
            draw.accept(context);
            if (cache != null) FrameRepaint.now();
            return;
        }
        cache.splitAt(context, draw);
    }

    void invalidate() { state.invalidate(System.nanoTime()); }

    private static boolean canCapture() {
        if (HudCapture.isActive() || HudBuffer.activeCaptureTarget >= 0 || capturing != null || BatchedRectangle.isFlushing()
                || CardSnapshotCache.getActiveCaptureFramebuffer() != null) return false;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getWindow() == null) return false;
        Framebuffer main = client.getFramebuffer();
        return main != null && main.getColorAttachment() > 0 && (!main.useDepthAttachment || main.getDepthAttachment() > 0)
                && main.textureWidth > 0 && main.textureHeight > 0
                && main.textureWidth == client.getWindow().getFramebufferWidth()
                && main.textureHeight == client.getWindow().getFramebufferHeight()
                && Render2DState.isDrawTarget(main.fbo);
    }

    void render(DrawContext context, long key, boolean cacheable, Runnable content) {
        if (!enabled || !cacheable || !canCapture()) {
            state.begin();
            island = null;
            content.run();
            return;
        }
        trackResources(MinecraftClient.getInstance().getResourceManager());
        long generation = resources.get();
        if (resourceVersion != generation) {
            release();
            resourceVersion = generation;
        }
        long now = System.nanoTime(), version = FrameRepaint.version();
        flush(context);
        if (state.mayReplay(now, key, version) && target != null && target.matches(context)) {
            try {
                if (replay(context)) {
                    CursorManager.replayRequest(cursorShape, cursorPriority);
                    GuiDrawStats.menuReplays++;
                    return;
                }
            } catch (RuntimeException | Error failure) {
                state.begin();
                throw failure;
            }
        }

        int shapeBefore = CursorManager.requestedShape(), priorityBefore = CursorManager.requestedPriority();
        long token = state.begin();
        island = null;
        FrameTarget frame = FrameTarget.current(context);
        target = frame;
        FrameRepaint.reset();
        capture = under.openCapture();
        capture.accumulateAlpha();
        capturing = this;
        boolean drawn = false;
        Throwable failure = null;
        try {
            frame.clip.apply();
            content.run();
            flush(context);
            drawn = true;
        } catch (RuntimeException | Error problem) {
            failure = problem;
            throw problem;
        } finally {
            capturing = null;
            try {
                closeCapture(drawn);
            } catch (RuntimeException | Error cleanup) {
                if (failure != null) failure.addSuppressed(cleanup);
                else throw cleanup;
            } finally {
                frame.clip.apply();
            }
        }
        GuiDrawStats.menuCaptures++;
        boolean complete = target == frame && under.hasContent() && (island == null || over.hasContent()) && frame.matches(context);
        state.complete(token, key, now, FrameRepaint.deadline(), version, FrameRepaint.version(), complete);
        boolean cursorChanged = CursorManager.requestedShape() != shapeBefore || CursorManager.requestedPriority() != priorityBefore;
        cursorShape = cursorChanged ? CursorManager.requestedShape() : CursorManager.SHAPE_ARROW;
        cursorPriority = cursorChanged ? CursorManager.requestedPriority() : 0;
        FrameRepaint.reset();
        if (!(island == null ? under : over).drawCached()) state.begin();
    }

    private void closeCapture(boolean successful) {
        HudCapture open = capture;
        capture = null;
        if (open == null) return;
        try {
            if (successful) {
                open.commit();
                open.close();
            } else HudCapture.abortThrough(open);
        } catch (RuntimeException | Error failure) {
            try { HudCapture.abortThrough(open); }
            catch (RuntimeException | Error cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
    }

    private void splitAt(DrawContext context, Consumer<DrawContext> draw) {
        Clip clip = Clip.current();
        Island split = new Island(draw, context.getMatrices().peek().copy(), clip);
        flush(context);
        closeCapture(true);
        if (!under.hasContent()) throw new IllegalStateException("Menu layer under the island was not captured");
        if (!under.drawCached()) throw new IllegalStateException("Failed to composite menu layer");
        island = split;
        split.run(context);
        capture = over.openCapture();
        capture.accumulateAlpha();
        clip.apply();
    }

    private boolean replay(DrawContext context) {
        if (island == null) return under.drawCached();
        if (!under.hasContent() || !over.hasContent()) return false;
        if (!under.drawCached()) return false;
        island.run(context);
        return over.drawCached();
    }

    void release() {
        state.release();
        try {
            if (capture != null) closeCapture(false);
        }
        finally {
            try { disposeLayers(); }
            finally {
                target = null;
                island = null;
            }
        }
    }

    private void disposeLayers() {
        if (target == null) return;
        // Deleting an FBO unbinds the caller's target, including on resource reload.
        try (Render2DState ignored = Render2DState.capture()) {
            try { under.cleanup(); }
            finally { over.cleanup(); }
        }
    }
}
