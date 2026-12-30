package vorga.phazeclient.implement.features.modules.hud;

import net.minecraft.client.texture.NativeImage;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;

/** CPU guard for the legacy upload ownership flag that must retain the rolling atlas. */
public final class MinimapUploadChecks {
    private static int checks;
    public static void main(String[] args) throws Exception {
        ClassNode surface = read(MinimapSurface.class);
        int uploads = 0;
        for (MethodNode method : surface.methods) {
            if (!method.name.equals("uploadChanges")) continue;
            for (AbstractInsnNode instruction : method.instructions) {
                if (!(instruction instanceof MethodInsnNode call) || !call.owner.equals("net/minecraft/client/texture/NativeImage")
                        || !call.name.equals("upload")) continue;
                check(call.desc.equals("(IIIIIIIZ)V"), "dirty uploader uses the audited native rectangle API");
                AbstractInsnNode flag = call.getPrevious();
                while (flag.getOpcode() < 0) flag = flag.getPrevious();
                check(flag.getOpcode() == Opcodes.ICONST_0, "rectangle upload must never close the texture-owned atlas");
                uploads++;
            }
        }
        check(uploads == 1, "production dirty uploader submits native image rectangles");
        // Audit the native API itself, rather than assuming a boolean retained its source-version meaning.
        MethodNode nativeUpload = read(NativeImage.class).methods.stream()
                .filter(m -> m.name.equals("uploadInternal") && m.desc.equals("(IIIIIIIZ)V")).findFirst().orElseThrow();
        boolean closesOnFlag = false;
        for (AbstractInsnNode instruction : nativeUpload.instructions) {
            if (instruction instanceof VarInsnNode load && load.getOpcode() == Opcodes.ILOAD && load.var == 8) {
                for (AbstractInsnNode next = load.getNext(); next != null; next = next.getNext()) {
                    if (next instanceof MethodInsnNode call && call.owner.equals("net/minecraft/client/texture/NativeImage")
                            && call.name.equals("close")) { closesOnFlag = true; break; }
                }
            }
        }
        check(closesOnFlag, "native final upload flag controls image retirement");
        for (int generation = 0; generation < 3; generation++) {
            try (NativeImage image = new NativeImage(512, 512, false)) {
                image.fillRect(0, 0, 512, 512, 0xFF151821);
                for (int tick = 0; tick < 100; tick++) {
                    int x = (tick & 31) * 16, y = ((tick * 7) & 31) * 16;
                    int color = 0xFF123456 + tick + generation;
                    image.fillRect(x, y, 16, 16, color);
                    check(image.getColorArgb(x, y) == color && image.getColorArgb(x + 15, y + 15) == color,
                            "texture-owned native storage supports repeated tile updates across generations");
                }
            }
        }
        System.out.println("Minimap native upload ownership checks passed: " + checks + " (no GL context)");
    }
    private static ClassNode read(Class<?> type) throws Exception {
        ClassNode node = new ClassNode();
        try (var input = type.getResourceAsStream("/" + type.getName().replace('.', '/') + ".class")) {
            if (input == null) throw new AssertionError("Missing native bytecode " + type.getName());
            new ClassReader(input).accept(node, 0);
        }
        return node;
    }
    private static void check(boolean success, String message) {
        checks++;
        if (!success) throw new AssertionError(message);
    }
}
