package vorga.phazeclient.implement.features.modules.appearance;

import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Vector3f;

import java.util.List;
import java.util.ArrayList;
import java.lang.reflect.Proxy;

final class ThreeDSkinsReference {
    private ThreeDSkinsReference() {}

    static void render(List<ThreeDSkinsVoxelizer.VoxelQuad> quads, MatrixStack.Entry entry,
                       VertexConsumer consumer, int light, int overlay, int color) {
        int index = 0;
        for (ThreeDSkinsVoxelizer.VoxelQuad quad : quads) {
            Vector3f normal = quad.normal();
            boolean raw = quads instanceof ThreeDSkinsMesh mesh && mesh.rawNormal(index++);
            for (ThreeDSkinsVoxelizer.VoxelVertex v : quad.vertices()) {
                consumer.vertex(entry.getPositionMatrix(), v.x(), v.y(), v.z())
                        .color(color)
                        .texture(v.u(), v.v())
                        .overlay(overlay)
                        .light(light);
                if (raw) {
                    Vector3f transformed = entry.getNormalMatrix().transform(normal, new Vector3f());
                    consumer.normal(transformed.x, transformed.y, transformed.z);
                } else consumer.normal(entry, normal.x(), normal.y(), normal.z());
            }
        }
    }

    interface Custom { void render(MatrixStack.Entry entry,VertexConsumer consumer); }
    static final class Queue {
        private final List<Command> commands=new ArrayList<>();
        private vorga.phazeclient.api.system.render.QueuedVertexConsumers staging=vorga.phazeclient.api.system.render.QueuedVertexConsumers.borrow();
        private final java.util.Set<RenderLayer> layers=new java.util.HashSet<>();
        final Api api=new Api();
        final class Api implements VertexConsumerProvider {
            public VertexConsumer getBuffer(RenderLayer layer){layers.add(layer);return staging.getBuffer(layer);}
            void submitCustom(MatrixStack matrices,RenderLayer layer,Custom draw){commands.add(new Command(matrices.peek().copy(),layer,draw));}
        }
        void replay(VertexConsumerProvider consumers){
            staging.flush(consumers);staging=vorga.phazeclient.api.system.render.QueuedVertexConsumers.borrow();layers.clear();
            for(Command command:commands)command.draw.render(command.entry,consumers.getBuffer(command.layer));commands.clear();
        }
        int size(){return commands.size()+layers.size();}
        private record Command(MatrixStack.Entry entry,RenderLayer layer,Custom draw){}
    }
}
