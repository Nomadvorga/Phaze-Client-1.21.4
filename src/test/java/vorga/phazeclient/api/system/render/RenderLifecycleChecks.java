package vorga.phazeclient.api.system.render;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.InputStream;
import java.util.HashSet;
import java.util.Set;

public final class RenderLifecycleChecks {
    private static final String ROOT = "vorga/phazeclient/";
    private static int checks;

    public static void main(String[] args) throws Exception {
        ClassNode snapshots = read(ROOT + "api/system/snapshot/CardSnapshotCache");
        MethodNode begin = method(snapshots, "beginCapture", "(Lvorga/phazeclient/api/system/snapshot/CardSnapshotCache$Snapshot;FF)V");
        check(calls(begin, "endCapture", "(Z)V"), "begin failure rolls capture back");
        check(begin.tryCatchBlocks.stream().anyMatch(t -> "java/lang/Error".equals(t.type)), "begin rolls back Errors as well as exceptions");
        MethodNode end = method(snapshots, "endCapture", "(Z)V");
        check(end.tryCatchBlocks.stream().anyMatch(t -> t.type == null), "end capture has unconditional finally restoration");
        check(calls(end, "restoreCaptureState", null), "native snapshots restore their shared state scope");
        MethodNode restore = method(snapshots, "restoreCaptureState", "(Lvorga/phazeclient/api/system/snapshot/CardSnapshotCache$CaptureState;)V");
        check(calls(restore, "close", "()V") && restore.tryCatchBlocks.stream().anyMatch(t -> t.type == null), "snapshots restore GUI target size even on failure");
        MethodNode stateClose = method(read(ROOT + "api/system/hud/Render2DState"), "close", "()V");
        for (String call : new String[]{"_glBindFramebuffer", "viewport", "setProjectionMatrix", "enableScissor", "disableScissor", "setShader", "setShaderTexture", "blendFuncSeparate", "depthMask"}) {
            check(calls(stateClose, call, null), "native capture restoration includes " + call);
        }
        ClassNode capture = read(ROOT + "api/system/hud/HudCapture");
        MethodNode captureClose = method(capture, "close", "()V");
        hudFailureRestoration(captureClose);
        check(calls(captureClose, "discardPending", "()V"), "failed or aborted captures discard pending geometry");
        check(calls(method(capture, "abortThrough", "(Lvorga/phazeclient/api/system/hud/HudCapture;)V"), "addSuppressed", null), "nested capture cleanup preserves rendering failures");
        check(calls(method(snapshots, "clearAll", "()V"), "endCapture", "(Z)V"), "cache disposal aborts active capture first");
        ClassNode allocationState = read(ROOT + "api/system/snapshot/CardSnapshotCache$FramebufferState");
        check(calls(method(allocationState, "close", "()V"), "_glBindFramebuffer", null) && calls(method(allocationState, "close", "()V"), "viewport", null), "native snapshot allocation restores caller framebuffers and viewport");
        MethodNode upload = read("net/minecraft/client/gl/VertexBuffer").methods.stream().filter(m -> m.name.equals("upload")).findFirst().orElseThrow();
        check(calls(upload, "getSortedBuffer", null) && calls(upload, "uploadIndexBuffer", null), "native GPU draws upload sorted translucent indices");
        ClassNode overlays = read(ROOT + "api/system/render/WorldOverlayRenderer");
        MethodNode clear = method(overlays, "clear", "()V");
        check(calls(clear, "close", "()V"), "world cache closes native allocators");
        check(clear.tryCatchBlocks.stream().anyMatch(t -> t.type == null), "world allocator release is exception safe");

        ClassNode client = read(ROOT + "core/client/ClientMain");
        check(client.methods.stream().noneMatch(m -> calls(m, "saveCurrentConfig", null)), "client resource lifecycle does not duplicate config saves");
        ClassNode resources = read(ROOT + "core/client/ClientRenderResources");
        String clientArg = "(Lnet/minecraft/client/MinecraftClient;)V";
        ClassNode main = read(ROOT + "core/Main");
        String mainArg = "(L" + main.name + ";)V";
        var entry = targets(client, method(client, "onInitializeClient", "()V"));
        var initialized = targets(client, method(client, "initialize", mainArg));
        check(entry.contains(main.name + ".initializeClient") && entry.contains(client.name + ".initialize")
                        && initialized.contains(main.name + ".registerClientCleanup") && initialized.contains(client.name + ".closeResources"),
                "client initialization gives the owner its cleanup before starting client services");
        var clientStart = targets(main, method(main, "initializeClient", "(Ljava/lang/Runnable;)V"));
        var stop = targets(main, method(main, "saveAndStop", "(Ljava/lang/Runnable;)V"));
        check(clientStart.contains(ROOT + "core/ClientLifetime.startClient")
                        && clientStart.contains(ROOT + "core/ClientLifetime.onClose")
                        && stop.contains(ROOT + "core/ShutdownSteps.stop"),
                "client disposal shares the core rollback and once-only profile barrier");
        var stopping = targets(client, method(client, "closeResources", "(L" + ROOT + "api/feature/module/ModuleProvider;)V"));
        check(stopping.contains(resources.name + ".close") && stopping.contains(ROOT + "core/ShutdownSteps.run")
                        && stopping.contains(ROOT + "implement/update/UpdateService.stop")
                        && stopping.contains(ROOT + "implement/features/modules/packs/PackPreviewRenderer.shutdown"),
                "client shutdown closes graphics, preview workers and update service independently");
        check(initialized.contains(resources.name + ".disconnect"),
                "world resources are released on disconnect even if no further world frame is drawn");
        for (var mapping : java.util.Map.of("disconnect", "DISCONNECT", "clear", "RELOAD", "close", "STOP").entrySet()) {
            MethodNode callback = method(resources, mapping.getKey(), clientArg);
            check(calls(callback, "schedule", null) && java.util.Arrays.stream(callback.instructions.toArray())
                    .anyMatch(i -> i instanceof FieldInsnNode field && field.owner.equals(resources.name + "$Event")
                            && field.name.equals(mapping.getValue())), mapping.getKey() + " schedules " + mapping.getValue());
        }
        var schedule = targets(resources, method(resources, "schedule",
                "(Lnet/minecraft/client/MinecraftClient;L" + resources.name + "$Event;)V"));
        check(schedule.contains("net/minecraft/client/MinecraftClient.execute") && schedule.contains(resources.name + ".release"),
                "GPU lifecycle is scheduled on client thread");
        var clearing = targets(resources, method(resources, "<clinit>", "()V"));
        check(clearing.contains(ROOT + "base/util/SkinAvatarService.release"), "resource resets retire the chat atlas");
        check(clearing.contains(ROOT + "implement/features/modules/hud/MinimapHud.releaseResources"), "resource resets drop map caches");
        check(clearing.contains(ROOT + "implement/cosmetics/CosmeticsRenderer.releaseRenderBuffers"), "one owner closes cosmetic meshes");
        check(clearing.contains(ROOT + "implement/features/modules/hud/MinimapHud.deactivate")
                && clearing.contains(ROOT + "implement/cosmetics/CosmeticsRenderer.releaseWorld")
                && clearing.contains(ROOT + "implement/hud/CustomHudRenderer.releaseWorld")
                && clearing.contains(ROOT + "api/system/hud/HudRenderLifecycle.releaseWorld"),
                "world owners have explicit release callbacks");
        check(clearing.contains(ROOT + "implement/features/modules/hud/PackDisplayHud.releaseIcon"),
                "shutdown releases the owned icon and retires asynchronous loads");
        ClassNode avatars = read(ROOT + "base/util/SkinAvatarService");
        var release = method(avatars, "release", "(Lnet/minecraft/client/MinecraftClient;Z)V");
        var stopDownloads = targets(avatars, method(avatars, "stopDownloads", "()V"));
        check(calls(release, "retire", "()V") && calls(release, "destroyTexture", null) && calls(release, "stopDownloads", "()V")
                        && stopDownloads.contains(ROOT + "base/util/WorkerShutdown.stop")
                        && stopDownloads.contains(avatars.name + "$AtlasCache.retire"),
                "atlas release retires requests, unregisters the GPU texture and stops workers at shutdown");
        ClassNode rpc = read(ROOT + "api/system/discord/DiscordManager");
        check(rpc.fields.stream().anyMatch(f -> f.name.equals("running") && (f.access & Opcodes.ACC_VOLATILE) != 0), "RPC shutdown flag is visible to its worker");
        check(calls(method(rpc, "init", "()V"), "setDaemon", "(Z)V"), "RPC worker cannot keep the process alive");
        check(calls(method(rpc, "stopRPC", "()V"), "interrupt", "()V"), "RPC shutdown wakes the sleeping worker");
        System.out.println("Render lifecycle checks PASSED (" + checks + " contracts; no GL context)");
    }

