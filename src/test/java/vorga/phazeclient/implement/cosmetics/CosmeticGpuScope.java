package vorga.phazeclient.implement.cosmetics;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gl.Framebuffer;
import org.lwjgl.opengl.GL11C;

/** Native test capture keeps the caller's FBO, matrices, write masks and clip intact. */
public final class CosmeticGpuScope implements AutoCloseable {
    private final CosmeticRenderTarget.State state=new CosmeticRenderTarget.State();
    private final boolean clipped=GL11C.glIsEnabled(GL11C.GL_SCISSOR_TEST);
    private final int[] box=new int[4];
    private CosmeticGpuScope(Framebuffer target){GL11C.glGetIntegerv(GL11C.GL_SCISSOR_BOX,box);if(target!=null)target.beginWrite(true);}
    public static CosmeticGpuScope capture(){return new CosmeticGpuScope(null);}
    public static CosmeticGpuScope begin(Framebuffer target){return new CosmeticGpuScope(target);}
    public void close(){try{state.close();}finally{if(clipped)RenderSystem.enableScissor(box[0],box[1],box[2],box[3]);else RenderSystem.disableScissor();}}
}
