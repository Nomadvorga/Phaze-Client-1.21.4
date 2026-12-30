package vorga.phazeclient.test;

import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.*;

import java.util.List;

/** Reads optional bytecode without initializing Sodium Extra's bootstrap classes. */
final class SodiumExtraMetricChecks {
    @FunctionalInterface interface Lookup { ClassNode read(String name) throws Exception; }
    private static final String EXTRA = "me/flashyreese/mods/sodiumextra/";
    private static final String HUD = EXTRA + "client/gui/SodiumExtraHud";
    private static final String TICK = EXTRA + "client/ClientTickHandler";
    private static int checks;

    static void run(String root, Lookup lookup) throws Exception {
        checks = 0;
        ClassNode metrics = lookup.read(root + "sodiumextra/SodiumExtraFrameCounterMixin");
        ClassNode current = lookup.read(root + "sodiumextra/SodiumExtraHudMixin");
        require(metrics != null && current != null, "compiled metric mixins");
        for (ClassNode mixin : List.of(metrics, current)) {
            AnnotationNode target = annotation(mixin.invisibleAnnotations, "Lorg/spongepowered/asm/mixin/Mixin;");
            require(target != null && List.of(HUD.replace('/', '.')).equals(value(target, "targets")),
                    "all displayed metrics target the later HUD, never the bootstrap tick handler");
        }
        // The gate may inspect metadata/resources, but must never load optional target classes.
        for (String name : List.of(root + "PhazeMixinPlugin", root + "PhazeMixinPlugin$ExordiumLayout")) {
            ClassNode plugin = lookup.read(name);
            require(plugin != null, "compiled nonloading plugin");
            for (MethodNode method : plugin.methods) for (AbstractInsnNode insn : method.instructions) {
                if (insn instanceof MethodInsnNode call) {
                    require(!(call.owner.equals("java/lang/Class") && call.name.equals("forName"))
                                    && !call.name.equals("loadClass") && !call.owner.startsWith(EXTRA),
                            "plugin cannot initialize an optional target: " + call.owner + "." + call.name);
                } else if (insn instanceof TypeInsnNode type) {
                    require(!type.desc.startsWith(EXTRA), "no optional allocation/cast in gate");
                } else if (insn instanceof LdcInsnNode ldc && ldc.cst instanceof Type type) {
                    require(!type.getDescriptor().contains(EXTRA), "no optional class literal in gate");
                }
            }
        }
        String[] handlers = {"phaze$fakeHighestFps", "phaze$fakeAverageFps", "phaze$fakeLowestFps"};
        String[] getters = {"getHighestFps", "getAverageFps", "getLowestFps"};
        for (int i = 0; i < handlers.length; i++) {
            MethodNode method = method(metrics, handlers[i]);
            checkHook(method, "L" + TICK + ";" + getters[i] + "()I", true);
            property(method, metrics.name);
        }
        checkHook(method(current, "phaze$fakeCurrentFps"),
                "L" + EXTRA + "mixin/gui/MinecraftClientAccessor;getFPS()I", false);
        ClassNode hud = lookup.read(HUD);
        if (hud != null) {
            MethodNode host = method(hud, "onStartTick");
            for (String getter : getters) require(calls(host, TICK, getter, "()I") == 1, "one displayed " + getter);
            require(calls(host, EXTRA + "mixin/gui/MinecraftClientAccessor", "getFPS", "()I") == 1,
                    "one displayed current FPS");
            ClassNode plugin = lookup.read(EXTRA + "mixin/SodiumExtraMixinConfigPlugin");
            String mod = EXTRA + "client/SodiumExtraClientMod";
            require(plugin != null && calls(method(plugin, "createConfig"), mod, "mixinConfig",
                    "()Lnet/caffeinemc/caffeineconfig/CaffeineConfig;") == 1, "native config plugin initializes mod");
            ClassNode client = lookup.read(mod);
            require(client != null, "native mod bootstrap bytecode");
            int allocations = 0;
            for (AbstractInsnNode insn : method(client, "<clinit>").instructions)
                if (insn instanceof TypeInsnNode type && type.getOpcode() == Opcodes.NEW && type.desc.equals(TICK)) allocations++;
            require(allocations == 1, "native bootstrap eagerly creates tick handler before our targets prepare");
        }
        System.out.println("Sodium Extra metric selectors/nonloading gate/fallback: " + checks + " checks PASSED"
                + (hud == null ? " (optional distribution absent)" : " (actual 0.6.1 bootstrap and four HUD callsites)"));
    }

