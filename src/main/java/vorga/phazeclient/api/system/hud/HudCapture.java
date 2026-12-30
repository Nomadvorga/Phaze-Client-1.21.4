package vorga.phazeclient.api.system.hud;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.BufferAllocator;
import vorga.phazeclient.mixins.VertexConsumerProviderImmediateAccessor;
import vorga.phazeclient.api.system.snapshot.CardSnapshotCache;
import vorga.phazeclient.api.system.shape.batched.BatchedRectangle;

public final class HudCapture implements AutoCloseable {
    private static HudCapture active;
    private final HudCapture parent;
    private final Render2DState state;
    private final int previousTarget;
    private final Framebuffer previousFramebuffer;
    private final float previousHeight;
    private final Runnable publish, abort;
    private boolean committed, closed, successful;
    private boolean accumulateAlpha;
    private java.util.IdentityHashMap<VertexConsumerProvider.Immediate, NativeQueue> nativeQueues;
    private java.util.ArrayList<NativeQueue> nativeOrder;
    private VertexConsumerProvider.Immediate notedOriginal;
    private NativeQueue notedQueue;

    private static final class NativeQueue extends VertexConsumerProvider.Immediate implements AutoCloseable {
        NativeQueue(VertexConsumerProvider.Immediate original) {
            this(fixedLayers(original));
        }

        private NativeQueue(java.util.SequencedMap<RenderLayer, BufferAllocator> layers) {
            super(new BufferAllocator(4096), layers);
        }

        private static java.util.SequencedMap<RenderLayer, BufferAllocator> fixedLayers(
                VertexConsumerProvider.Immediate original) {
            var layers = new java.util.LinkedHashMap<RenderLayer, BufferAllocator>();
            // Preserve native fixed-layer draw order, without borrowing its buffers or
            // allocating unused native storage for every layer on every HUD refresh.
            for (RenderLayer layer : ((VertexConsumerProviderImmediateAccessor) original)
                    .phaze$getLayerBuffers().keySet()) layers.put(layer, null);
            return layers;
        }

        @Override public VertexConsumer getBuffer(RenderLayer layer) {
            if (layerBuffers.containsKey(layer) && layerBuffers.get(layer) == null)
                layerBuffers.put(layer, new BufferAllocator(256));
            return super.getBuffer(layer);
        }

        @Override public void close() {
            Throwable failure = null;
            // Do not end builders here: abort must also retire incomplete vertices.
            pending.clear();
            currentLayer = null;
            for (BufferAllocator buffer : layerBuffers.values()) {
                if (buffer == null) continue;
                try { buffer.close(); } catch (RuntimeException | Error problem) {
                    failure = combine(failure, problem);
                }
            }
            layerBuffers.clear();
            try { allocator.close(); } catch (RuntimeException | Error problem) {
                failure = combine(failure, problem);
            }
            rethrow(failure);
        }
    }

    /** Native GUI entrypoints borrow a queue owned only by the current capture. */
    public static VertexConsumerProvider.Immediate routeContext(DrawContext context,
                                                               VertexConsumerProvider.Immediate original) {
        HudCapture capture = active;
        if (capture == null || capture.closed || context == null || original == null) return original;
        if (capture.notedOriginal == original && capture.notedQueue != null) return capture.notedQueue;
        if (capture.nativeQueues == null) {
            capture.nativeQueues = new java.util.IdentityHashMap<>();
            capture.nativeOrder = new java.util.ArrayList<>();
        }
        NativeQueue queue = capture.nativeQueues.get(original);
        if (queue == null) {
            queue = new NativeQueue(original);
            capture.nativeQueues.put(original, queue);
            capture.nativeOrder.add(queue);
        }
        capture.notedOriginal = original;
        capture.notedQueue = queue;
        return queue;
    }

    public static void noteContext(DrawContext context) {
        HudCapture capture = active;
        if (capture == null || capture.closed || context == null) return;
        capture.notedOriginal = context.vertexConsumers;
        capture.notedQueue = capture.nativeQueues == null ? null : capture.nativeQueues.get(capture.notedOriginal);
    }

    private void flushNativeQueues() {
        if (nativeOrder != null) for (NativeQueue queue : nativeOrder) queue.draw();
    }

