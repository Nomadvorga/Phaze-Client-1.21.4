package vorga.phazeclient.api.system.hud;

import vorga.phazeclient.api.system.render.FramebufferDisposal;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.VertexFormats;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

public final class HudRenderSafetyChecks {
    private static int checks;
    private static final String HUD = "vorga/phazeclient/api/system/hud/";
    private static final String SHAPE = "vorga/phazeclient/api/system/shape/";
    private static final String RENDERER = "vorga/phazeclient/implement/hud/CustomHudRenderer";

    public static void main(String[] args) throws Exception {
        passModes();
        incompleteVertices();
        shaderBeforeBuilder();
        boundaries();
        buffers();
        emptyFramebufferDisposal();
        lifecycle();
        System.out.println("HUD render safety checks passed: " + checks);
    }

    private static void passModes() {
        HudRenderModes state = new HudRenderModes();
        check(!state.isBatchPass() && !state.isLogicOnlyPass(), "direct default");
        for (HudRenderModes.Mode mode : HudRenderModes.Mode.values()) {
            RuntimeException injected = new RuntimeException("injected " + mode);
            try {
                state.run(mode, () -> {
                    check(state.isBatchPass() == (mode == HudRenderModes.Mode.CAPTURE), "batch mode");
                    check(state.includesBlur() == (mode == HudRenderModes.Mode.CAPTURE), "capture contains static blur HUDs");
                    check(state.isLogicOnlyPass() == (mode == HudRenderModes.Mode.LOGIC), "logic-only mode");
                    throw injected;
                });
                throw new AssertionError("failure not propagated");
            } catch (RuntimeException e) {
                check(e == injected, "preserves render exception");
            }
            check(!state.isBatchPass() && !state.isLogicOnlyPass(), "failure restores direct mode");
        }
        state.run(HudRenderModes.Mode.CAPTURE, () -> {
            try { state.run(HudRenderModes.Mode.LOGIC, () -> { throw new IllegalArgumentException(); }); }
            catch (IllegalArgumentException ignored) {}
            check(state.isBatchPass() && state.includesBlur(), "nested failure restores parent capture");
        });
    }

    private static void shaderBeforeBuilder() throws Exception {
        MethodNode rectangle = method(read(SHAPE + "implement/Rectangle"), "render");
        check(calls(rectangle).stream().anyMatch(c -> c.owner.equals(SHAPE + "batched/BatchedRectangle") && c.name.equals("submit")),
                "rectangle uses the immutable GPU pipeline and owned rectangle batch");
        rectangleAllocationGuard();
        MethodNode blur = method(read(SHAPE + "implement/Blur"), "renderPreparedShape");
        check(index(blur, "resolvePreparedBlurState") < index(blur, "begin"), "blur source validated before vertices");
        check(calls(blur).stream().noneMatch(c -> c.name.equals("setShader")), "prepared GPU blur cannot abandon a builder on shader-null");
    }