    private static void checkHook(MethodNode method, String selector, boolean bounded) {
        require(method.desc.equals("(I)I") && (method.access & Opcodes.ACC_STATIC) == 0, "expression handler signature");
        AnnotationNode hook = annotation(method.visibleAnnotations,
                "Lcom/llamalad7/mixinextras/injector/ModifyExpressionValue;");
        require(hook != null && List.of("onStartTick").equals(value(hook, "method")), "exact native HUD host");
        require(Integer.valueOf(1).equals(value(hook, "require")), "required metric expression");
        if (bounded) require(Integer.valueOf(1).equals(value(hook, "allow")), "unique relocated metric expression");
        require(Boolean.FALSE.equals(value(hook, "remap")), "third-party host stays unmapped");
        List<?> points = MixinTargetChecks.list(value(hook, "at"));
        require(points.size() == 1 && points.getFirst() instanceof AnnotationNode, "one expression point");
        AnnotationNode at = (AnnotationNode) points.getFirst();
        require("INVOKE".equals(value(at, "value")) && selector.equals(value(at, "target"))
                && Boolean.FALSE.equals(value(at, "remap")), "exact third-party getter owner and descriptor");
    }

    /** Execute the submitted handler instructions; replace only the module lookup with a controllable result. */
    private static void property(MethodNode source, String sourceOwner) throws Exception {
        String generated = "phaze/verification/SodiumMetric" + source.name.substring(source.name.indexOf('$') + 1);
        ClassNode node = new ClassNode();
        node.version = Opcodes.V21; node.access = Opcodes.ACC_PUBLIC; node.name = generated; node.superName = "java/lang/Object";
        node.fields.add(new FieldNode(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "fake", "I", null, null));
        MethodNode ctor = new MethodNode(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        ctor.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        ctor.instructions.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false));
        ctor.instructions.add(new InsnNode(Opcodes.RETURN)); node.methods.add(ctor);
        MethodNode copy = new MethodNode(Opcodes.ACC_PUBLIC, source.name, source.desc, null, null);
        source.accept(copy); copy.access = Opcodes.ACC_PUBLIC; copy.invisibleAnnotations = null; copy.visibleAnnotations = null;
        int replaced = 0;
        for (AbstractInsnNode insn : copy.instructions.toArray()) if (insn instanceof MethodInsnNode call) {
            require(call.getOpcode() == Opcodes.INVOKESTATIC && call.owner.equals(sourceOwner)
                    && call.name.equals("phaze$fakeFpsOrMinusOne") && call.desc.equals("()I"), "only module lookup is substituted");
            copy.instructions.set(call, new FieldInsnNode(Opcodes.GETSTATIC, generated, "fake", "I")); replaced++;
        }
        require(replaced == 1, "one module result per displayed statistic"); node.methods.add(copy);
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS); node.accept(writer);
        class BytecodeLoader extends ClassLoader { Class<?> define(byte[] bytes) { return defineClass(null, bytes, 0, bytes.length); } }
        Class<?> test = new BytecodeLoader().define(writer.toByteArray()); Object instance = test.getConstructor().newInstance();
        for (int fake : new int[]{-1, 0, 1, 9999, Integer.MAX_VALUE}) for (int actual : new int[]{-1, 0, 27, 1000, Integer.MAX_VALUE}) {
            test.getField("fake").setInt(null, fake);
            require((int) test.getMethod(source.name, int.class).invoke(instance, actual) == (fake >= 0 ? fake : actual),
                    "disabled preserves native value; enabled replaces it, including zero");
        }
    }

    private static int calls(MethodNode method, String owner, String name, String desc) {
        int count = 0;
        for (AbstractInsnNode insn : method.instructions) if (insn instanceof MethodInsnNode call
                && call.owner.equals(owner) && call.name.equals(name) && call.desc.equals(desc)) count++;
        return count;
    }
    private static MethodNode method(ClassNode node, String name) {
        List<MethodNode> matches = node.methods.stream().filter(m -> m.name.equals(name)).toList();
        require(matches.size() == 1, "unique method " + node.name + "." + name); return matches.getFirst();
    }
    private static AnnotationNode annotation(List<AnnotationNode> annotations, String desc) {
        if (annotations != null) for (AnnotationNode annotation : annotations) if (annotation.desc.equals(desc)) return annotation;
        return null;
    }
    private static Object value(AnnotationNode annotation, String key) { return MixinTargetChecks.value(annotation, key); }
    private static void require(boolean value, String message) {
        checks++; if (!value) throw new AssertionError("Sodium Extra: " + message);
    }
}
