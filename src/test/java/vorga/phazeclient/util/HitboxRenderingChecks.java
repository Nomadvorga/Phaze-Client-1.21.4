package vorga.phazeclient.util;

import vorga.phazeclient.util.HitboxStyleCache.DrawStyle;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

public final class HitboxRenderingChecks {
    private static int checks;

    public static void main(String[] args) throws Exception {
        styleParity();
        retainedStyles();
        nativeGeometry();
        submissionProof();
        injectionContract();
        System.out.println("HitboxRenderingChecks: " + checks + " checks passed");
    }

    private static void styleParity() {
        HitboxStyleCache cache = new HitboxStyleCache();
        int[] colors = {0, -1, 0x01ABCDEF, 0x80FEDCBA, 0xFFFF3030};
        float[] widths = {1, 1.5F, 6, 0, -0.0F, -1, Float.NaN, Float.POSITIVE_INFINITY};
        float[] opacities = {0, -0.0F, 0.3F, 0.5F, 1, -1, 2, Float.NaN,
                Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY, Float.intBitsToFloat(0x7FC00001)};
        for (boolean targeted : new boolean[]{false, true}) {
            for (boolean filled : new boolean[]{false, true}) {
                for (int color : colors) for (float width : widths) for (float opacity : opacities) {
                    assertStyle(cache.get(targeted, color, width, filled, opacity), color, width, filled, opacity);
                }
            }
        }
        Random random = new Random(474506);
        for (int i = 0; i < 10_000; i++) {
            int color = random.nextInt();
            float width = random.nextFloat() * 5 + 1;
            float opacity = random.nextFloat() * 3 - 1;
            boolean filled = random.nextBoolean();
            assertStyle(cache.get(random.nextBoolean(), color, width, filled, opacity), color, width, filled, opacity);
        }
        DrawStyle normal = cache.get(false, -1, 1, true, 0.3F);
        DrawStyle targeted = cache.get(true, 0xFFFF3030, 1, true, 0.3F);
        for (int i = 0; i < 10_000; i++) {
            check(cache.get(false, -1, 1, true, 0.3F) == normal, "normal style reuses identity across entities/frames");
            check(cache.get(true, 0xFFFF3030, 1, true, 0.3F) == targeted, "targeted style does not evict normal style");
        }
        DrawStyle outline = cache.get(false, 0x80ABCDEF, 2.5F, false, 0);
        check(cache.get(false, 0x80ABCDEF, 2.5F, false, Float.NaN) == outline,
                "hidden opacity cannot invalidate outline-only styles");
        check(cache.get(false, 0x80ABCDEE, 2.5F, false, 0) != outline, "stroke edits invalidate immediately");
        DrawStyle current = cache.get(false, -1, 1, false, 0);
        check(cache.get(false, -1, 1.5F, false, 0) != current, "width edits invalidate immediately");
        current = cache.get(false, -1, 1.5F, false, 0);
        check(cache.get(false, -1, 1.5F, true, 0) != current, "fill toggles invalidate immediately");
        current = cache.get(false, -1, 1.5F, true, 0);
        check(cache.get(false, -1, 1.5F, true, 1) != current, "opacity edits invalidate immediately");
    }

    private static void assertStyle(DrawStyle actual, int stroke, float width, boolean filled, float opacity) {
        int alpha = Math.round(Math.max(0.0F, Math.min(1.0F, opacity)) * 255.0F);
        int fill = filled ? (alpha << 24) | (stroke & 0x00FFFFFF) : 0;
        check(actual.stroke() == stroke && actual.fill() == fill
                        && Float.floatToRawIntBits(actual.strokeWidth()) == Float.floatToRawIntBits(width),
                "cached style preserves exact stroke, fill, clamp/round and width bits");
    }

