package vorga.phazeclient.implement.cosmetics;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.BufferAllocator;
import vorga.phazeclient.api.system.render.IrisCompat;

import java.util.LinkedHashMap;

/** Draw glass and light effects after opaque cosmetics have populated the depth buffer. */
final class CosmeticsWorldBatch {
    private static final LinkedHashMap<RenderLayer, BufferAllocator> LAYERS = new LinkedHashMap<>();
    private static final LinkedHashMap<RenderLayer, BufferAllocator> TRANSLUCENT = new LinkedHashMap<>();
    private static BufferAllocator fallbackAllocator;
    private static VertexConsumerProvider.Immediate batch;
    private static VertexConsumerProvider.Immediate glass;
    private static VertexConsumerProvider.Immediate source;
    private static boolean hasGlass;
    private static final java.util.IdentityHashMap<RenderLayer, VertexConsumer> activeGlass = new java.util.IdentityHashMap<>();
    private static VertexConsumerProvider trailSource;
    private static RenderLayer trailLayer;
    private static VertexConsumer trailOutput;

    static void beginTrails(VertexConsumerProvider consumers) {
        trailSource = consumers;
    }

    static void endTrails() {
        trailSource = null;
        trailLayer = null;
        trailOutput = null;
    }

    private CosmeticsWorldBatch() { }

    static void begin(VertexConsumerProvider.Immediate consumers) {
        if (!IrisCompat.isShaderPackInUse() && (consumers.getClass() == VertexConsumerProvider.Immediate.class
                || IrisCompat.isUnshadedEntityConsumer(consumers))) {
            source = consumers;
            CosmeticsGpuRenderer.begin();
        }
    }

    static VertexConsumer buffer(VertexConsumerProvider consumers, RenderLayer layer, boolean translucent) {
        // Immediate flushes the previous fallback layer on a switch. Only reuse consecutive runs.
        if (consumers == trailSource && consumers != null) {
            if (layer != trailLayer) {
                trailOutput = consumers.getBuffer(layer);
                trailLayer = layer;
            }
            return trailOutput;
        }
        if (source == null || consumers != source || CosmeticsRenderer.isRenderingPreview()) return consumers.getBuffer(layer);
        if (translucent) {
            // Iris also batches skins when its shader pack is disabled. Its wrapper
            // cannot be flushed here, so keep translucent layers in the same queue.
            if (source.getClass() != VertexConsumerProvider.Immediate.class) return consumers.getBuffer(layer);
            hasGlass = true;
            if (glass == null) {
                if (fallbackAllocator == null) fallbackAllocator = new BufferAllocator(256);
                glass = VertexConsumerProvider.immediate(TRANSLUCENT, fallbackAllocator);
            }
            VertexConsumer output = activeGlass.get(layer);
            if (output == null) {
                TRANSLUCENT.computeIfAbsent(layer, ignored -> new BufferAllocator(4096));
                output = glass.getBuffer(layer);
                activeGlass.put(layer, output);
            }
            return output;
        }
        VertexConsumer gpu = CosmeticsGpuRenderer.consumer(layer);
        if (gpu != null) return gpu;
        if (batch == null) {
            if (fallbackAllocator == null) fallbackAllocator = new BufferAllocator(256);
            batch = VertexConsumerProvider.immediate(LAYERS, fallbackAllocator);
        }
        LAYERS.computeIfAbsent(layer, ignored -> new BufferAllocator(4096));
        return batch.getBuffer(layer);
    }

    static void end() {
        try {
            if (source != null && batch != null) batch.draw();
            if (source != null) CosmeticsGpuRenderer.draw();
            if (source != null && hasGlass) {
                // The last player's skin may still be queued in vanilla's shared buffer.
                // Blend glass against its color and depth before it can occlude the skin.
                source.drawCurrentLayer();
                glass.draw();
            }
        } finally {
            activeGlass.clear();
            hasGlass = false;
            source = null;
        }
    }

    static void clear() {
        endTrails();
        activeGlass.clear();
        hasGlass = false;
        source = null;
        batch = null;
        glass = null;
        if (fallbackAllocator != null) fallbackAllocator.close();
        fallbackAllocator = null;
        for (BufferAllocator allocator : LAYERS.values()) allocator.close();
        LAYERS.clear();
        for (BufferAllocator allocator : TRANSLUCENT.values()) allocator.close();
        TRANSLUCENT.clear();
        CosmeticsGpuRenderer.clear();
    }
}
