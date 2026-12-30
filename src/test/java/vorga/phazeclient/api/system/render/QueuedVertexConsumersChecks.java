package vorga.phazeclient.api.system.render;

import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

public final class QueuedVertexConsumersChecks {
    private static int checks;

    public static void main(String[] args) {
        List<RenderLayer> layers = List.of(RenderLayer.getTextBackgroundSeeThrough(),
                RenderLayer.getTextSeeThrough(Identifier.of("phaze", "tests/countdown")));
        for (int vertexCount : new int[]{4, 260}) {
            QueuedVertexConsumers staging = QueuedVertexConsumers.borrow();
            MatrixStack matrices = new MatrixStack();
            matrices.translate(1.25, -2.5, 3.75);
            matrices.scale(0.025F, -0.025F, 0.025F);
            for (RenderLayer layer : layers) emit(staging.getBuffer(layer), matrices, vertexCount);

            Map<RenderLayer, BufferAllocator> allocators = new LinkedHashMap<>();
            try (BufferAllocator a = new BufferAllocator(131072)) {
                List<RenderLayer> order = new ArrayList<>();
                Map<RenderLayer, BufferBuilder> replayed = new LinkedHashMap<>();
                staging.flush(layer -> {
                    order.add(layer);
                    BufferAllocator output = new BufferAllocator(131072);
                    allocators.put(layer, output);
                    BufferBuilder writer = new BufferBuilder(output, VertexFormat.DrawMode.QUADS, layer.getVertexFormat());
                    replayed.put(layer, writer);
                    return writer;
                });
                check(order.equals(layers), "background remains before glyphs in native provider submission order");
                for (RenderLayer layer : layers) {
                    BufferBuilder expected = new BufferBuilder(a, VertexFormat.DrawMode.QUADS, layer.getVertexFormat());
                    emit(expected, matrices, vertexCount);
                    try (BuiltBuffer direct = expected.end(); BuiltBuffer queued = replayed.get(layer).end()) {
                        check(queued.getDrawParameters().vertexCount() == vertexCount,
                                "queued text retains its final vertex without a normal attribute");
                        check(direct.getBuffer().equals(queued.getBuffer()),
                                "queued native positions, UVs, colors and light match the direct stream: " + layer + " first mismatch=" + direct.getBuffer().mismatch(queued.getBuffer()));
                    }
                }
            } finally {
                allocators.values().forEach(BufferAllocator::close);
            }
        }
        System.out.println("Queued vertex consumer checks passed: " + checks);
    }

    private static void emit(VertexConsumer consumer, MatrixStack matrices, int count) {
        for (int index = 0; index < count; index++) {
            consumer.vertex(matrices.peek().getPositionMatrix(), index * 0.5F, index % 4, -0.01F)
                    .color(0x9012AB34).texture(index % 2, (index >> 1) % 2).light(0x00F000F0);
        }
    }

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

}
