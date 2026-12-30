package vorga.phazeclient.api.system.hud;

import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.BufferAllocator;
import vorga.phazeclient.mixins.VertexConsumerProviderImmediateAccessor;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.SequencedMap;

/** Real native builders/allocators, no window, framebuffer, mixin launcher or GL draw. */
public final class HudCaptureQueueChecks {
    private static int checks;

    private static final class Original extends VertexConsumerProvider.Immediate
            implements VertexConsumerProviderImmediateAccessor, AutoCloseable {
        Original(SequencedMap<RenderLayer, BufferAllocator> fixed) { super(new BufferAllocator(256), fixed); }
        @Override public SequencedMap<RenderLayer, BufferAllocator> phaze$getLayerBuffers() { return layerBuffers; }
        @Override public Map<RenderLayer, BufferBuilder> phaze$getPendingLayers() { return pending; }
        @Override public void close() {
            pending.clear();
            allocator.close();
            for (var buffer : layerBuffers.values()) buffer.close();
        }
    }

    public static void main(String[] args) throws Exception {
        SharedConstants.createGameVersion();
        Bootstrap.initialize();
        var fixed = new LinkedHashMap<RenderLayer, BufferAllocator>();
        fixed.put(RenderLayer.getGuiOverlay(), new BufferAllocator(256));
        fixed.put(RenderLayer.getGui(), new BufferAllocator(256));
        try (var original = new Original(fixed); var unrelated = new Original(new LinkedHashMap<>())) {
            DrawContext context = context(original);
            DrawContext sameProvider = context(original);
            DrawContext otherContext = context(unrelated);
            check(HudCapture.routeContext(context, original) == original, "outside capture keeps exact original");
            HudCapture.noteContext(context);
            check(!HudCapture.isActive(), "outside note does not open a capture");
            original.getBuffer(RenderLayer.getGui()).vertex(1, 2, 0); // Intentionally incomplete foreign vertex.
            BufferBuilder foreign = original.phaze$getPendingLayers().get(RenderLayer.getGui());
            int[] callbacks = new int[2];
            HudCapture registrationOnly = capture(callbacks);
            HudCapture.noteContext(context);
            Field queues = HudCapture.class.getDeclaredField("nativeQueues");
            queues.setAccessible(true);
            check(queues.get(registrationOnly) == null, "custom-only context registration allocates no queues");
            registrationOnly.close();
            Field noted = HudCapture.class.getDeclaredField("notedOriginal");
            noted.setAccessible(true);
            check(noted.get(registrationOnly) == null, "custom-only close releases registration reference");
            callbacks[0] = callbacks[1] = 0;
            HudCapture outer = capture(callbacks);
            HudCapture.noteContext(context);
            var owned = HudCapture.routeContext(context, original);
            check(owned != original, "inside capture isolates native provider");
            for (int i = 0; i < 1000; i++)
                check(HudCapture.routeContext(sameProvider, original) == owned, "warm route uses provider identity");
            var ownLayers = layers(owned);
            check(new ArrayList<>(ownLayers.keySet()).equals(new ArrayList<>(fixed.keySet())), "fixed layer order matches native");
            check(ownLayers.values().stream().allMatch(value -> value == null), "untouched fixed layers allocate no storage");
            owned.getBuffer(RenderLayer.getGui());
            BufferAllocator ownGui = ownLayers.get(RenderLayer.getGui());
            check(ownGui != null && ownGui != fixed.get(RenderLayer.getGui()), "touched fixed allocator is independent");
            check(ownLayers.get(RenderLayer.getGuiOverlay()) == null, "other fixed layer remains lazy");
            check(HudCapture.routeContext(otherContext, unrelated) != owned, "different original gets separate queue");
            check(original.phaze$getPendingLayers().get(RenderLayer.getGui()) == foreign, "registration never consumes foreign vertices");

            HudBuffer.activeCaptureTarget = 41;
            var child = capture(callbacks); // Empty own builder is drained without submitting to GL.
            check(pending(owned).isEmpty(), "parent own queue drains before child target switch");
            HudBuffer.activeCaptureTarget = 42;
            var childOwned = HudCapture.routeContext(context, original);
            check(childOwned != owned, "child gets independent provider");
            childOwned.getBuffer(RenderLayer.getGui()).vertex(3, 4, 0); // Abort must not end incomplete builder.
            BufferAllocator childBuffer = layers(childOwned).get(RenderLayer.getGui());
            try { outer.close(); throw new AssertionError("non-LIFO close accepted"); }
            catch (IllegalStateException expected) { check(!outer.isClosed(), "non-LIFO rejection leaves parent open"); }
            child.close();
            check(HudBuffer.activeCaptureTarget == 41 && HudCapture.isActive(), "child abort restores parent target/scope");
            check(!child.wasSuccessful() && callbacks[1] == 1, "child abort publishes no content");
            check(pending(childOwned).isEmpty(), "abort discards incomplete owned builder");
            expectClosed(childBuffer);
            check(HudCapture.routeContext(context, original) == owned, "parent routing resumes after abort");
            outer.close(true);
            check(outer.wasSuccessful() && !HudCapture.isActive(), "empty commit succeeds and closes scope");
            check(callbacks[0] == 1 && callbacks[1] == 1, "each scope invokes one lifecycle callback");
            expectClosed(ownGui);
            check(original.phaze$getPendingLayers().get(RenderLayer.getGui()) == foreign, "commit and abort retain foreign pending builder");
            foreign.color(0xFF123456); // Still backed by live original storage.
            outer.close(); child.close();
            check(callbacks[0] == 1 && callbacks[1] == 1, "close is idempotent");

            var failingParent = capture(callbacks);
            var failingOwned = HudCapture.routeContext(context, original);
            failingOwned.getBuffer(RenderLayer.getGui()).vertex(0, 0, 0);
            try { new HudCapture(null, () -> {}, () -> {}); throw new AssertionError("parent draw failure swallowed"); }
            catch (IllegalStateException expected) {
                check(expected.getSuppressed().length == 1 && expected.getSuppressed()[0] instanceof NullPointerException,
                        "failed parent drain attempts snapshot cleanup and retains primary failure");
            }
            check(!failingParent.isClosed() && HudCapture.isActive(), "failed child construction leaves parent active");
            failingParent.close();

            var first = capture(callbacks);
            var second = capture(callbacks);
            HudCapture.routeContext(context, original).getBuffer(RenderLayer.getGui()).vertex(0, 0, 0);
            HudCapture.abortThrough(first);
            check(first.isClosed() && second.isClosed() && !HudCapture.isActive(), "abortThrough unwinds nested incomplete queues");
            check(original.phaze$getPendingLayers().get(RenderLayer.getGui()) == foreign, "nested failure cleanup preserves foreign queue");

            var failedCommit = capture(callbacks);
            var failedQueue = HudCapture.routeContext(context, original);
            failedQueue.getBuffer(RenderLayer.getGui()).vertex(0, 0, 0);
            BufferAllocator failedBuffer = layers(failedQueue).get(RenderLayer.getGui());
            try { failedCommit.close(true); throw new AssertionError("incomplete commit accepted"); }
            catch (IllegalStateException expected) { check(failedCommit.isClosed() && !failedCommit.wasSuccessful(), "failed commit aborts publication"); }
            expectClosed(failedBuffer);
            check(!HudCapture.isActive(), "failed commit restores scope");
        } finally {
            HudCapture.abortThrough(null);
            HudBuffer.activeCaptureTarget = -1;
        }
        System.out.println("HudCaptureQueueChecks PASS " + checks + " checks (native CPU, no GL)");
    }

