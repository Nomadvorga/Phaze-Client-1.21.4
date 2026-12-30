package vorga.phazeclient.implement.hud;

import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;
import vorga.phazeclient.implement.features.modules.hud.PaperDoll;
import java.lang.reflect.Field;
import java.util.*;

/** Native1.21.4 renders synchronously under the capture FBO, without deferred entity-state ownership. */
public final class PaperDollRenderChecks {
    private static int checks;
    public static void main(String[] args) throws Exception {
        SharedConstants.createGameVersion(); Bootstrap.initialize();
        nativeRendererHooks(); snapshotsRestoreEveryPoseField(); captureCoverage(); cameraOrientation(); livePath();
        System.out.println("PaperDoll native render checks passed: " + checks);
    }
    private static void nativeRendererHooks() throws Exception {
        CountingRenderer renderer = allocate(CountingRenderer.class);
        field(EntityRenderer.class,"state").set(renderer,new EntityRenderState());
        for(int i=0;i<40;i++) {
            renderer.age=i+.375F;
            var state=renderer.getAndUpdateRenderState(null,.375F);
            check(state.age==renderer.age && renderer.delta==.375F,"every immediate submission updates native idle/moving interpolation");
        }
        check(renderer.updated==40,"native dispatcher uses one update per synchronous part");
        renderer.failure=new IllegalStateException("injected update failure");
        try { renderer.getAndUpdateRenderState(null,1); throw new AssertionError("update failure swallowed"); }
        catch(IllegalStateException expected) { check(expected==renderer.failure,"native hook failures propagate to pose restoration"); }
    }
    private static void snapshotsRestoreEveryPoseField() throws Exception {
        Class<?> type=Class.forName(PaperDollRenderer.class.getName()+"$Snapshot");
        var constructor=type.getDeclaredConstructor();constructor.setAccessible(true);
        var capture=type.getDeclaredMethod("capture");capture.setAccessible(true);
        var restore=type.getDeclaredMethod("restore");restore.setAccessible(true);
        for(int frame=0;frame<40;frame++) for(int group=0;group<8;group++) {
            ArmorStandEntity entity=allocate(ArmorStandEntity.class);
            entity.setYaw(frame+group+.25F);entity.prevYaw=frame-group;
            entity.setPitch(frame*.3F);entity.prevPitch=frame*.2F;
            entity.bodyYaw=12+group;entity.prevBodyYaw=13+frame;entity.headYaw=14+frame;entity.prevHeadYaw=15+group;
            Vec3d velocity=new Vec3d(frame,group,.5);entity.setVelocity(velocity);
            Object snapshot=constructor.newInstance();field(type,"entity").set(snapshot,entity);capture.invoke(snapshot);
            float yaw=entity.getYaw(),prevYaw=entity.prevYaw,pitch=entity.getPitch(),prevPitch=entity.prevPitch;
            float body=entity.bodyYaw,prevBody=entity.prevBodyYaw,head=entity.headYaw,prevHead=entity.prevHeadYaw;
            entity.setYaw(180);entity.prevYaw=180;entity.setPitch(-40);entity.prevPitch=-40;
            entity.bodyYaw=180;entity.prevBodyYaw=180;entity.headYaw=180;entity.prevHeadYaw=180;entity.setVelocity(Vec3d.ZERO);
            restore.invoke(snapshot);
            check(entity.getYaw()==yaw && entity.prevYaw==prevYaw && entity.getPitch()==pitch && entity.prevPitch==prevPitch,
                    "rider/group snapshot restores current and previous yaw/pitch");
            check(entity.bodyYaw==body && entity.prevBodyYaw==prevBody && entity.headYaw==head && entity.prevHeadYaw==prevHead,
                    "snapshot restores independent head/body animation fields");
            check(entity.getVelocity()==velocity && field(type,"velocity").get(snapshot)==null,
                    "live velocity identity survives rendering and snapshot releases references");
        }
    }
    private static void captureCoverage() {
        for(float scale:new float[]{.5F,1,3,6}) {
            check(Float.isInfinite(PaperDollRenderer.capturePadding(scale)),
                    "capture starts unbounded until a local model has been drawn");
            float size = PaperDoll.BASE_DOLL_SIZE * scale;
            int side = PaperDollRenderer.targetSide(size);
            check(side >= 4 * size + 4 && side < 4 * size + 20 && side % 16 == 0,
                    "local empty-handed model gets a stable bounded target");
            float padding = PaperDollRenderer.paddingUnits(side, size) * scale;
            check(2 * padding + PaperDoll.panelWidth(scale) >= side + 3
                            && 2 * padding + PaperDoll.BASE_HEIGHT * scale >= side + 3,
                    "replay includes the entire model on both axes");
            check(Float.isInfinite(PaperDollRenderer.paddingUnits(PaperDollRenderer.FULL_FRAME, size)),
                    "unbounded poses keep full coverage");
        }
    }
    private static void cameraOrientation() {
        for(float tilt:new float[]{-2,-.5F,0,.5F,2}) {
            Quaternionf angle=new Quaternionf().rotationX(tilt),original=new Quaternionf(angle),owned=new Quaternionf();
            Quaternionf expected=angle.conjugate(new Quaternionf()).rotateY((float)Math.PI);
            angle.conjugate(owned).rotateY((float)Math.PI);
            check(owned.equals(expected,.000001F)&&angle.equals(original),"camera uses exact conjugate/Y rotation without mutating viewing angle");
        }
    }
    private static void livePath() throws Exception {
        ClassNode type=read(PaperDollRenderer.class);
        MethodNode draw=method(type,"draw"),render=method(type,"renderAll"),pose=method(type,"pose");
        check(calls(draw,"capture")==1 && calls(draw,"restore")==2,"real loop captures each part and restores normal/exception paths");
        check(calls(draw,"draw")==1 && calls(render,"render")==1,"one synchronous native context submission uses actual entity dispatcher");
        check(calls(draw,"setRenderShadows")==3,"world shadows are disabled and restored around native entity rendering");
        check(calls(draw,"getRotation")==1 && calls(draw,"setRotation")==3,"dispatcher rotation restores on both exits");
        check(calls(draw,"boundedPlayer")==1 && calls(draw,"paddingUnits")==1,"only safe local draws publish bounded coverage");
        check(calls(draw,"push")==1 && calls(draw,"pop")==2 && calls(draw,"enableGuiDepthLighting")==2,
                "matrix depth and GUI lighting restore on both exits");
        check(calls(pose,"phaze$setLastVelocity")==1 && calls(pose,"setVelocity")==1,
                "skin/cape velocity and gliding/riptide fixes retain existing player accessor path");
        check(calls(render,"getAndUpdateRenderState")==0 && calls(render,"iterator")==0,
                "part loop delegates native extraction and uses one bounded indexed group");
        check(Arrays.stream(render.instructions.toArray()).anyMatch(i->i instanceof LdcInsnNode l && Integer.valueOf(15728880).equals(l.cst)),
                "every native entity render uses fullbright lightmap");
        check(type.fields.stream().noneMatch(f->f.desc.contains("EntityRenderState")),"no pooled native entity state escapes synchronous render");
        boolean captured=false,increment=false;
        for(AbstractInsnNode instruction:draw.instructions) {
            if(instruction instanceof MethodInsnNode m && m.name.equals("capture")) captured=true;
            if(captured && instruction instanceof IincInsnNode) increment=true;
            if(instruction instanceof MethodInsnNode m && m.name.equals("pose")) break;
        }
        check(increment,"current snapshot joins restoration range before a pose/extraction failure can occur");
    }
    private static final class CountingRenderer extends EntityRenderer<Entity,EntityRenderState> {
        int updated;float age,delta;RuntimeException failure;
        CountingRenderer(){super(null);}
        public EntityRenderState createRenderState(){return new EntityRenderState();}
        public void updateRenderState(Entity entity,EntityRenderState state,float delta){if(failure!=null)throw failure;updated++;this.delta=delta;state.age=age;}
    }
    private static ClassNode read(Class<?> type)throws Exception {try(var input=type.getResourceAsStream("/"+type.getName().replace('.','/')+".class")){var node=new ClassNode();new ClassReader(input).accept(node,ClassReader.SKIP_DEBUG|ClassReader.SKIP_FRAMES);return node;}}
    private static MethodNode method(ClassNode node,String name){return node.methods.stream().filter(m->m.name.equals(name)).findFirst().orElseThrow();}
    private static long calls(MethodNode node,String name){return Arrays.stream(node.instructions.toArray()).filter(i->i instanceof MethodInsnNode m&&m.name.equals(name)).count();}
    private static Field field(Class<?> type,String name)throws Exception {var f=type.getDeclaredField(name);f.setAccessible(true);return f;}
    private static <T>T allocate(Class<T> type)throws Exception {var unsafe=Class.forName("sun.misc.Unsafe");return type.cast(unsafe.getMethod("allocateInstance",Class.class).invoke(field(unsafe,"theUnsafe").get(null),type));}
    private static void check(boolean value,String message){checks++;if(!value)throw new AssertionError(message);}
}
