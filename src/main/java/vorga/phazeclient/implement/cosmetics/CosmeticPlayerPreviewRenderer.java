package vorga.phazeclient.implement.cosmetics;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;

/** The 1.21.4 immediate GUI path uses the same session/revision cache as the newer retained GUI. */
public final class CosmeticPlayerPreviewRenderer implements AutoCloseable {
    private static final CosmeticPlayerPreviewRenderer ACTIVE=new CosmeticPlayerPreviewRenderer();
    private final CosmeticPreviewCache<Object,CosmeticRenderTarget> cache=new CosmeticPreviewCache<>();
    private long resources=Long.MIN_VALUE;
    private static final ThreadLocal<EntitySubmission> ENTITY_SUBMISSION = new ThreadLocal<>();

    public interface DispatcherState {
        boolean phaze$previewRenderShadows();
    }

    private record EntitySubmission(net.minecraft.entity.Entity entity,
            net.minecraft.client.render.entity.EntityRenderer<?, ?> renderer,
            net.minecraft.client.render.entity.state.EntityRenderState state) { }

    /** Native21 has only an entity-based dispatcher entry; retain its complete effect path. */
    public static void withEntityState(net.minecraft.entity.Entity entity,
            net.minecraft.client.render.entity.EntityRenderer<?, ?> renderer,
            net.minecraft.client.render.entity.state.EntityRenderState state, Runnable draw) {
        var previous = ENTITY_SUBMISSION.get();
        ENTITY_SUBMISSION.set(new EntitySubmission(entity, renderer, java.util.Objects.requireNonNull(state)));
        try { draw.run(); }
        finally {
            if (previous == null) ENTITY_SUBMISSION.remove();
            else ENTITY_SUBMISSION.set(previous);
        }
    }

    public static net.minecraft.client.render.entity.state.EntityRenderState retainedEntityState(
            net.minecraft.client.render.entity.EntityRenderer<?, ?> renderer, net.minecraft.entity.Entity entity) {
        var submission = ENTITY_SUBMISSION.get();
        return submission != null && submission.entity == entity && submission.renderer == renderer
                ? submission.state : null;
    }

    private record RasterKey(long revision,Object input){}
    public static void render(DrawContext context,CosmeticPreviewFrame frame,float alpha,
                              int x1,int y1,int x2,int y2,Object rasterKey,Runnable nativeDraw){
        if(frame==null||!frame.isOpen()||x2<=x1||y2<=y1||alpha<=0)return;
        var renderer=ACTIVE;long revision=CosmeticPreviewResources.revision();
        if(renderer.resources!=revision){renderer.close();renderer.resources=revision;}
        double scale=MinecraftClient.getInstance().getWindow().getScaleFactor();
        var area=new ScreenRect(x1,y1,x2-x1,y2-y1).transform(context.getMatrices().peek().getPositionMatrix());
        RasterSize size=RasterSize.of((int)Math.ceil(area.width()*scale),(int)Math.ceil(area.height()*scale));
        var target=renderer.cache.acquire(frame,size.width(),size.height(),CosmeticRenderTarget::new);
        var key=new RasterKey(frame.revision(),rasterKey);
        if(renderer.cache.needsRender(key)){
            context.draw();
            try{
                target.raster(area.getLeft(),area.getTop(),area.getRight(),area.getBottom(),nativeDraw);
                renderer.cache.rendered(key);frame.rasterised();
            }catch(RuntimeException|Error failure){renderer.close();throw failure;}
        }
        target.draw(context,x1,y1,x2-x1,y2-y1,alpha,1);frame.composited();
    }
    public static void release(CosmeticPreviewFrame frame){ACTIVE.cache.release(frame);}
    @Override public void close(){cache.close();}
    record RasterSize(int width,int height){
        static RasterSize of(int width,int height){float density=Math.min(1.5f,768f/Math.max(1,Math.max(width,height)));
            return new RasterSize(Math.max(1,Math.round(width*density)),Math.max(1,Math.round(height*density)));}
    }
}