    // Include nested lambda bodies and method references, keeping unrelated methods out of each check.
    private static Set<String> targets(ClassNode owner, MethodNode entry) {
        var found = new HashSet<String>();
        visitTargets(owner, entry, found, new HashSet<>());
        return found;
    }

    private static void visitTargets(ClassNode owner, MethodNode entry, Set<String> found, Set<MethodNode> seen) {
        if (!seen.add(entry)) return;
        for (var instruction : entry.instructions) {
            if (instruction instanceof MethodInsnNode call) found.add(call.owner + "." + call.name);
            if (instruction instanceof InvokeDynamicInsnNode dynamic) {
                for (Object argument : dynamic.bsmArgs) {
                    if (!(argument instanceof Handle handle)) continue;
                    found.add(handle.getOwner() + "." + handle.getName());
                    if (handle.getOwner().equals(owner.name)) {
                        visitTargets(owner, method(owner, handle.getName(), handle.getDesc()), found, seen);
                    }
                }
            }
        }
    }

    private static void hudFailureRestoration(MethodNode close) {
        check(restoresHudParent(close), "failed HUD flush still restores its parent");
        MethodNode missingHandlers = copy(close);
        missingHandlers.tryCatchBlocks.clear();
        check(!restoresHudParent(missingHandlers), "missing flush failure handlers are rejected");
        MethodNode bypassCleanup = copy(close);
        bypassCleanup.instructions.insert(bypassCleanup.tryCatchBlocks.getFirst().handler, new org.objectweb.asm.tree.InsnNode(Opcodes.ATHROW));
        check(!restoresHudParent(bypassCleanup), "rethrowing before parent restoration is rejected");
        for (String operation : java.util.List.of("restoreCaptureTarget", "restoreRenderTargetFbHeight", "close", "rethrow")) {
            MethodNode missing = copy(close);
            MethodInsnNode call = cleanupCall(missing, operation);
            // Keep the call's operands balanced; only the required action is removed.
            missing.instructions.set(call, new org.objectweb.asm.tree.InsnNode(operation.equals("restoreCaptureTarget") ? Opcodes.POP2 : Opcodes.POP));
            check(!restoresHudParent(missing), "missing " + operation + " restoration is rejected");
        }
        MethodNode missingParent = copy(close);
        for (var instruction : missingParent.instructions) {
            if (instruction instanceof FieldInsnNode field && field.getOpcode() == Opcodes.PUTSTATIC
                    && field.owner.equals(ROOT + "api/system/hud/HudCapture") && field.name.equals("active")) {
                missingParent.instructions.set(field, new org.objectweb.asm.tree.InsnNode(Opcodes.POP));
                break;
            }
        }
        check(!restoresHudParent(missingParent), "missing active-parent restoration is rejected");
    }