    private static void retainedStyles() {
        HitboxStyleCache cache = new HitboxStyleCache();
        List<DrawStyle> submitted = new ArrayList<>();
        submitted.add(cache.get(false, 0x80ABCDEF, 1.5F, true, 0.3F));
        submitted.add(cache.get(true, 0xFFFF3030, 6, false, 1));
        submitted.add(cache.get(false, 0xFF000000, 2, true, 1));
        assertStyle(submitted.get(0), 0x80ABCDEF, 1.5F, true, 0.3F);
        assertStyle(submitted.get(1), 0xFFFF3030, 6, false, 1);
        assertStyle(submitted.get(2), 0xFF000000, 2, true, 1);
        check(submitted.size() == 3, "style edits preserve every already submitted immutable value");
    }


    private static void submissionProof() {
        HitboxRenderStats.setEnabled(false);
        HitboxRenderStats.recordCustomStyle();
        HitboxRenderStats.recordMainBox(42, false);
        check(HitboxRenderStats.snapshot().mainBoxes() == 0, "proof is disabled by default/off switch");
        HitboxRenderStats.setEnabled(true);
        for (int count : new int[]{1, 10, 50, 130}) {
            HitboxRenderStats.reset();
            int[] expected = new int[count];
            for (int i = 0; i < count; i++) {
                expected[i] = 100 + i;
                HitboxRenderStats.recordCustomStyle();
                HitboxRenderStats.recordMainBox(expected[i], false);
            }
            var proof = HitboxRenderStats.snapshot();
            check(proof.mainBoxes() == count && proof.customStyles() == count && proof.highlightedBoxes() == 0,
                    "1/10/50 box proof counts every main submission, including array growth");
            check(Arrays.equals(proof.entityIds(), expected), "proof exposes all actual entity IDs");
            proof.entityIds()[0] = -1;
            check(HitboxRenderStats.snapshot().entityIds()[0] == expected[0], "snapshots cannot mutate recorded IDs");
        }
        HitboxRenderStats.reset();
        HitboxRenderStats.recordMainBox(5, false);
        HitboxRenderStats.recordMainBox(5, true);
        check(HitboxRenderStats.snapshot().mainBoxes() == 2 && HitboxRenderStats.snapshot().highlightedBoxes() == 1,
                "local-server highlighted duplicates are visible in the proof");
        HitboxRenderStats.reset();
        check(HitboxRenderStats.snapshot().mainBoxes() == 0 && HitboxRenderStats.snapshot().customStyles() == 0,
                "each proof frame starts empty");
        HitboxRenderStats.setEnabled(false);
    }

    private static void nativeGeometry() throws Exception {
        vorga.phazeclient.api.system.render.BoxGeometryChecks.main(new String[0]);
    }

    private static void injectionContract() throws Exception {
        ClassNode mixin = readClass("vorga/phazeclient/mixins/EntityRenderDispatcherMixin");
        MethodNode render = method(mixin, "phaze$redirectHitboxRender");
        AnnotationNode wrap = annotation(render, "WrapOperation");
        AnnotationNode at = site(wrap);
        check(value(at, "target").equals("Lnet/minecraft/client/render/VertexRendering;drawBox(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;Lnet/minecraft/util/math/Box;FFFF)V")
                        && value(at, "ordinal").equals(0),
                "primary-only wrap leaves native dragon, eye, mount, server and look flow intact");
        check(value(wrap, "method").toString().contains("renderHitbox"),
                "primary replacement is inside native renderHitbox, not around the entire method");
        check(calls(render, "vorga/phazeclient/api/system/render/Render3DUtil", "drawBox") == 1,
                "primary hitboxes use the shared world batcher");
        check(calls(render, "vorga/phazeclient/util/HitboxRenderStats", "recordMainBox") == 1,
                "primary hitbox proof records each emitted entity once");
        requireLookMask(mixin, "Lnet/minecraft/client/render/VertexRendering;drawVector(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;Lorg/joml/Vector3f;Lnet/minecraft/util/math/Vec3d;I)V", 0);
        requireLookMask(mixin, "Lnet/minecraft/client/render/VertexRendering;drawBox(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;DDDDDDFFFF)V", 0);
        for (MethodNode handler : mixin.methods) for (var instruction : handler.instructions) {
            if (instruction instanceof MethodInsnNode call)
                check(!call.name.equals("cancel") && !call.owner.endsWith("GpuDraw"),
                        "native debug flow remains active and geometry uses the shared renderer");
        }
    }


