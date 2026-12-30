package vorga.phazeclient.test;

import net.fabricmc.accesswidener.AccessWidener;
import net.fabricmc.accesswidener.AccessWidenerReader;
import net.fabricmc.accesswidener.AccessWidenerClassVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Keep the native implementations public for Exordium's intermediary interface dispatch. */
public final class ExordiumAccessContractChecks {
    private static int checks;
    private static final List<Contract> CONTRACTS = List.of(
            new Contract("net/minecraft/client/gui/hud/ChatHud", "isChatHidden", "()Z"),
            new Contract("net/minecraft/client/gui/hud/InGameHud", "renderMountHealth",
                    "(Lnet/minecraft/client/gui/DrawContext;)V"));

    public static void main(String[] args) throws Exception {
        Path resource = args.length == 0 ? Path.of("src/main/resources/phaze.accesswidener") : Path.of(args[0]);
        String widener = Files.readString(resource);
        verify(widener);
        var access = new AccessWidener();
        new AccessWidenerReader(access).read(widener.getBytes(java.nio.charset.StandardCharsets.UTF_8), "named");
        for (Contract contract : CONTRACTS) {
            ClassNode nativeClass = new ClassNode();
            byte[] nativeBytes;
            try (var input = ExordiumAccessContractChecks.class.getClassLoader()
                    .getResourceAsStream(contract.owner + ".class")) {
                require(input != null, "actual native class resource exists: " + contract.owner);
                nativeBytes = input.readAllBytes();
                new ClassReader(nativeBytes).accept(nativeClass, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            }
            var methods = nativeClass.methods.stream().filter(method -> method.name.equals(contract.name)
                    && method.desc.equals(contract.descriptor)).toList();
            require(methods.size() == 1, "exact native implementation exists: " + contract);
            var method = methods.getFirst();
            require((method.access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_STATIC)) == 0
                    && method.instructions.size() > 0, "interface contract delegates to a concrete native instance body");
            var writer = new ClassWriter(0);
            new ClassReader(nativeBytes).accept(AccessWidenerClassVisitor.createClassVisitor(
                    Opcodes.ASM9, writer, access), 0);
            ClassNode widened = new ClassNode();
            new ClassReader(writer.toByteArray()).accept(widened, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            var actual = widened.methods.stream().filter(m -> m.name.equals(contract.name)
                    && m.desc.equals(contract.descriptor)).findFirst().orElseThrow();
            require((actual.access & Opcodes.ACC_PUBLIC) != 0
                    && (actual.access & (Opcodes.ACC_PRIVATE | Opcodes.ACC_PROTECTED
                    | Opcodes.ACC_ABSTRACT | Opcodes.ACC_STATIC)) == 0,
                    "actual Fabric AW transform creates a public native instance implementation");
            require(nativeClass.methods.size() == widened.methods.size()
                    && nativeClass.fields.size() == widened.fields.size(), "AW does not introduce aliases or delegates");
            require(opcodes(method).equals(opcodes(actual)), "native implementation instructions remain unchanged");
        }
        System.out.println("Exordium native access contract checks passed: " + checks
                + "; production Knot public-dispatch verification remains a separate runtime check");
    }

    static void verify(String resource) {
        var entries = resource.lines().map(line -> line.split("#", 2)[0].strip())
                .filter(line -> !line.isEmpty()).map(line -> line.replaceAll("\\s+", " ")).toList();
        require(!entries.isEmpty() && entries.getFirst().equals("accessWidener v2 named"),
                "version-specific native named access widener is required");
        for (Contract contract : CONTRACTS) {
            require(entries.stream().filter(entry -> entry.equals("accessible method " + contract.owner + " "
                    + contract.name + " " + contract.descriptor)).count() == 1,
                    "exact public native interface implementation contract must be retained: " + contract);
        }
    }

    private static java.util.List<Integer> opcodes(org.objectweb.asm.tree.MethodNode method) {
        var result = new java.util.ArrayList<Integer>();
        for (var instruction : method.instructions) if (instruction.getOpcode() >= 0)
            result.add(instruction.getOpcode());
        return result;
    }

    private static void require(boolean value, String message) {
        checks++;
        if (!value) throw new AssertionError(message);
    }

    private record Contract(String owner, String name, String descriptor) {}
}
