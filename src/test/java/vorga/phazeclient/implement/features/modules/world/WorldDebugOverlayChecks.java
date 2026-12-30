package vorga.phazeclient.implement.features.modules.world;
import net.minecraft.client.render.*;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.math.*;
import net.minecraft.util.shape.VoxelShapes;
import org.joml.Matrix4f;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import vorga.phazeclient.api.system.render.WorldOverlayRenderer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;

/** Native-buffer regression checks; coordinates are reduced before conversion to float. */
public final class WorldDebugOverlayChecks {
    private static int checks;
    private static final VertexFormat LINES = VertexFormats.LINES;
    public static void main(String[] args) throws Exception {
        net.minecraft.SharedConstants.createGameVersion();
        net.minecraft.Bootstrap.initialize();
        chunkLines(); blockFill(); chunkLayer();
        System.out.println("World overlay native geometry assertions completed: " + checks);
        vanillaFallback();
        System.out.println("WorldDebugOverlayChecks: " + checks + " checks passed");
    }
    private static void chunkLines() {
        ChunkBorders module = ChunkBorders.getInstance();
        ChunkPos chunk = new ChunkPos(1_250_000, -1_250_000);
        module.gridColor.setColor(0x00FFFFFF); module.outerColor.setColor(0x00FFFFFF); module.innerColor.setColor(0x00FFFFFF);
        module.writeChunkBorders(width -> { throw new AssertionError("invisible group requested a buffer"); }, chunk,-16,0,0,0,0);
        module.gridColor.setColor(0x01FFFFFF); module.outerColor.setColor(0x80FF0000); module.innerColor.setColor(0x020000FF);
        module.gridSize.setValue(4); module.gridThickness.setValue(3);
        List<Float> widths = new ArrayList<>();
        try (BufferAllocator allocator = new BufferAllocator(8192)) {
            BufferBuilder lines = new BufferBuilder(allocator, VertexFormat.DrawMode.LINES, LINES);
            module.writeChunkBorders(width -> { widths.add(width); return lines; }, chunk,-16,0,20_000_000.25,-7.5,-19_999_999.5);
            check(widths.equals(List.of(5f,3f,1f)), "group line widths survive native batching");
            try (BuiltBuffer built = lines.end()) {
                int count = built.getDrawParameters().vertexCount();
                check(count == 4*(12+32+12), "no strip connectors or duplicate corner columns");
                ByteBuffer data = built.getBuffer().order(ByteOrder.nativeOrder());
                int stride = LINES.getVertexSizeByte();
                check(data.getFloat(0)==-16.25f && data.getFloat(4)==-8.5f && data.getFloat(8)==-16.5f, "large coordinates reduced before float conversion");
                int normal = LINES.getOffset(VertexFormatElement.NORMAL), alpha = LINES.getOffset(VertexFormatElement.COLOR)+3;
                for (int i=0;i<count;i++) {
                    int base=i*stride, segment=i/4;
                    check((data.get(base+alpha)&255)==(segment<12?64:segment<44?1:2), "line opacity preserved");
                    // 1.21.4 line width is a batch property, checked by the callback above.
                    int first=segment*4*stride;
                    for(int axis=0;axis<3;axis++) {
                        float delta=data.getFloat(first+2*stride+4*axis)-data.getFloat(first+4*axis);
                        check(data.get(base+normal+axis)==Math.signum(delta)*127, "signed line tangent");
                    }
                }
            }
        }
    }
    private static void blockFill() {
        BlockOverlay module=BlockOverlay.getInstance(); module.setStateSilent(true); module.style.setSelected("Filled");
        var position=new BlockPos(20_000_000,64,-20_000_000);
        var camera=new Vec3d(20_000_000.5,64.25,-19_999_999.25);
        var shape=VoxelShapes.cuboid(0,0,0,.5,1,1);
        for(boolean translucent:new boolean[]{false,true}) for(int alpha:new int[]{0,2,255}) {
            module.fillColor.setColor((alpha<<24)|0x123456);
            try(BufferAllocator allocator=new BufferAllocator(8192)) {
                BufferBuilder faces=new BufferBuilder(allocator,VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_COLOR);
                check(!module.writeFill(faces,null,position,camera,translucent,translucent), "missing extracted outline emits nothing");
                check(!module.writeFill(faces,shape,position,camera,translucent,!translucent), "wrong translucent pass emits nothing");
                check(module.writeFill(faces,shape,position,camera,translucent,translucent)==(alpha!=0), "only visible matching pass emits fill");
                try(BuiltBuffer built=faces.endNullable()) {
                    if(alpha==0){check(built==null,"transparent fill emits no faces");continue;}
                    check(built!=null && built.getDrawParameters().vertexCount()==24,"partial block emits exactly six faces");
                    ByteBuffer data=built.getBuffer().order(ByteOrder.nativeOrder()); int stride=VertexFormats.POSITION_COLOR.getVertexSizeByte();
                    for(int i=0;i<24;i++) {
                        int base=i*stride; float x=data.getFloat(base),y=data.getFloat(base+4),z=data.getFloat(base+8);
                        check((x==-.5f||x==0)&&(y==-.25f||y==.75f)&&(z==-.75f||z==.25f),"fill uses extracted partial block and camera snapshot");
                        check((data.get(base+VertexFormats.POSITION_COLOR.getOffset(VertexFormatElement.COLOR)+3)&255)==alpha,"block fill alpha preserved");
                    }
                }
            }
        }
    }
    private static void chunkLayer() {
        try {
            WorldOverlayRenderer.beginFrame(new Matrix4f(),new Matrix4f(),new Camera(),RenderTickCounter.ONE);
            check(WorldOverlayRenderer.CONSUMERS.getBuffer(RenderLayer.getLines()) == WorldOverlayRenderer.buffer(VertexFormat.DrawMode.LINES,LINES,1,true), "chunk borders join depth tested line stream before label backdrops");
        } finally { WorldOverlayRenderer.clear(); }
    }
    private static void vanillaFallback() throws Exception {
        // Inspect actual hooks, rather than the removed 1.21.11 outline-state hook.
        ClassNode chunks=read("vorga/phazeclient/mixins/ChunkBorderDebugRendererMixin");
        MethodNode chunk=chunks.methods.stream().filter(m->m.name.equals("phaze$overrideChunkBorderRenderer")).findFirst().orElseThrow();
        check(calls(chunk,"isRecording"),"vanilla chunk borders survive outside an overlay frame");
        check(calls(chunk,"tryRenderChunkBorders"),"vanilla chunk borders survive unavailable custom geometry");
        ClassNode world=read("vorga/phazeclient/mixins/WorldRendererMixin");
        MethodNode outline=world.methods.stream().filter(m->m.name.equals("phaze$bufferBlockOutline")).findFirst().orElseThrow();
        check(calls(outline,"isRecording"),"vanilla block edges survive outside an overlay frame");
        check(calls(outline,"call"),"native original outline remains the fallback");
        // Native1.21.4 selects fill and edges in the same vanilla outline invocation.
        check(calls(outline,"writeFill"),"native outline hook uses tested snapshot/alpha/pass geometry");
    }
    private static ClassNode read(String name) throws Exception {
        try(var stream=WorldDebugOverlayChecks.class.getClassLoader().getResourceAsStream(name+".class")) {
            if(stream==null)throw new AssertionError(name);ClassNode result=new ClassNode();new ClassReader(stream).accept(result,0);return result;
        }
    }
    private static boolean calls(MethodNode method,String name){for(var node:method.instructions)if(node instanceof MethodInsnNode call&&call.name.equals(name))return true;return false;}
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);checks++;}
}
