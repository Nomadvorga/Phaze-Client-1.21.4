package vorga.phazeclient.implement.cosmetics;

import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.render.entity.state.EntityRenderState;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.List;

public final class CosmeticsPreviewCacheChecks {
    private static int checks;

    public static void main(String[] args) throws Exception {
        unchangedFramesHaveNoCaptureOrRasterBudget();
        actualContentChangesAreImmediateAndCollisionSafe();
        animationIsVisibleAndRateLimited();
        oneTargetSurvivesRepaintsAndClosesOnEveryOwnershipBoundary();
        allocationFailureDoesNotRetainTheOldOwner();
        previewResolutionIsBoundedAndPreservesFitting();
        nativeRasterKeysExcludeCompositionOnlyChanges();
        appearanceFieldsInvalidateIndependently();
        livePathUsesTheCacheAndSkipsWorldShadowCapture();
        nativeRendererHookMatchesMappedSignatures();
        scopedNativeStateHasExactIdentityAndExceptionOwnership();
        ownedPageCapturesOnceAndRetainsFullNativeDispatcher();
        actualNativeBridgeAndOracleHaveExactSelectors();
        fadeIsAppliedOnceWithPremultipliedChannels();
        nativeFramebufferCacheSurvivesScopedRestores();
        itemSamplingPreservesNativeColorsWithoutChangingPreviewSampling();
        System.out.println("Cosmetics preview cache checks passed: " + checks);
    }

    private static void unchangedFramesHaveNoCaptureOrRasterBudget() {
        CosmeticPreviewFrame frame = new CosmeticPreviewFrame();
        CosmeticPreviewCache<Long, Target> cache = new CosmeticPreviewCache<>();
        int[] allocations = {0};
        Object content = new Object(), animation = new Object();
        long now = 1;
        check(frame.needsCapture(content, animation, now), "first capture is required");
        frame.captured(content, animation, now);
        Target target = cache.acquire(frame, 264, 200, (w, h) -> { allocations[0]++; return new Target(); });
        check(cache.needsRender(frame.revision()), "first raster is required");
        cache.rendered(frame.revision());
        frame.rasterised();
        for (int i = 0; i < 10000; i++) {
            now += 1_000_000_000L;
            if (frame.needsCapture(content, animation, now)) throw new AssertionError("Idle capture at " + i);
            if (cache.acquire(frame, 264, 200, (w, h) -> { throw new AssertionError("Idle allocation"); }) != target
                    || cache.needsRender(frame.revision())) throw new AssertionError("Idle raster at " + i);
            frame.composited();
        }
        check(allocations[0] == 1 && frame.revision() == 1 && frame.rasters() == 1 && frame.composites() == 10000,
                "10000 unchanged frames submit exactly 10000 quads, no additional captures/rasters/allocations");
        cache.close();
        frame.close();
        check(target.closes == 1 && !frame.needsCapture(new Object(), new Object(), now + 1),
                "closed pages release ownership and cannot resume stale work");
    }

    private static void actualContentChangesAreImmediateAndCollisionSafe() {
        CosmeticPreviewFrame frame = new CosmeticPreviewFrame();
        frame.captured("Aa", "idle", 100);
        check("Aa".hashCode() == "BB".hashCode() && frame.needsCapture("BB", "idle", 101),
                "equal integer hashes never alias distinct selections/appearance");
        frame.captured("BB", "idle", 101);
        check(frame.needsCapture("skin changed", "idle", 102), "content changes bypass animation throttling");
        check(!frame.needsCapture("BB", "idle", Long.MAX_VALUE), "elapsed time alone never dirties the preview");
        frame.close();
        frame.close();
        try {
            frame.captured("late", "late", 103);
            throw new AssertionError("Capture accepted after close");
        } catch (IllegalStateException expected) { checks++; }
    }