    private static void requireLookMask(ClassNode mixin, String target, int ordinal) {
        for (MethodNode handler : mixin.methods) {
            List<AnnotationNode> annotations = new ArrayList<>();
            if (handler.visibleAnnotations != null) annotations.addAll(handler.visibleAnnotations);
            if (handler.invisibleAnnotations != null) annotations.addAll(handler.invisibleAnnotations);
            for (AnnotationNode injection : annotations) {
                if (!(injection.desc.endsWith("/WrapOperation;") || injection.desc.endsWith("/WrapWithCondition;")
                        || injection.desc.endsWith("/Redirect;"))) continue;
                AnnotationNode point = site(injection);
                int actualOrdinal = 0;
                for (int index = 0; index < point.values.size(); index += 2)
                    if (point.values.get(index).equals("ordinal")) actualOrdinal = (Integer) point.values.get(index + 1);
                if (!value(point, "target").equals(target) || actualOrdinal != ordinal) continue;
                check(java.util.stream.StreamSupport.stream(handler.instructions.spliterator(), false)
                                .anyMatch(instruction -> instruction instanceof org.objectweb.asm.tree.FieldInsnNode field
                                        && field.name.equals("showLookLine"))
                                && calls(handler, "vorga/phazeclient/implement/features/modules/overlay/HitboxCustomizer", "isEnabled") == 1,
                        "native look and eye masks retain the enabled/showLookLine setting gate");
                return;
            }
        }
        throw new AssertionError("Missing native look/eye mask target=" + target + " ordinal=" + ordinal);
    }

    private static long calls(MethodNode method, String owner, String name) {
        long count = 0;
        for (var instruction : method.instructions) {
            if (instruction instanceof MethodInsnNode call && call.owner.equals(owner) && call.name.equals(name)) count++;
        }
        return count;
    }

    private static ClassNode readClass(String name) throws Exception {
        try (InputStream input = HitboxRenderingChecks.class.getClassLoader().getResourceAsStream(name + ".class")) {
            if (input == null) throw new AssertionError("Missing class: " + name);
            ClassNode node = new ClassNode();
            new ClassReader(input).accept(node, 0);
            return node;
        }
    }

    private static MethodNode method(ClassNode owner, String name) {
        return owner.methods.stream().filter(method -> method.name.equals(name)).findFirst().orElseThrow();
    }

    private static AnnotationNode annotation(MethodNode method, String simpleName) {
        List<AnnotationNode> annotations = new ArrayList<>();
        if (method.visibleAnnotations != null) annotations.addAll(method.visibleAnnotations);
        if (method.invisibleAnnotations != null) annotations.addAll(method.invisibleAnnotations);
        return annotations.stream().filter(annotation -> annotation.desc.endsWith("/" + simpleName + ";")).findFirst().orElseThrow();
    }

    private static Object value(AnnotationNode annotation, String key) {
        for (int i = 0; i < annotation.values.size(); i += 2) {
            if (annotation.values.get(i).equals(key)) return annotation.values.get(i + 1);
        }
        throw new AssertionError("Missing annotation value: " + key);
    }

    private static AnnotationNode site(AnnotationNode annotation) {
        Object at = value(annotation, "at");
        return (AnnotationNode) (at instanceof List<?> sites ? sites.get(0) : at);
    }

    private static void check(boolean success, String message) {
        checks++;
        if (!success) throw new AssertionError(message);
    }
}