    private void releaseNativeQueues() {
        notedOriginal = null;
        notedQueue = null;
        if (nativeOrder == null) return;
        Throwable failure = null;
        for (NativeQueue queue : nativeOrder) {
            try { queue.close(); } catch (RuntimeException | Error problem) {
                if (failure == null) failure = problem; else failure.addSuppressed(problem);
            }
        }
        nativeOrder.clear();
        nativeQueues.clear();
        nativeOrder = null;
        nativeQueues = null;
        rethrow(failure);
    }

    HudCapture(Render2DState state, Runnable publish, Runnable abort) {
        this.state = state;
        this.publish = publish;
        this.abort = abort;
        previousTarget = HudBuffer.activeCaptureTarget;
        previousFramebuffer = HudBuffer.getActiveCaptureFramebuffer();
        previousHeight = BatchedRectangle.getRenderTargetFbHeight();
        parent = active;
        // Finish the parent's native stream while its target is still bound.
        try {
            if (parent != null) parent.flushNativeQueues();
        } catch (RuntimeException | Error failure) {
            try { state.close(); } catch (RuntimeException | Error cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
        active = this;
    }

    /** Opens a scoped native capture without taking ownership of the supplied target. */
    public static HudCapture begin(Framebuffer target) {
        java.util.Objects.requireNonNull(target, "target");
        BatchedRectangle.flushIfBatching();
        Render2DState state = Render2DState.capture();
        HudCapture capture = new HudCapture(state, () -> {}, () -> {});
        capture.accumulateAlpha();
        try {
            GlStateManager._disableScissorTest();
            GlStateManager._colorMask(true, true, true, true);
            GlStateManager._depthMask(true);
            target.beginWrite(false);
            RenderSystem.viewport(0, 0, target.textureWidth, target.textureHeight);
            BatchedRectangle.setRenderTargetFbHeight(target.textureHeight);
            HudBuffer.activateCaptureTarget(target);
            return capture;
        } catch (RuntimeException | Error failure) {
            try { capture.close(); } catch (RuntimeException | Error cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
    }

    public boolean isClosed() { return closed; }

    public boolean wasSuccessful() { return successful; }

    public void commit() { committed = true; }

    public static boolean isActive() { return active != null; }

    public void accumulateAlpha() { accumulateAlpha = true; }

    public static void guiBlendFunc() {
        if (active != null && active.accumulateAlpha
                && CardSnapshotCache.getActiveCaptureFramebuffer() == null) {
            RenderSystem.blendFuncSeparate(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA,
                    GlStateManager.SrcFactor.ONE, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
        } else {
            RenderSystem.defaultBlendFunc();
        }
    }

    void abort() {
        committed = false;
        close();
    }

    static void abortAll() {
        abortThrough(null);
    }

    public static void abortThrough(HudCapture owner) {
        if (owner != null && owner.closed) return;
        Throwable failure = null;
        while (active != null) {
            boolean last = active == owner;
            try { active.abort(); } catch (RuntimeException | Error cleanup) {
                if (failure == null) failure = cleanup; else failure.addSuppressed(cleanup);
            }
            if (last) break;
        }
        if (failure instanceof RuntimeException exception) throw exception;
        if (failure instanceof Error error) throw error;
    }

    public void close(boolean successful) {
        if (closed) return;
        if (successful) commit(); else committed = false;
        close();
    }

    @Override
    public void close() {
        if (closed) return;
        if (active != this) throw new IllegalStateException("HUD captures must close in reverse nesting order");
        closed = true;
        Throwable failure = null;
        try {
            if (committed) {
                BatchedRectangle.flushIfBatching();
                flushNativeQueues();
            }
            else BatchedRectangle.discardPending();
        } catch (RuntimeException | Error problem) {
            committed = false;
            failure = problem;
        }
        try { releaseNativeQueues(); } catch (RuntimeException | Error problem) {
            failure = combine(failure, problem);
        }
        HudBuffer.restoreCaptureTarget(previousTarget, previousFramebuffer);
        BatchedRectangle.restoreRenderTargetFbHeight(previousHeight);
        active = parent;
        try { state.close(); } catch (RuntimeException | Error problem) {
            failure = combine(failure, problem);
        }
        successful = committed && failure == null;
        try { if (successful) publish.run(); else abort.run(); } catch (RuntimeException | Error problem) {
            failure = combine(failure, problem);
        }
        rethrow(failure);
    }

    private static Throwable combine(Throwable first, Throwable next) {
        if (first == null) return next;
        if (first != next) first.addSuppressed(next);
        return first;
    }

    private static void rethrow(Throwable failure) {
        if (failure instanceof RuntimeException exception) throw exception;
        if (failure instanceof Error error) throw error;
    }
}