    private static MethodNode copy(MethodNode original) {
        MethodNode copy = new MethodNode();
        original.accept(copy);
        return copy;
    }

    private static org.objectweb.asm.tree.AbstractInsnNode previousCode(org.objectweb.asm.tree.AbstractInsnNode instruction) {
        if (instruction == null) return null;
        do { instruction = instruction.getPrevious(); } while (instruction != null && instruction.getOpcode() < 0);
        return instruction;
    }

    private static MethodInsnNode exactCall(MethodNode method, String owner, String name, String descriptor) {
        MethodInsnNode found = null;
        for (var instruction : method.instructions) if (instruction instanceof MethodInsnNode call
                && call.owner.equals(owner) && call.name.equals(name) && call.desc.equals(descriptor)) {
            if (found != null) return null;
            found = call;
        }
        return found;
    }

    private static MethodInsnNode cleanupCall(MethodNode method, String operation) {
        String hud = ROOT + "api/system/hud/";
        return switch (operation) {
            case "restoreCaptureTarget" -> exactCall(method, hud + "HudBuffer", operation, "(ILnet/minecraft/client/gl/Framebuffer;)V");
            case "restoreRenderTargetFbHeight" -> exactCall(method, ROOT + "api/system/shape/batched/BatchedRectangle", operation, "(F)V");
            case "close" -> exactCall(method, hud + "Render2DState", operation, "()V");
            case "rethrow" -> exactCall(method, hud + "HudCapture", operation, "(Ljava/lang/Throwable;)V");
            default -> throw new AssertionError(operation);
        };
    }

