package vorga.phazeclient.implement.features.modules.appearance;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;

import java.io.InputStream;

public final class ModuleRenderParityChecks {
    private static final String ROOT = "vorga/phazeclient/implement/features/modules/";
    private static int checks;

    public static void main(String[] args) throws Exception {
        ClassNode preview=read("inventory/ShulkerPreview");
        check(preview.fields.stream().anyMatch(f->f.name.equals("CACHED_MODEL_SLOTS")&&f.desc.equals("[I")),"equal stack slots share native model indexes");
        check(preview.fields.stream().noneMatch(f->f.desc.contains("ItemRenderState")),"mutable native item models never persist between preview submissions");
        MethodNode resolver=method(preview,"resolveItemModels");
        check(calls(resolver,"net/minecraft/client/item/ItemModelManager","update")==1,"one native model resolution in distinct-stack loop");
        check(calls(resolver,"net/minecraft/client/render/item/ItemRenderState","<init>")==1,"every distinct stack receives a fresh native model");
        MethodNode render=preview.methods.stream().filter(m->m.name.equals("renderPreview")&&m.desc.contains("Lnet/minecraft/item/ItemStack;")).findFirst().orElseThrow();
        check(calls(render,ROOT+"inventory/ShulkerPreview","resolveItemModels")==1,"every invocation resolves live models outside tick cache");
        check(calls(render,ROOT+"inventory/ShulkerPreview","drawIsolatedItem")==1,"every occupied slot follows native isolated draw inside slot loop");
        check(calls(render,"net/minecraft/client/gui/DrawContext","drawItem")==0,"equal slots do not resolve models a second time through DrawContext");
        check(calls(render,"net/minecraft/client/gui/DrawContext","drawStackOverlay")==1,"every stack retains its native count/durability overlay");
        MethodNode draw=method(preview,"drawIsolatedItem");
        check(calls(draw,ROOT+"inventory/ShulkerPreview","resetItemRenderState")>=1,"native model drawing isolates GL item state");
        ClassNode skins=read("appearance/ThreeDSkinsHelper");
        MethodNode pre=method(skins,"preRender"),post=method(skins,"postRender");
        check(fieldReads(pre,"spectator")>=5,"spectators suppress each body voxel layer");
        check(fieldReads(pre,"hasOutline")>=1,"outlined invisible players pass eligibility gate");
        check(calls(post,"net/minecraft/client/render/RenderLayer","getEntityTranslucent")==1,"ordinary skins preserve partial-alpha native blending");
        check(calls(post,"net/minecraft/client/render/RenderLayer","getItemEntityTranslucentCull")==1,"visible invisible players preserve native ghost layer");
        check(calls(post,"net/minecraft/client/render/RenderLayer","getOutline")==1&&calls(post,"net/minecraft/client/render/RenderLayer","getAffectedOutline")==0,"native provider handles affected outlines without duplicate geometry");
        check(fieldReads(post,"hasOutline")>=1,"invisible outlined geometry is submitted to the native outline layer");
        ClassNode mixin=readResource("vorga/phazeclient/mixins/LivingEntityRendererMixin");
        check(mixin.methods.stream().anyMatch(m->calls(m,ROOT+"appearance/ThreeDSkinsHelper","postRender")==1),"live native entity mixin emits 3D skins at the render tail");
        check(skins.methods.stream().allMatch(m->calls(m,"vorga/phazeclient/api/system/render/QueuedVertexConsumers","borrow")==0),"native immediate 3D skins avoid staged per-player vertex copies");
        System.out.println("Module render parity contract checks passed: " + checks);
    }

    private static int fieldReads(MethodNode method, String name) {
        int count = 0;
        for (AbstractInsnNode instruction : method.instructions)
            if (instruction instanceof FieldInsnNode field && field.name.equals(name)) count++;
        return count;
    }

    private static int calls(MethodNode method, String owner, String name) {
        int count = 0;
        for (AbstractInsnNode instruction : method.instructions)
            if (instruction instanceof MethodInsnNode call && call.owner.equals(owner) && call.name.equals(name)) count++;
        return count;
    }

    private static MethodNode method(ClassNode node, String name) {
        return node.methods.stream().filter(value -> value.name.equals(name)).findFirst().orElseThrow();
    }

    private static ClassNode read(String name) throws Exception {
        return readResource(ROOT + name);
    }

    private static ClassNode readResource(String name) throws Exception {
        try (InputStream input = ModuleRenderParityChecks.class.getClassLoader().getResourceAsStream(name + ".class")) {
            if (input == null) throw new AssertionError("Missing " + name);
            ClassNode node = new ClassNode();
            new ClassReader(input).accept(node, 0);
            return node;
        }
    }

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }
}