    private static void rectangleAllocationGuard() throws Exception {
        ClassNode rectangles = read(SHAPE + "batched/BatchedRectangle");
        String argument = "L" + SHAPE + "ShapeProperties;";
        MethodNode submit = exact(rectangles, "submit", "(" + argument + "Z)V");
        for (String entry : List.of("submit", "submitPanel")) {
            MethodNode wrapper = exact(rectangles, entry, "(" + argument + ")V");
            List<MethodInsnNode> delegates = calls(wrapper);
            check(delegates.size() == 1 && delegates.getFirst().owner.equals(rectangles.name)
                            && delegates.getFirst().name.equals("submit") && delegates.getFirst().desc.equals(submit.desc),
                    entry + " delegates only to the guarded rectangle implementation");
        }
        check(returnsForMissingWindow(submit, true), "missing client returns before any owned buffer allocation");
        check(returnsForMissingWindow(submit, false), "missing window returns before any owned buffer allocation");
        MethodInsnNode rect = calls(submit).stream().filter(call -> call.owner.equals(SHAPE + "batched/GuiBatch")
                && call.name.equals("rect")).reduce((a, b) -> { throw new AssertionError("ambiguous rectangle allocation"); }).orElseThrow();
        check(index(submit, "getWindow") < submit.instructions.indexOf(rect), "window validated before native rectangle submission");
        MethodNode nativeRect = exact(read(rect.owner), rect.name, rect.desc);
        MethodNode reserve = exact(read(rect.owner), "reserve", "()J");
        check(calls(nativeRect).stream().anyMatch(call -> call.owner.equals(rect.owner)
                        && call.name.equals("reserve") && call.desc.equals(reserve.desc)),
                "native rectangle submission reaches the actual owned instance allocator");
        check(calls(reserve).stream().anyMatch(call -> call.owner.equals("org/lwjgl/system/MemoryUtil") && call.name.equals("nmemAlloc"))
                        && calls(reserve).stream().anyMatch(call -> call.owner.equals("org/lwjgl/system/MemoryUtil") && call.name.equals("nmemRealloc")),
                "guard oracle names the current owned allocation path");

        // Negative controls: a missing guard and submission before validation must fail.
        MethodNode missingGuard = copy(submit);
        for (AbstractInsnNode instruction : missingGuard.instructions) {
            if (instruction.getOpcode() == Opcodes.RETURN) {
                missingGuard.instructions.set(instruction, new InsnNode(Opcodes.NOP));
                break;
            }
        }
        check(!returnsForMissingWindow(missingGuard, true) && !returnsForMissingWindow(missingGuard, false),
                "removing the invalid-window early return is detected");
        MethodNode prematureAllocation = copy(submit);
        InsnList allocation = new InsnList();
        allocation.add(new InsnNode(Opcodes.LCONST_1));
        allocation.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "org/lwjgl/system/MemoryUtil", "nmemAlloc", "(J)J", false));
        allocation.add(new InsnNode(Opcodes.POP2));
        prematureAllocation.instructions.insert(allocation);
        check(!returnsForMissingWindow(prematureAllocation, true) && !returnsForMissingWindow(prematureAllocation, false),
                "owned submission moved ahead of validation is detected");
    }

    /** Evaluate only the null-guard prefix; any unrelated call before returning is unsafe. */
    private static boolean returnsForMissingWindow(MethodNode method, boolean missingClient) {
        Object client = missingClient ? null : new Object();
        Object[] locals = new Object[method.maxLocals];
        List<Object> stack = new ArrayList<>();
        AbstractInsnNode instruction = method.instructions.getFirst();
        for (int steps = 0; instruction != null && steps < method.instructions.size(); steps++) {
            int opcode = instruction.getOpcode();
            if (instruction instanceof MethodInsnNode call) {
                if (call.owner.equals("net/minecraft/client/MinecraftClient") && call.name.equals("getInstance")
                        && call.desc.equals("()Lnet/minecraft/client/MinecraftClient;")) stack.add(client);
                else if (call.owner.equals("net/minecraft/client/MinecraftClient") && call.name.equals("getWindow")
                        && call.desc.equals("()Lnet/minecraft/client/util/Window;")) {
                    if (stack.isEmpty() || stack.removeLast() == null) return false;
                    stack.add(null);
                } else return false;
            } else if (instruction instanceof VarInsnNode variable) {
                if (opcode == Opcodes.ALOAD) stack.add(locals[variable.var]);
                else if (opcode == Opcodes.ASTORE && !stack.isEmpty()) locals[variable.var] = stack.removeLast();
                else return false;
            } else if (instruction instanceof JumpInsnNode jump) {
                if ((opcode != Opcodes.IFNULL && opcode != Opcodes.IFNONNULL) || stack.isEmpty()) return false;
                boolean isNull = stack.removeLast() == null;
                if (opcode == Opcodes.IFNULL ? isNull : !isNull) {
                    instruction = jump.label;
                    continue;
                }
            } else if (opcode == Opcodes.RETURN) return true;
            else if (opcode >= 0 && opcode != Opcodes.NOP) return false;
            instruction = instruction.getNext();
        }
        return false;
    }

    private static MethodNode copy(MethodNode original) {
        MethodNode copy = new MethodNode();
        original.accept(copy);
        return copy;
    }

    private static MethodNode exact(ClassNode owner, String name, String descriptor) {
        return owner.methods.stream().filter(method -> method.name.equals(name) && method.desc.equals(descriptor))
                .reduce((a, b) -> { throw new AssertionError("duplicate method " + owner.name + "." + name + descriptor); })
                .orElseThrow(() -> new AssertionError("Missing method " + owner.name + "." + name + descriptor));
    }

    private static void boundaries() throws Exception {
        ClassNode mixin = read("vorga/phazeclient/mixins/InGameHudMixin");
        check(calls(method(mixin, "renderCustomHudFallback")).stream().anyMatch(c -> c.owner.equals(RENDERER) && c.name.equals("renderFrame")),
                "vanilla TAIL hook delegates to the HUD frame");
        ClassNode renderer = read(RENDERER);
        MethodNode fallback = method(renderer, "renderFrame");
        check(index(fallback, "draw") < index(fallback, "capture"), "flush vanilla before HUD state boundary");
        check(hasFinally(fallback), "fallback always unwinds state and cached blur flags");
        check(calls(fallback).stream().anyMatch(c -> c.name.equals("endCachedFrame")), "cached blur frame ends even on render failure");
        check(Stream.of(mixin, renderer).flatMap(c -> c.fields.stream()).noneMatch(f -> List.of("inBatchPass", "inGradientPass", "batchIncludesBlur", "inLogicOnlyPass").contains(f.name)), "no unscoped global pass booleans");
        MethodNode state = method(read(HUD + "Render2DState"), "join");
        check(calls(state).stream().noneMatch(c -> c.name.startsWith("glGet")), "joining a managed pass never queries GL");
        for (String name : List.of(SHAPE + "implement/Rectangle", SHAPE + "batched/BatchedRectangle")) {
            check(read(name).methods.stream().flatMap(m -> calls(m).stream()).noneMatch(c -> c.name.startsWith("glGet")), "rectangles never directly query GL per primitive");
        }
        MethodNode copy = method(read(SHAPE + "implement/Blur"), "blitFramebuffer");
        check(hasFinally(copy), "native copy restores bindings and scissor even on failure");
        check(calls(copy).stream().filter(c -> c.name.equals("_glBindFramebuffer")).count() == 2,
                "copy binds separate explicit READ and DRAW attachments");
        check(calls(copy).stream().anyMatch(c -> c.name.equals("glBlitFramebuffer")),
                "native framebuffer copy submits the requested source and destination rectangle");
        check(index(copy,"capture") < index(copy,"_glBindFramebuffer")
                        && index(copy,"disableScissor") < index(copy,"glBlitFramebuffer"),
                "copy snapshots before mutations and controls scissor explicitly");
    }

    private static void incompleteVertices() {
        for (boolean batch : new boolean[]{false, true}) {
            BufferBuilder broken = batch ? Render2DBuffers.beginBatch(VertexFormats.POSITION_COLOR)
                    : Render2DBuffers.begin(VertexFormats.POSITION_COLOR);
            broken.vertex(-123, -456, -789);
            if (batch) Render2DBuffers.discardBatch(); else Render2DBuffers.discardImmediate();
            BufferBuilder clean = batch ? Render2DBuffers.beginBatch(VertexFormats.POSITION)
                    : Render2DBuffers.begin(VertexFormats.POSITION);
            clean.vertex(21, 22, 0); clean.vertex(21, 23, 0); clean.vertex(24, 23, 0); clean.vertex(24, 22, 0);
            try (BuiltBuffer built = clean.end()) {
                check(built.getDrawParameters().vertexCount() == 4, "new draw has only its own vertices");
                check(built.getBuffer().getFloat(0) == 21, "discard rewinds incomplete, un-ended allocator bytes");
            }
        }
        Render2DBuffers.cleanup();
        Render2DBuffers.cleanup();
    }

    private static void buffers() throws Exception {
        for (String name : List.of("HudBuffer", "BatchedHudBuffer")) {
            MethodNode open = method(read(HUD + name), "openCapture");
            check(hasFinally(open) || !open.tryCatchBlocks.isEmpty(), "capture allocation/clear failure closes scope");
            String firstMutation = name.equals("BatchedHudBuffer") ? "ensureFramebufferInternal" : "clear";
            check(index(open, "capture") < index(open, firstMutation) && index(open, firstMutation) < Integer.MAX_VALUE,
                    "capture snapshots before clear/resize modifies GL");
            check(calls(method(read(HUD + name), "endCapture")).stream().anyMatch(c -> c.name.equals("commit")), "legacy endCapture publishes explicitly");
        }
        MethodNode close = method(read(HUD + "HudCapture"), "close");
        check(restoresAfterFlushFailure(close), "capture close restores redirects even on flush failure");
        MethodNode unhandledFlush = copy(close);
        unhandledFlush.tryCatchBlocks.clear();
        check(!restoresAfterFlushFailure(unhandledFlush), "removing capture failure handlers is detected");
        MethodNode missingRestore = copy(close);
        missingRestore.instructions.remove(calls(missingRestore).stream()
                .filter(call -> call.name.equals("restoreCaptureTarget")).findFirst().orElseThrow());
        check(!restoresAfterFlushFailure(missingRestore), "removing capture target restoration is detected");
        MethodNode missingState = copy(close);
        missingState.instructions.remove(calls(missingState).stream()
                .filter(call -> call.owner.equals(HUD + "Render2DState") && call.name.equals("close")).findFirst().orElseThrow());
        check(!restoresAfterFlushFailure(missingState), "removing physical render state restoration is detected");
        MethodNode missingActive = copy(close);
        for (AbstractInsnNode instruction : missingActive.instructions) {
            if (instruction instanceof FieldInsnNode field && field.getOpcode() == Opcodes.PUTSTATIC
                    && field.owner.equals(HUD + "HudCapture") && field.name.equals("active")) {
                missingActive.instructions.remove(instruction);
                break;
            }
        }
        check(!restoresAfterFlushFailure(missingActive), "removing active capture restoration is detected");
        check(calls(close).stream().anyMatch(c -> c.name.equals("discardPending")), "abort drops partial rectangle batch");
        check(calls(close).stream().anyMatch(c -> c.name.equals("restoreRenderTargetFbHeight")), "capture restores parent raw framebuffer height");
        MethodNode blit = method(read(HUD + "HudBlit"), "draw");
        check(hasFinally(blit), "blit owns GPU/buffer cleanup");
        check(calls(blit).stream().noneMatch(c -> c.name.equals("getFramebuffer")), "blit respects currently bound Exordium/framebuffer target");
    }

    private static void emptyFramebufferDisposal() {
        int[] deletions = {0};
        FramebufferDisposal.delete(null);
        net.minecraft.client.gl.Framebuffer empty = new net.minecraft.client.gl.Framebuffer(false) {
            @Override public void delete() { deletions[0]++; }
        };
        FramebufferDisposal.delete(empty);
        check(deletions[0] == 1, "empty native disposal delegates exactly once without a GL context");
    }

    private static void lifecycle() throws Exception {
        ClassNode lifecycle = read(HUD + "HudRenderLifecycle");
        MethodNode cleanup = method(lifecycle, "cleanup");
        check(calls(cleanup).stream().anyMatch(c -> c.owner.equals("vorga/phazeclient/core/ReloadSteps")
                        && c.name.equals("run")), "HUD cleanup uses the tested reload failure policy");
        for (String owner : List.of(HUD + "HudBuffer", HUD + "BatchedHudBuffer", HUD + "HudRoundedContour",
                SHAPE + "implement/Blur", SHAPE + "batched/BatchedRectangle", HUD + "Render2DBuffers")) {
            check(referencesOwner(lifecycle, cleanup, owner), "unified lifecycle includes " + owner);
        }
    }

    private static boolean referencesOwner(ClassNode lifecycle, MethodNode method, String owner) {
        if (calls(method).stream().anyMatch(c -> c.owner.equals(owner))) return true;
        for (AbstractInsnNode instruction : method.instructions) {
            if (instruction instanceof InvokeDynamicInsnNode dynamic) {
                for (Object argument : dynamic.bsmArgs) {
                    if (!(argument instanceof org.objectweb.asm.Handle handle)) continue;
                    if (handle.getOwner().equals(owner)) return true;
                    if (handle.getOwner().equals(lifecycle.name) && handle.getName().startsWith("lambda$")
                            && referencesOwner(lifecycle, method(lifecycle, handle.getName()), owner)) return true;
                }
            }
        }
        return false;
    }

    private static boolean hasFinally(MethodNode m) {
        return m.tryCatchBlocks.stream().anyMatch(t -> t.type == null || "java/lang/Throwable".equals(t.type));
    }
    private static boolean restoresAfterFlushFailure(MethodNode close) {
        int restore = index(close, "restoreCaptureTarget");
        int height = index(close, "restoreRenderTargetFbHeight");
        int active = -1;
        for (AbstractInsnNode instruction : close.instructions) {
            if (instruction instanceof FieldInsnNode field && field.getOpcode() == Opcodes.PUTSTATIC
                    && field.owner.equals(HUD + "HudCapture") && field.name.equals("active")
                    && instruction.getPrevious() instanceof FieldInsnNode parent && parent.name.equals("parent")
                    && parent.owner.equals(field.owner)) active = close.instructions.indexOf(instruction);
        }
        MethodInsnNode stateClose = calls(close).stream().filter(call -> call.owner.equals(HUD + "Render2DState")
                && call.name.equals("close") && call.desc.equals("()V")).findFirst().orElse(null);
        int physical = stateClose == null ? -1 : close.instructions.indexOf(stateClose);
        int rethrow = index(close, "rethrow");
        if (restore == Integer.MAX_VALUE || height <= restore || active <= height
                || physical <= active || rethrow == Integer.MAX_VALUE || physical >= rethrow) return false;
        List<Integer> restoration = List.of(restore, height, active, physical);
        for (String operation : List.of("flushIfBatching", "flushNativeQueues", "releaseNativeQueues")) {
            int call = index(close, operation);
            if (call == Integer.MAX_VALUE || call >= restore) return false;
            for (String failure : List.of("java/lang/RuntimeException", "java/lang/Error")) {
                boolean handled = false;
                for (TryCatchBlockNode handler : close.tryCatchBlocks) {
                    if (!failure.equals(handler.type) || close.instructions.indexOf(handler.start) > call
                            || close.instructions.indexOf(handler.end) <= call) continue;
                    AbstractInsnNode instruction = handler.handler;
                    int restored = 0;
                    for (int steps = 0; instruction != null && steps < close.instructions.size(); steps++) {
                        if (instruction == close.instructions.get(restoration.get(restored)) && ++restored == restoration.size()) {
                            handled = true;
                            break;
                        }
                        int opcode = instruction.getOpcode();
                        if (opcode == Opcodes.ATHROW || opcode >= Opcodes.IRETURN && opcode <= Opcodes.RETURN) break;
                        if (instruction instanceof JumpInsnNode jump) {
                            if (opcode != Opcodes.GOTO) break;
                            instruction = jump.label;
                        } else instruction = instruction.getNext();
                    }
                }
                if (!handled) return false;
            }
        }
        return true;
    }
    private static int index(MethodNode m, String name) {
        return calls(m).stream().filter(c -> c.name.equals(name)).mapToInt(m.instructions::indexOf).min().orElse(Integer.MAX_VALUE);
    }
    private static List<MethodInsnNode> calls(MethodNode m) {
        List<MethodInsnNode> calls = new ArrayList<>();
        for (AbstractInsnNode i : m.instructions) if (i instanceof MethodInsnNode call) calls.add(call);
        return calls;
    }
    private static MethodNode method(ClassNode c, String name) {
        return c.methods.stream().filter(m -> m.name.equals(name) && (!(name.equals("close") || name.equals("endCapture")) || m.desc.equals("()V"))).findFirst().orElseThrow();
    }
    private static ClassNode read(String name) throws Exception {
        try (InputStream in = HudRenderSafetyChecks.class.getClassLoader().getResourceAsStream(name + ".class")) {
            if (in == null) throw new AssertionError("Missing class " + name);
            ClassNode c = new ClassNode();
            new ClassReader(in).accept(c, 0);
            return c;
        }
    }
    private static void check(boolean success, String message) {
        checks++;
        if (!success) throw new AssertionError(message);
    }
}