    private static void animationIsVisibleAndRateLimited() {
        CosmeticPreviewFrame frame = new CosmeticPreviewFrame();
        frame.captured("same", "phase A", 1);
        check(!frame.needsCapture("same", "phase B", 1_000_001), "sub-frame animation work is coalesced");
        check(frame.needsCapture("same", "phase B", 20_000_001), "a visible changed phase eventually captures");
        var first = CosmeticPreviewFrame.motion(80, 0, 40, 5.5F, true, false, 0, null);
        check(first.equals(CosmeticPreviewFrame.motion(80, 0.00001, 40, 5.5F, true, false, 0, null)),
                "advancing time within the same visible phase stays clean");
        check(!first.equals(CosmeticPreviewFrame.motion(80, 0.5, 40, 5.5F, true, false, 0, null)),
                "wing animation continues to change the real preview");
        check(CosmeticPreviewFrame.motion(80, 0, 40, 0, true, false, 0, null)
                        .equals(CosmeticPreviewFrame.motion(80, 1, 40, 0, true, false, 0, null)),
                "zero wing motion has no wall-clock invalidation");
        check(!CosmeticPreviewFrame.motion(80, 0, 40, 0, false, true, 0, null)
                        .equals(CosmeticPreviewFrame.motion(80, 0.6, 40, 0, false, true, 0, null)),
                "companion bobbing remains animated");
        check(!first.equals(CosmeticPreviewFrame.motion(80, 0, 40, 5.5F, true, false, 0, "GIF frame")),
                "animated capes invalidate on the actual frame identity");
        check(!first.equals(CosmeticPreviewFrame.motion(80, 0, 40, 5.5F, true, false, 1, null)),
                "native time-sensitive item/pose animation can request its next frame");
        for (boolean frozenPlayer : new boolean[]{true, false}) {
            CosmeticPreviewFrame session = new CosmeticPreviewFrame();
            int captures = 0;
            for (int i = 0; i < 60000; i++) {
                long now = i * 1_000_000L;
                var motion = CosmeticPreviewFrame.motion(frozenPlayer ? 80 : 80 + i / 50, i * 0.001,
                        70, 5.5F, true, false, 0, null);
                if (session.needsCapture("same", motion, now)) {
                    session.captured("same", motion, now);
                    captures++;
                }
            }
            check(captures > 100 && captures < 3600, "visible animation preserves motion within the 60 Hz ceiling");
            System.out.println("Preview CPU policy, " + (frozenPlayer ? "frozen game ticks" : "20 Hz game ticks")
                    + ": " + captures + " changing captures / 60000 composed frames");
        }
    }

    private static void oneTargetSurvivesRepaintsAndClosesOnEveryOwnershipBoundary() {
        CosmeticPreviewCache<String, Target> cache = new CosmeticPreviewCache<>();
        Object firstOwner = new Object(), secondOwner = new Object();
        Target first = cache.acquire(firstOwner, 264, 200, (w, h) -> new Target());
        check(cache.current(firstOwner, 264, 200) == first && cache.current(secondOwner, 264, 200) == null
                        && cache.current(firstOwner, 265, 200) == null,
                "direct replay cannot use another owner or a mismatched raster size");
        cache.rendered("A");
        check(cache.needsRender("B"), "changed content repaints");
        check(cache.acquire(firstOwner, 264, 200, (w, h) -> { throw new AssertionError(); }) == first,
                "repainting does not recreate native textures");
        Target resized = cache.acquire(firstOwner, 528, 400, (w, h) -> new Target());
        check(first.closes == 1 && cache.needsRender("A"), "GUI/DPI resize releases both old attachments and dirties raster");
        Target nextOwner = cache.acquire(secondOwner, 528, 400, (w, h) -> new Target());
        check(resized.closes == 1 && cache.needsRender("A"), "owner replacement never reuses another session's raster");
        check(!cache.release(firstOwner) && nextOwner.closes == 0, "late close cannot release a newer session");
        check(cache.release(secondOwner) && nextOwner.closes == 1, "closing the active page releases its target");
        cache.close();
        check(nextOwner.closes == 1, "shutdown after page close is idempotent");
    }

    private static void allocationFailureDoesNotRetainTheOldOwner() {
        CosmeticPreviewCache<String, Target> cache = new CosmeticPreviewCache<>();
        Object owner = new Object();
        Target old = cache.acquire(owner, 20, 20, (w, h) -> new Target());
        try {
            cache.acquire(owner, 21, 20, (w, h) -> { throw new IllegalArgumentException("factory failure"); });
            throw new AssertionError("Missing factory failure");
        } catch (IllegalArgumentException expected) { checks++; }
        Target retry = cache.acquire(owner, 21, 20, (w, h) -> new Target());
        check(old.closes == 1 && retry.closes == 0 && cache.needsRender("same"), "failed resize can retry without leaked/stale target");
        cache.close();
        check(retry.closes == 1, "replacement target also closes once");
        try {
            cache.acquire(owner, 21, 20, (w, h) -> null);
            throw new AssertionError("Null target accepted");
        } catch (NullPointerException expected) { checks++; }
        check(cache.current(owner, 21, 20) == null && !cache.release(owner),
                "an unsuccessful allocation never publishes a new owner");
    }

