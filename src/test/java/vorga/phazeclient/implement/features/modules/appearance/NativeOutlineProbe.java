package vorga.phazeclient.implement.features.modules.appearance;

import net.minecraft.client.render.*;
import net.minecraft.client.util.BufferAllocator;
import java.util.LinkedHashMap;

/** Exercises vanilla's immediate outline fan-out and fixed team tint against recording sinks. */
final class NativeOutlineProbe implements VertexConsumerProvider,AutoCloseable {
    private final BufferAllocator allocator=new BufferAllocator(1);
    private final OutlineVertexConsumerProvider provider;
    NativeOutlineProbe(VertexConsumerProvider destination,int color){
        var sink=new VertexConsumerProvider.Immediate(allocator,new LinkedHashMap<>()){
            @Override public VertexConsumer getBuffer(RenderLayer layer){return destination.getBuffer(layer);}
        };
        provider=new OutlineVertexConsumerProvider(sink);
        try{
            var field=OutlineVertexConsumerProvider.class.getDeclaredField("plainDrawer");field.setAccessible(true);
            var previous=field.get(provider);
            var allocation=VertexConsumerProvider.Immediate.class.getDeclaredField("allocator");allocation.setAccessible(true);
            ((BufferAllocator)allocation.get(previous)).close();field.set(provider,sink);
        }catch(ReflectiveOperationException failure){allocator.close();throw new AssertionError(failure);}
        provider.setColor(color>>>16&255,color>>>8&255,color&255,color>>>24);
    }
    public VertexConsumer getBuffer(RenderLayer layer){return provider.getBuffer(layer);}
    public void close(){allocator.close();}
}
