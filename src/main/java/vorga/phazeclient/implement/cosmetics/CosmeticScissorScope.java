package vorga.phazeclient.implement.cosmetics;

import com.mojang.blaze3d.systems.RenderSystem;
import org.lwjgl.opengl.GL11C;

/** Exception-safe native clip isolation; the state protocol can also be exercised without a GL context. */
final class CosmeticScissorScope {
    interface Clip {
        Object capture();
        void disable();
        void restore(Object snapshot);
    }
    private record Snapshot(boolean enabled,int x,int y,int width,int height) {}
    private static final Clip NATIVE = new Clip() {
        public Object capture() {
            int[] box=new int[4];GL11C.glGetIntegerv(GL11C.GL_SCISSOR_BOX,box);
            return new Snapshot(GL11C.glIsEnabled(GL11C.GL_SCISSOR_TEST),box[0],box[1],box[2],box[3]);
        }
        public void disable(){RenderSystem.disableScissor();}
        public void restore(Object value){var s=(Snapshot)value;if(s.enabled)RenderSystem.enableScissor(s.x,s.y,s.width,s.height);else RenderSystem.disableScissor();}
    };
    static void run(Runnable draw){run(NATIVE,draw);}
    static void run(Clip clip,Runnable draw){Object saved=clip.capture();clip.disable();try{draw.run();}finally{clip.restore(saved);}}
    private CosmeticScissorScope(){}
}