    private static void previewResolutionIsBoundedAndPreservesFitting() {
        for (int factor : new int[]{1, 2, 3, 4, 8}) {
            for (int[] viewport : new int[][]{{132, 100}, {133, 79}, {80, 131}}) {
                int width = viewport[0] * factor, height = viewport[1] * factor;
                var size = CosmeticPlayerPreviewRenderer.RasterSize.of(width, height);
                check(size.width() >= 1 && size.height() >= 1 && size.width() <= 768 && size.height() <= 768,
                        "preview allocation stays bounded across GUI/DPI scales");
                check(Math.max(size.width(), size.height()) >= Math.min(768, Math.max(width, height)),
                        "preview retains at least native display resolution until its high-DPI budget is reached");
                check((long) size.width() * size.height() <= ((3L * width + 1) / 2) * ((3L * height + 1) / 2),
                        "supersampling stays within a 2.25x pixel budget, allowing odd-size rounding");
                float scale = 43 * factor;
                float rasterX = size.width() * .5F + .31F * (scale * size.width() / width);
                float rasterY = size.height() * .5F + .67F * (scale * size.height() / height);
                check(Math.abs(rasterX * width / size.width() - (width * .5F + .31F * scale)) < .0001F
                                && Math.abs(rasterY * height / size.height() - (height * .5F + .67F * scale)) < .0001F,
                        "upscaled geometry retains its original size and placement, including odd target dimensions");
            }
        }
        var tiny = CosmeticPlayerPreviewRenderer.RasterSize.of(1, 1);
        check(tiny.width() > 0 && tiny.height() > 0,
                "small transitioning viewports never allocate empty attachments");
    }

    private static void nativeRasterKeysExcludeCompositionOnlyChanges() throws Exception {
        Class<?> keyType=Class.forName("vorga.phazeclient.implement.cosmetics.CosmeticPlayerPreviewRenderer$RasterKey");
        Constructor<?> constructor=keyType.getDeclaredConstructor(long.class,Object.class);constructor.setAccessible(true);
        Object first=constructor.newInstance(4L,"Aa"),same=constructor.newInstance(4L,"Aa");
        check(first.equals(same),"native immediate raster identity is stable across composition-only calls");
        check(!first.equals(constructor.newInstance(5L,"Aa")),"new captured player content invalidates raster");
        check(!first.equals(constructor.newInstance(4L,"BB")),"equal hash codes cannot alias distinct native input keys");
        ClassNode renderer=bytecode("vorga/phazeclient/implement/cosmetics/CosmeticPlayerPreviewRenderer");
        check(calls(renderer,"render").containsAll(List.of("acquire","needsRender","rendered","revision")),
                "live native raster checks session dimensions and collision-safe content before drawing");
        check(calls(renderer,"render").contains("getScaleFactor"),"native DPI participates in bounded target dimensions");
    }

    private static void nativeRendererHookMatchesMappedSignatures() throws Exception {
        ClassNode renderer=bytecode("vorga/phazeclient/implement/cosmetics/CosmeticPlayerPreviewRenderer");
        String signature="(Lnet/minecraft/client/gui/DrawContext;Lvorga/phazeclient/implement/cosmetics/CosmeticPreviewFrame;FIIIILjava/lang/Object;Ljava/lang/Runnable;)V";
        check(renderer.methods.stream().anyMatch(m->m.name.equals("render")&&m.desc.equals(signature)&&(m.access&Opcodes.ACC_PUBLIC)!=0),
                "native immediate public cache entry point matches the menu contract");
        check(calls(renderer,"render").containsAll(List.of("raster","draw","rasterised","composited")),"native target separates raster and composite counters");
        check(calls(renderer,"release").contains("release")&&calls(renderer,"close").contains("close"),"page release and shutdown close owned target");
    }

    private static void fadeIsAppliedOnceWithPremultipliedChannels() throws Exception {
        String fragment=java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/assets/phaze/shaders/core/cosmetic_preview.fsh"));
        check(fragment.contains("c*vertexColor.a*ColorModulator"),"native fragment multiplies all premultiplied channels by fade once");
        check(!fragment.contains("c.a*=")&&!fragment.contains("c.rgb*="),"native composition does not square fade on RGB or alpha");
        ClassNode target=bytecode("vorga/phazeclient/implement/cosmetics/CosmeticRenderTarget");
        MethodNode draw=target.methods.stream().filter(m->m.name.equals("draw")).findFirst().orElseThrow();
        check(calls(draw).contains("blendFunc"),"native cached blit configures its premultiplied blend");
        boolean one=false,oneMinus=false;
        for(var instruction:draw.instructions)if(instruction instanceof org.objectweb.asm.tree.InsnNode n&&n.getOpcode()==Opcodes.ICONST_1)one=true;
        else if(instruction instanceof org.objectweb.asm.tree.IntInsnNode n&&n.operand==771)oneMinus=true;
        check(one&&oneMinus,"native cached blit uses ONE/ONE_MINUS_SRC_ALPHA");
    }