    private static HudCapture capture(int[] callbacks) throws Exception {
        var constructor = Render2DState.class.getDeclaredConstructor(boolean.class);
        constructor.setAccessible(true);
        return new HudCapture(constructor.newInstance(false), () -> callbacks[0]++, () -> callbacks[1]++);
    }

    private static DrawContext context(Original provider) throws Exception {
        Field singleton = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        singleton.setAccessible(true);
        DrawContext context = (DrawContext) ((sun.misc.Unsafe) singleton.get(null)).allocateInstance(DrawContext.class);
        Field field = DrawContext.class.getDeclaredField("vertexConsumers");
        field.setAccessible(true);
        field.set(context, provider);
        return context;
    }

    @SuppressWarnings("unchecked")
    private static SequencedMap<RenderLayer, BufferAllocator> layers(VertexConsumerProvider.Immediate provider) throws Exception {
        Field field = VertexConsumerProvider.Immediate.class.getDeclaredField("layerBuffers");
        field.setAccessible(true);
        return (SequencedMap<RenderLayer, BufferAllocator>) field.get(provider);
    }

    @SuppressWarnings("unchecked")
    private static Map<RenderLayer, BufferBuilder> pending(VertexConsumerProvider.Immediate provider) throws Exception {
        Field field = VertexConsumerProvider.Immediate.class.getDeclaredField("pending");
        field.setAccessible(true);
        return (Map<RenderLayer, BufferBuilder>) field.get(provider);
    }

    private static void expectClosed(BufferAllocator allocator) {
        try { allocator.getAllocated(); throw new AssertionError("owned allocator leaked"); }
        catch (IllegalStateException expected) { checks++; }
    }

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }
}