    private static boolean savedField(org.objectweb.asm.tree.AbstractInsnNode instruction, String name, String descriptor) {
        return instruction instanceof FieldInsnNode field && field.getOpcode() == Opcodes.GETFIELD
                && field.owner.equals(ROOT + "api/system/hud/HudCapture") && field.name.equals(name) && field.desc.equals(descriptor)
                && previousCode(field) instanceof org.objectweb.asm.tree.VarInsnNode self && self.getOpcode() == Opcodes.ALOAD && self.var == 0;
    }

    private static boolean restoresHudParent(MethodNode close) {
        String hud = ROOT + "api/system/hud/";
        MethodInsnNode target = cleanupCall(close, "restoreCaptureTarget"), height = cleanupCall(close, "restoreRenderTargetFbHeight"),
                physical = cleanupCall(close, "close"), rethrow = cleanupCall(close, "rethrow");
        if (target == null || height == null || physical == null || rethrow == null) return false;
        var framebuffer = previousCode(target);
        if (!savedField(framebuffer, "previousFramebuffer", "Lnet/minecraft/client/gl/Framebuffer;")
                || !savedField(previousCode(previousCode(framebuffer)), "previousTarget", "I")
                || !savedField(previousCode(height), "previousHeight", "F")
                || !savedField(previousCode(physical), "state", "L" + hud + "Render2DState;")) return false;
        FieldInsnNode active = null;
        for (var instruction : close.instructions) if (instruction instanceof FieldInsnNode field
                && field.getOpcode() == Opcodes.PUTSTATIC && field.owner.equals(hud + "HudCapture")
                && field.name.equals("active") && field.desc.equals("L" + hud + "HudCapture;")) {
            if (active != null || !savedField(previousCode(field), "parent", field.desc)) return false;
            active = field;
        }
        if (active == null) return false;
        var restoration = java.util.List.of(target, height, active, physical);
        int previous = -1;
        for (var instruction : restoration) {
            int index = close.instructions.indexOf(instruction);
            if (index <= previous) return false;
            previous = index;
        }
        if (close.instructions.indexOf(rethrow) <= previous) return false;
        for (String operation : java.util.List.of("flushIfBatching", "flushNativeQueues", "discardPending", "releaseNativeQueues")) {
            String owner = operation.equals("flushIfBatching") || operation.equals("discardPending")
                    ? ROOT + "api/system/shape/batched/BatchedRectangle" : hud + "HudCapture";
            MethodInsnNode call = exactCall(close, owner, operation, "()V");
            if (call == null) return false;
            int index = close.instructions.indexOf(call);
            if (index >= close.instructions.indexOf(target)) return false;
            for (String failure : java.util.List.of("java/lang/RuntimeException", "java/lang/Error")) {
                boolean handled = false;
                for (var handler : close.tryCatchBlocks) {
                    if (!(failure.equals(handler.type) || handler.type == null || "java/lang/Throwable".equals(handler.type))
                            || close.instructions.indexOf(handler.start) > index || close.instructions.indexOf(handler.end) <= index) continue;
                    var instruction = (org.objectweb.asm.tree.AbstractInsnNode) handler.handler;
                    int restored = 0;
                    for (int steps = 0; instruction != null && steps < close.instructions.size(); steps++) {
                        if (instruction == restoration.get(restored) && ++restored == restoration.size()) { handled = true; break; }
                        int opcode = instruction.getOpcode();
                        if (opcode == Opcodes.ATHROW || opcode >= Opcodes.IRETURN && opcode <= Opcodes.RETURN) break;
                        if (instruction instanceof org.objectweb.asm.tree.JumpInsnNode jump) {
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

    private static boolean writes(MethodNode method, String owner, String name) {
        for (var instruction : method.instructions) {
            if (instruction instanceof FieldInsnNode field && field.getOpcode() == Opcodes.PUTSTATIC
                    && field.owner.equals(owner) && field.name.equals(name)) return true;
        }
        return false;
    }

    private static boolean calls(MethodNode method, String name, String desc) {
        for (var instruction : method.instructions) {
            if (instruction instanceof MethodInsnNode call && call.name.equals(name)
                    && (desc == null || call.desc.equals(desc))) return true;
        }
        return false;
    }

    private static MethodNode method(ClassNode type, String name, String desc) {
        return type.methods.stream().filter(m -> m.name.equals(name) && m.desc.equals(desc)).findFirst()
                .orElseThrow(() -> new AssertionError("Missing method " + type.name + "." + name + desc));
    }

    private static ClassNode read(String name) throws Exception {
        try (InputStream input = RenderLifecycleChecks.class.getResourceAsStream("/" + name + ".class")) {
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