    private static void appearanceFieldsInvalidateIndependently() throws Exception {
        Class<?> type = CosmeticPlayerPreviewInputs.Content.class;
        RecordComponent[] fields = type.getRecordComponents();
        Class<?>[] parameterTypes = new Class<?>[fields.length];
        Object[] original = new Object[fields.length];
        for (int i = 0; i < fields.length; i++) {
            parameterTypes[i] = fields[i].getType();
            original[i] = value(parameterTypes[i], false);
        }
        Constructor<?> constructor = type.getDeclaredConstructor(parameterTypes);
        Object baseline = constructor.newInstance(original);
        for (int i = 0; i < fields.length; i++) {
            Object[] changed = original.clone();
            changed[i] = value(parameterTypes[i], true);
            check(!baseline.equals(constructor.newInstance(changed)), "appearance invalidates for " + fields[i].getName());
        }
        long before = CosmeticPreviewResources.revision();
        CosmeticPreviewResources.invalidate();
        check(CosmeticPreviewResources.revision() == before + 1, "resource reload has a monotonic invalidation generation");
    }

    private static Object value(Class<?> type, boolean changed) {
        if (type == boolean.class) return changed;
        if (type == int.class) return changed ? 1 : 0;
        if (type == long.class) return changed ? 1L : 0L;
        if (type == float.class) return changed ? 1.0F : 0.0F;
        if (type == String.class) return changed ? "different" : "same";
        return changed ? new Object() : null;
    }

    private static void livePathUsesTheCacheAndSkipsWorldShadowCapture() throws Exception {
        ClassNode renderer=bytecode("vorga/phazeclient/implement/cosmetics/CosmeticPlayerPreviewRenderer");
        check(calls(renderer,"render").containsAll(List.of("isOpen","acquire","needsRender","raster","rendered","draw")),
                "live immediate renderer gates and reuses session target");
        check(renderer.methods.stream().flatMap(m->calls(m).stream()).noneMatch("getAndUpdateRenderState"::equals),"cache path does not capture world shadow state");
        ClassNode target=bytecode("vorga/phazeclient/implement/cosmetics/CosmeticRenderTarget");
        check(target.methods.stream().anyMatch(m->calls(m).contains("rasteriseUnclipped")),"player and thumbnail target share native clip isolation");
        check(calls(target,"raster").containsAll(List.of("<init>","close"))&&calls(target,"draw").contains("close"),"both FBO passes restore saved native render state even on failure");
        ClassNode state=bytecode("vorga/phazeclient/implement/cosmetics/CosmeticRenderTarget$State");
        check(calls(state,"close").containsAll(List.of("_glBindFramebuffer","viewport","setProjectionMatrix","setShader","setShaderFog","depthMask","colorMask","depthFunc")),
                "native FBO restores attachments, viewport, transform, shader, fog and write/depth state");
    }

    private static void scopedNativeStateHasExactIdentityAndExceptionOwnership() throws Exception {
        net.minecraft.SharedConstants.createGameVersion();
        net.minecraft.Bootstrap.initialize();
        var field = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        var unsafe = (sun.misc.Unsafe) field.get(null);
        var player = (net.minecraft.client.network.ClientPlayerEntity) unsafe.allocateInstance(net.minecraft.client.network.ClientPlayerEntity.class);
        var otherPlayer = (net.minecraft.client.network.ClientPlayerEntity) unsafe.allocateInstance(net.minecraft.client.network.ClientPlayerEntity.class);
        var renderer = (net.minecraft.client.render.entity.PlayerEntityRenderer) unsafe.allocateInstance(net.minecraft.client.render.entity.PlayerEntityRenderer.class);
        var otherRenderer = (net.minecraft.client.render.entity.PlayerEntityRenderer) unsafe.allocateInstance(net.minecraft.client.render.entity.PlayerEntityRenderer.class);
        var first = new net.minecraft.client.render.entity.state.PlayerEntityRenderState();
        var nested = new net.minecraft.client.render.entity.state.PlayerEntityRenderState();
        check(CosmeticPlayerPreviewRenderer.retainedEntityState(renderer, player) == null, "ordinary world submission has no retained GUI state");
        RuntimeException expected = new RuntimeException("native draw failure");
        try {
            CosmeticPlayerPreviewRenderer.withEntityState(player, renderer, first, () -> {
                check(CosmeticPlayerPreviewRenderer.retainedEntityState(renderer, player) == first,
                        "only the exact scoped renderer and player receive the actual captured state");
                check(CosmeticPlayerPreviewRenderer.retainedEntityState(renderer, otherPlayer) == null
                                && CosmeticPlayerPreviewRenderer.retainedEntityState(otherRenderer, player) == null,
                        "different player or different native renderer must keep the original world capture");
                CosmeticPlayerPreviewRenderer.withEntityState(otherPlayer, otherRenderer, nested, () -> {
                    check(CosmeticPlayerPreviewRenderer.retainedEntityState(otherRenderer, otherPlayer) == nested
                                    && CosmeticPlayerPreviewRenderer.retainedEntityState(renderer, player) == null,
                            "nested preview submission owns only its exact pair");
                });
                check(CosmeticPlayerPreviewRenderer.retainedEntityState(renderer, player) == first,
                        "nested native submission restores its parent captured state");
                try {
                    CosmeticPlayerPreviewRenderer.withEntityState(otherPlayer, otherRenderer, nested, () -> { throw expected; });
                    throw new AssertionError("Missing nested native failure");
                } catch (RuntimeException failure) {
                    check(failure == expected && CosmeticPlayerPreviewRenderer.retainedEntityState(renderer, player) == first,
                            "nested exceptions preserve their original exception and restore the parent state");
                }
                throw expected;
            });
            throw new AssertionError("Missing native failure");
        } catch (RuntimeException failure) {
            check(failure == expected && CosmeticPlayerPreviewRenderer.retainedEntityState(renderer, player) == null,
                    "terminal native failure removes captured-state ownership before propagation");
        }
        try {
            CosmeticPlayerPreviewRenderer.withEntityState(player, renderer, null, () -> { throw new AssertionError("null state draw"); });
            throw new AssertionError("Null captured state accepted");
        } catch (NullPointerException expectedNull) {
            check(CosmeticPlayerPreviewRenderer.retainedEntityState(renderer, player) == null,
                    "failed native submission construction leaves no state scope");
        }
    }

