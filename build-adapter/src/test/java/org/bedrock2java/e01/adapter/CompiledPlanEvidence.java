package org.bedrock2java.e01.adapter;

import java.io.IOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.Instruction;
import java.lang.classfile.Opcode;
import java.lang.classfile.instruction.ConstantInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.jar.JarFile;
import org.bedrock2java.e01.Ports.Built;
import org.bedrock2java.e01.Ports.Plan;
import org.bedrock2java.e01.inspection.ProductionJarInspector;

/** Additional test-only static inspection of an actual successful build; never loads the entrypoint. */
final class CompiledPlanEvidence {
    private CompiledPlanEvidence() {}

    private static final String IDENTIFIER = "net/minecraft/resources/Identifier";
    private static final String PROPERTIES = "net/minecraft/world/item/Item$Properties";
    private static final String REGISTRY = "net/minecraft/core/Registry";
    private static final String ID_TYPE = "(Ljava/lang/String;Ljava/lang/String;)L" + IDENTIFIER + ";";
    private static final String STACK_TYPE = "(I)L" + PROPERTIES + ";";
    private static final String REGISTER_TYPE = "(L" + REGISTRY
            + ";Lnet/minecraft/resources/ResourceKey;Ljava/lang/Object;)Ljava/lang/Object;";

    static void check(Path root, Plan plan, Built receipt) throws IOException {
        String jar = "mod/" + plan.modId() + "-0.1.0.jar";
        if (!jar.equals(receipt.jar()) || receipt.elapsedMillis() < 0
                || !receipt.versions().equals(Map.of("minecraft", "26.3", "java", "25", "gradle", "9.8.2",
                        "loom", "1.19.6", "loader", "0.20.1", "fabricApi", "0.169.0+26.3")))
            throw invalid();
        Path output = root.resolve(jar);
        ProductionJarInspector.inspect(output, plan);
        var inventory = ProductionJarInspector.inventory(root);
        var expected = new java.util.HashSet<>(FabricBackend.expectedProject(plan));
        expected.add(jar);
        if (!inventory.keySet().equals(expected) || !inventory.equals(receipt.hashes())) throw invalid();
        String entry = "org/bedrock2java/generated/" + plan.modId() + "/ConvertedMod.class";
        try (var archive = new JarFile(output.toFile(), false)) {
            var member = archive.getJarEntry(entry);
            if (member == null) throw invalid();
            try (var stream = archive.getInputStream(member)) {
                checkCompiledArguments(stream.readNBytes(16385), plan);
            }
        } catch (IllegalArgumentException malformed) {
            throw invalid();
        }
    }

    static void checkCompiledArguments(byte[] bytes, Plan plan) throws IOException {
        if (bytes.length > 16384) throw invalid();
        var clazz = ClassFile.of().parse(bytes);
        var method = clazz.methods().stream().filter(m -> m.methodName().equalsString("onInitialize")
                && m.methodType().equalsString("()V")).findFirst().orElseThrow(CompiledPlanEvidence::invalid);
        var code = method.code().orElseThrow(CompiledPlanEvidence::invalid);
        // This simple generated initializer has one straight-line body. Assert immediate call operands,
        // not merely the presence of text in a constant pool. This is not game linkage or behavior.
        var instructions = code.elementList().stream().filter(Instruction.class::isInstance)
                .map(Instruction.class::cast).toList();
        if (instructions.isEmpty() || instructions.getLast().opcode() != Opcode.RETURN
                || !code.exceptionHandlers().isEmpty() || instructions.stream().limit(instructions.size() - 1L)
                        .anyMatch(i -> i instanceof java.lang.classfile.instruction.BranchInstruction
                                || i instanceof java.lang.classfile.instruction.LookupSwitchInstruction
                                || i instanceof java.lang.classfile.instruction.TableSwitchInstruction
                                || i instanceof java.lang.classfile.instruction.ReturnInstruction
                                || i.opcode() == Opcode.ATHROW)) throw invalid();
        String[] id = plan.item().id().split(":", 2);
        int idCall = call(instructions, Opcode.INVOKESTATIC, IDENTIFIER, "fromNamespaceAndPath", ID_TYPE);
        int stackCall = call(instructions, Opcode.INVOKEVIRTUAL, PROPERTIES, "stacksTo", STACK_TYPE);
        int registerCall = call(instructions, Opcode.INVOKESTATIC, REGISTRY, "register", REGISTER_TYPE);
        if (id.length != 2 || idCall < 2 || stackCall <= idCall || registerCall <= stackCall
                || !literal(instructions.get(idCall - 2), id[0]) || !literal(instructions.get(idCall - 1), id[1])
                || !literal(instructions.get(stackCall - 1), plan.item().stack())) throw invalid();
    }

    private static int call(List<Instruction> instructions, Opcode opcode, String owner, String name, String type)
            throws IOException {
        int found = -1;
        for (int i = 0; i < instructions.size(); i++) {
            if (instructions.get(i) instanceof InvokeInstruction invoke
                    && invoke.owner().asInternalName().equals(owner) && invoke.name().equalsString(name)) {
                if (found >= 0 || invoke.opcode() != opcode || !invoke.type().equalsString(type)) throw invalid();
                found = i;
            }
        }
        return found;
    }

    private static boolean literal(Instruction instruction, Object expected) {
        return instruction instanceof ConstantInstruction c && expected.equals(c.constantValue());
    }

    private static IOException invalid() {
        return new IOException("JAR-001: mismatch in static compiled-plan evidence.");
    }
}
