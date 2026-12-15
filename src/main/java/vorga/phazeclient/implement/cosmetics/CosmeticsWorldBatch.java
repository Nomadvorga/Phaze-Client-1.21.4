package vorga.phazeclient.implement.cosmetics;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.BufferAllocator;
import vorga.phazeclient.api.system.render.IrisCompat;

import java.util.LinkedHashMap;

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
        if (consumers == trailSource && consumers != null) {
            if (layer != trailLayer) {
                trailOutput = consumers.getBuffer(layer);
                trailLayer = layer;
            }
            return trailOutput;
        }
        if (source == null || consumers != source || CosmeticsRenderer.isRenderingPreview()) return consumers.getBuffer(layer);
        if (translucent) {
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