    private static void ownedPageCapturesOnceAndRetainsFullNativeDispatcher() throws Exception {
        ClassNode page = bytecode("vorga/phazeclient/implement/menu/components/implement/other/CosmeticPlayerPreview");
        check(calls(page, "captureEntityRenderState").containsAll(List.of("createRenderState", "getPose", "setPose", "renderPreview")),
                "owned capture retains a native state and restores actual player pose");
        check(page.methods.stream().flatMap(m -> calls(m).stream()).anyMatch("updateRenderState"::equals)
                        && page.methods.stream().flatMap(m -> calls(m).stream()).noneMatch("getAndUpdateRenderState"::equals),
                "page updates its owned state without touching the shared native world state");
        check(calls(page, "drawEntity").containsAll(List.of("withEntityState", "getRotation", "phaze$previewRenderShadows", "setRotation", "setRenderShadows", "push", "pop")),
                "immediate native draw scopes captured state, matrix, camera and original shadow flag");
        check(page.methods.stream().flatMap(m -> m.instructions.iterator().hasNext() ? calls(m).stream() : java.util.stream.Stream.<String>empty())
                        .anyMatch("render"::equals), "owned preview still invokes the complete native entity dispatcher");
        check(page.methods.stream().flatMap(m -> java.util.stream.StreamSupport.stream(m.instructions.spliterator(), false))
                        .noneMatch(n -> n instanceof MethodInsnNode call && call.owner.equals("net/minecraft/client/gui/screen/ingame/InventoryScreen")),
                "owned cache bypasses repeated generic InventoryScreen GUI preparation");
        check(calls(page, "releasePlayerPreview").containsAll(List.of("release", "close", "clear")),
                "page close preserves CPU and native resource lifecycle release");
        var release = page.methods.stream().filter(m -> m.name.equals("releasePlayerPreview")).findFirst().orElseThrow();
        check(java.util.stream.StreamSupport.stream(release.instructions.spliterator(), false).anyMatch(n ->
                        n instanceof org.objectweb.asm.tree.FieldInsnNode f && f.getOpcode() == Opcodes.PUTFIELD && f.name.equals("cachedPreviewRenderState")),
                "page close also releases its retained native render state");
    }

