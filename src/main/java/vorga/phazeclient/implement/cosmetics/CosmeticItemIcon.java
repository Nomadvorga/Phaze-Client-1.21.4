package vorga.phazeclient.implement.cosmetics;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;

/** Renders the complete native item (including animated/glint layers) before menu color grading. */
public final class CosmeticItemIcon {
    private static CosmeticRenderTarget target;
    private CosmeticItemIcon(){}
    public static void draw(DrawContext context,ItemStack stack,int x,int y,float saturation,float alpha){
        if(stack.isEmpty()||alpha<=0)return;
        vorga.phazeclient.api.system.shape.batched.BatchedRectangle.flushIfBatching();
        context.draw();
        if(target==null)target=new CosmeticRenderTarget(64,64,org.lwjgl.opengl.GL11C.GL_NEAREST);
        var matrix=context.getMatrices();matrix.push();
        try{
            matrix.loadIdentity();
            target.raster(0,0,16,16,()->{context.drawItem(stack,0,0);context.draw();});
        }finally{matrix.pop();}
        target.draw(context,x,y,16,16,alpha,saturation);
    }
    public static void release(){if(target!=null)target.close();target=null;}
}