    private static void actualNativeBridgeAndOracleHaveExactSelectors() throws Exception {
        ClassNode dispatcher = bytecode("net/minecraft/client/render/entity/EntityRenderDispatcher");
        String descriptor = "(Lnet/minecraft/entity/Entity;DDDFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/client/render/entity/EntityRenderer;)V";
        MethodNode dispatch = dispatcher.methods.stream().filter(m -> m.name.equals("render") && m.desc.equals(descriptor)).findFirst().orElseThrow();
        check(java.util.stream.StreamSupport.stream(dispatch.instructions.spliterator(), false).filter(n -> n instanceof MethodInsnNode call
                        && call.owner.equals("net/minecraft/client/render/entity/EntityRenderer") && call.name.equals("getAndUpdateRenderState")
                        && call.desc.equals("(Lnet/minecraft/entity/Entity;F)Lnet/minecraft/client/render/entity/state/EntityRenderState;")).count() == 1,
                "version adapter targets exactly the actual native21 state capture call");
        ClassNode hook = bytecode("vorga/phazeclient/mixins/CosmeticPreviewEntityDispatcherMixin");
        check(calls(hook, "phaze$retainOwnedPreviewState").containsAll(List.of("retainedEntityState", "call")),
                "native adapter keeps the genuine original operation for every unmatched entity/renderer");
        ClassNode context = bytecode("net/minecraft/client/gui/DrawContext");
        MethodNode immediate = context.methods.stream().filter(m -> m.name.equals("draw")
                && m.desc.equals("(Ljava/util/function/Consumer;)V")).findFirst().orElseThrow();
        check(calls(immediate).equals(List.of("accept", "draw")),
                "native21 submission consumes matrices/state/lights synchronously, then flushes vertices before returning");
        ClassNode oracle = bytecode("vorga/phazeclient/mixins/test/CosmeticsPreviewGuiTestMixin");
        check(calls(oracle, "phaze$countPreviewPreparations").contains("previewBodyYaw"),
                "generic InventoryScreen preparation oracle filters the genuine preview scope");
        check(bytecode("net/minecraft/client/gui/screen/ingame/InventoryScreen").methods.stream().anyMatch(m ->
                        m.name.equals("drawEntity") && m.desc.equals("(Lnet/minecraft/client/gui/DrawContext;FFFLorg/joml/Vector3f;Lorg/joml/Quaternionf;Lorg/joml/Quaternionf;Lnet/minecraft/entity/LivingEntity;)V")),
                "generic preparation positive control uses an existing native GUI overload");
    }

    private static void nativeFramebufferCacheSurvivesScopedRestores() throws Exception {
        // Execute the actual native cache and actual compiled restore prefix; replace only the GL sink.
        String nativeGl = "com/mojang/blaze3d/platform/GlStateManager";
        String nativeState = nativeGl + "$FramebufferState";
        String restoreOwner = "vorga/phazeclient/implement/cosmetics/CosmeticRenderTarget$State";
        String fixture = "phaze/check/FramebufferRestore";
        String cache = fixture + "Cache", binding = fixture + "Binding";
        ClassNode nativeCache = bytecode(nativeGl), nativeBinding = bytecode(nativeState);
        nativeCache.fields.removeIf(f -> !f.name.equals("READ_FRAMEBUFFER") && !f.name.equals("DRAW_FRAMEBUFFER"));
        nativeCache.methods.removeIf(m -> !m.name.equals("_glBindFramebuffer"));
        nativeCache.fields.forEach(f -> f.access = Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC);
        for (var instruction : nativeCache.methods.getFirst().instructions.toArray()) {
            if (instruction instanceof MethodInsnNode call && call.owner.equals("com/mojang/blaze3d/systems/RenderSystem")) {
                check(call.name.equals("assertOnRenderThreadOrInit") && call.desc.equals("()V"), "only native thread assertion is bypassed by CPU binding fixture");
                nativeCache.methods.getFirst().instructions.remove(call);
            } else if (instruction instanceof MethodInsnNode call && call.name.equals("glBindFramebuffer")) {
                call.owner = "vorga/phazeclient/implement/cosmetics/CosmeticsPreviewCacheChecks";
                call.name = "captureFramebufferBinding";
            }
        }
        nativeBinding.access = Opcodes.ACC_PUBLIC | Opcodes.ACC_SUPER;
        nativeBinding.methods.stream().filter(m -> m.name.equals("<init>")).forEach(m -> m.access = Opcodes.ACC_PUBLIC);
        nativeBinding.nestHostClass = null;
        nativeBinding.innerClasses.clear();
        nativeCache.nestMembers = null;
        nativeCache.innerClasses.clear();
        ClassNode prefix = new ClassNode();
        prefix.version = Opcodes.V21; prefix.access = Opcodes.ACC_PUBLIC | Opcodes.ACC_SUPER;
        prefix.name = restoreOwner; prefix.superName = "java/lang/Object";
        prefix.fields.add(new org.objectweb.asm.tree.FieldNode(Opcodes.ACC_PUBLIC, "read", "I", null, null));
        prefix.fields.add(new org.objectweb.asm.tree.FieldNode(Opcodes.ACC_PUBLIC, "draw", "I", null, null));
        MethodNode constructor = new MethodNode(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        constructor.visitVarInsn(Opcodes.ALOAD, 0);
        constructor.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        constructor.visitInsn(Opcodes.RETURN); prefix.methods.add(constructor);
        MethodNode original = bytecode(restoreOwner).methods.stream().filter(m -> m.name.equals("close")).findFirst().orElseThrow();
        MethodNode close = new MethodNode(Opcodes.ACC_PUBLIC, "close", "()V", null, null);
        int binds = 0;
        java.util.Map<org.objectweb.asm.tree.LabelNode, org.objectweb.asm.tree.LabelNode> labels = new java.util.HashMap<>();
        for (var instruction : original.instructions) if (instruction instanceof org.objectweb.asm.tree.LabelNode label)
            labels.put(label, new org.objectweb.asm.tree.LabelNode());
        for (var instruction : original.instructions) {
            if (instruction.getOpcode() < 0) continue;
            var copy = instruction.clone(labels);
            if (copy instanceof MethodInsnNode call) {
                check(call.name.equals("_glBindFramebuffer") || call.name.equals("glBindFramebuffer"), "FBO restore prefix contains only its two binding calls");
                if (call.owner.startsWith("org/lwjgl/opengl/")) {
                    call.owner = "vorga/phazeclient/implement/cosmetics/CosmeticsPreviewCacheChecks";
                    call.name = "captureFramebufferBinding";
                }
                binds++;
            }
            close.instructions.add(copy);
            if (binds == 2) break;
        }
        check(binds == 2, "compiled restore retains separate READ/DRAW binding calls");
        close.visitInsn(Opcodes.RETURN); prefix.methods.add(close);
        var remapper = new org.objectweb.asm.commons.SimpleRemapper(java.util.Map.of(nativeGl, cache, nativeState, binding, restoreOwner, fixture));
        class Loader extends ClassLoader {
            Loader() { super(CosmeticsPreviewCacheChecks.class.getClassLoader()); }
            Class<?> define(ClassNode source) {
                var writer = new org.objectweb.asm.ClassWriter(org.objectweb.asm.ClassWriter.COMPUTE_FRAMES | org.objectweb.asm.ClassWriter.COMPUTE_MAXS);
                source.accept(new org.objectweb.asm.commons.ClassRemapper(writer, remapper));
                byte[] bytes = writer.toByteArray(); return defineClass(null, bytes, 0, bytes.length);
            }
        }
        Loader loader = new Loader(); Class<?> bindingType = loader.define(nativeBinding), cacheType = loader.define(nativeCache), fixtureType = loader.define(prefix);
        Object readCache = bindingType.getConstructor().newInstance(), drawCache = bindingType.getConstructor().newInstance();
        cacheType.getField("READ_FRAMEBUFFER").set(null, readCache); cacheType.getField("DRAW_FRAMEBUFFER").set(null, drawCache);
        Method bind = cacheType.getMethod("_glBindFramebuffer", int.class, int.class), restore = fixtureType.getMethod("close");
        Object saved = fixtureType.getConstructor().newInstance();
        fixtureType.getField("read").setInt(saved, 7); fixtureType.getField("draw").setInt(saved, 7);
        observedFramebuffer[0] = observedFramebuffer[1] = 0;
        for (int pass = 0; pass < 4; pass++) {
            bind.invoke(null, 36160, 7);
            bind.invoke(null, 36160, 13);
            try {
                check(observedFramebuffer[1] == 13, "repeated offscreen clear binds icon target rather than caller background");
                bind.invoke(null, 36160, 0); bind.invoke(null, 36160, 13);
                if (pass == 3) throw new IllegalStateException("raster failure");
            } catch (IllegalStateException expected) {
                check(expected.getMessage().equals("raster failure"), "fixture retains the original raster exception");
            } finally { restore.invoke(saved); }
            check(observedFramebuffer[0] == 7 && observedFramebuffer[1] == 7
                            && bindingType.getField("boundFramebuffer").getInt(readCache) == 7
                            && bindingType.getField("boundFramebuffer").getInt(drawCache) == 7,
                    "actual and cached caller FBOs are restored together, including exception cleanup");
            // Native render layers rebind the caller after the scope; this must not be skipped with a stale icon cache.
            bind.invoke(null, 36160, 7);
            check(observedFramebuffer[0] == 7 && observedFramebuffer[1] == 7, "native caller rebind remains coherent");
        }
        fixtureType.getField("read").setInt(saved, 5); fixtureType.getField("draw").setInt(saved, 9);
        bind.invoke(null, 36160, 13); restore.invoke(saved);
        check(observedFramebuffer[0] == 5 && observedFramebuffer[1] == 9
                        && bindingType.getField("boundFramebuffer").getInt(readCache) == 5
                        && bindingType.getField("boundFramebuffer").getInt(drawCache) == 9,
                "distinct caller READ/DRAW targets preserve their exact saved IDs in both native caches");
        bind.invoke(null, 36008, 13);
        check(observedFramebuffer[0] == 13 && observedFramebuffer[1] == 9, "following native READ bind changes only READ");
        bind.invoke(null, 36009, 13);
        check(observedFramebuffer[0] == 13 && observedFramebuffer[1] == 13, "following native DRAW bind changes only DRAW");
    }

    private static final int[] observedFramebuffer = new int[2];
    public static void captureFramebufferBinding(int target, int id) {
        if (target == 36160 || target == 36008) observedFramebuffer[0] = id;
        if (target == 36160 || target == 36009) observedFramebuffer[1] = id;
    }

    private static void itemSamplingPreservesNativeColorsWithoutChangingPreviewSampling() throws Exception {
        String targetName = "vorga/phazeclient/implement/cosmetics/CosmeticRenderTarget";
        ClassNode target = bytecode(targetName);
        MethodNode defaults = target.methods.stream().filter(m -> m.name.equals("<init>") && m.desc.equals("(II)V")).findFirst().orElseThrow();
        MethodInsnNode delegate = java.util.stream.StreamSupport.stream(defaults.instructions.spliterator(), false)
                .filter(n -> n instanceof MethodInsnNode call && call.owner.equals(targetName) && call.name.equals("<init>") && call.desc.equals("(III)V"))
                .map(n -> (MethodInsnNode)n).findFirst().orElseThrow();
        check(previousCode(delegate) instanceof org.objectweb.asm.tree.IntInsnNode constant && constant.operand == 9729,
                "default preview/thumbnail constructor retains native GL_LINEAR sampling");
        MethodNode explicit = target.methods.stream().filter(m -> m.name.equals("<init>") && m.desc.equals("(III)V")).findFirst().orElseThrow();
        var filters = java.util.stream.StreamSupport.stream(explicit.instructions.spliterator(), false)
                .filter(n -> n instanceof MethodInsnNode call && call.name.equals("setTexFilter") && call.desc.equals("(I)V"))
                .map(n -> (MethodInsnNode)n).toList();
        check(filters.size() == 1 && previousCode(filters.getFirst()) instanceof org.objectweb.asm.tree.VarInsnNode parameter
                        && parameter.getOpcode() == Opcodes.ILOAD && parameter.var == 3,
                "scoped target constructor forwards the caller's exact filter to its owned native framebuffer");
        MethodNode item = bytecode("vorga/phazeclient/implement/cosmetics/CosmeticItemIcon").methods.stream().filter(m -> m.name.equals("draw")).findFirst().orElseThrow();
        var itemTargets = java.util.stream.StreamSupport.stream(item.instructions.spliterator(), false)
                .filter(n -> n instanceof MethodInsnNode call && call.owner.equals(targetName) && call.name.equals("<init>"))
                .map(n -> (MethodInsnNode)n).toList();
        check(itemTargets.size() == 1 && itemTargets.getFirst().desc.equals("(III)V")
                        && previousCode(itemTargets.getFirst()) instanceof org.objectweb.asm.tree.IntInsnNode constant && constant.operand == 9728,
                "native item icon alone requests GL_NEAREST without bilinear color/edge interpolation");
        ClassNode thumbnail = bytecode("vorga/phazeclient/implement/cosmetics/CosmeticGuiElementRenderer$Thumbnail");
        var thumbnailTargets = thumbnail.methods.stream().flatMap(m -> java.util.stream.StreamSupport.stream(m.instructions.spliterator(), false))
                .filter(n -> n instanceof MethodInsnNode call && call.owner.equals(targetName) && call.name.equals("<init>"))
                .map(n -> (MethodInsnNode)n).toList();
        check(thumbnailTargets.size() == 1 && thumbnailTargets.getFirst().desc.equals("(II)V"),
                "player and cosmetic thumbnail targets keep the existing default sampling path");
    }

    private static org.objectweb.asm.tree.AbstractInsnNode previousCode(org.objectweb.asm.tree.AbstractInsnNode node) {
        do { node = node.getPrevious(); } while (node != null && node.getOpcode() < 0);
        return node;
    }

    private static ClassNode bytecode(String name) throws Exception {
        ClassNode node = new ClassNode();
        try (InputStream input = CosmeticsPreviewCacheChecks.class.getClassLoader().getResourceAsStream(name + ".class")) {
            if (input == null) throw new AssertionError("Missing bytecode: " + name);
            new ClassReader(input).accept(node, 0);
        }
        return node;
    }

    private static List<String> calls(ClassNode type, String name) {
        return calls(type.methods.stream().filter(m -> m.name.equals(name)).findFirst().orElseThrow());
    }

    private static List<String> calls(MethodNode method) {
        List<String> calls = new ArrayList<>();
        for (var instruction : method.instructions) if (instruction instanceof MethodInsnNode call) calls.add(call.name);
        return calls;
    }

    private static final class Target implements AutoCloseable {
        int closes;
        @Override public void close() { closes++; }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }
}
