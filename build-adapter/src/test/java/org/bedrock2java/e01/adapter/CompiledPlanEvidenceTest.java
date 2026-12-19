package org.bedrock2java.e01.adapter;

import java.io.IOException;
import java.lang.classfile.ClassFile;
import java.lang.constant.ClassDesc;
import java.lang.constant.MethodTypeDesc;
import org.bedrock2java.e01.Ports.Item;
import org.bedrock2java.e01.Ports.Plan;
import org.bedrock2java.e01.Vectors;
import org.junit.jupiter.api.Test;
import static java.lang.constant.ConstantDescs.*;
import static org.junit.jupiter.api.Assertions.*;

/** Inert symbolic classfiles only, never linked or executed. Separate from isolated Loom evidence. */
final class CompiledPlanEvidenceTest {
    @Test void observesExactCompiledCallArguments() throws Exception {
        var lima = Vectors.plan("lima");
        var lima3 = new Plan(lima.schema(), lima.pack(), lima.modId(),
                new Item(lima.item().id(), lima.item().name(), 3), lima.origin(), lima.png(), lima.pngSha256());
        String[] id = lima.item().id().split(":");
        CompiledPlanEvidence.checkCompiledArguments(classfile(id[0], id[1], lima.item().stack(), true), lima);
        CompiledPlanEvidence.checkCompiledArguments(classfile(id[0], id[1], 3, true), lima3);
        assertThrows(IOException.class, () -> CompiledPlanEvidence.checkCompiledArguments(
                classfile(id[0], id[1] + "_wrong", 3, true), lima3));
        assertThrows(IOException.class, () -> CompiledPlanEvidence.checkCompiledArguments(
                classfile(id[1], id[0], 3, true), lima3));
        assertThrows(IOException.class, () -> CompiledPlanEvidence.checkCompiledArguments(
                classfile(id[0], id[1], 5, true), lima3));
        assertThrows(IOException.class, () -> CompiledPlanEvidence.checkCompiledArguments(
                classfile(id[0], id[1], 3, false), lima3));
    }

    private static byte[] classfile(String namespace, String path, int stack, boolean register) {
        var identifier = ClassDesc.of("net.minecraft.resources.Identifier");
        var props = ClassDesc.of("net.minecraft.world.item.Item$Properties");
        var registry = ClassDesc.of("net.minecraft.core.Registry");
        var key = ClassDesc.of("net.minecraft.resources.ResourceKey");
        return ClassFile.of().build(ClassDesc.of("test.Inert"), type -> type.withMethodBody(
                "onInitialize", MethodTypeDesc.of(CD_void), ClassFile.ACC_PUBLIC, code -> {
                    code.ldc(namespace).ldc(path).invokestatic(identifier, "fromNamespaceAndPath",
                            MethodTypeDesc.of(identifier, CD_String, CD_String)).pop();
                    code.aconst_null().loadConstant(stack)
                            .invokevirtual(props, "stacksTo", MethodTypeDesc.of(props, CD_int)).pop();
                    if (register) code.aconst_null().aconst_null().aconst_null().invokestatic(registry, "register",
                            MethodTypeDesc.of(CD_Object, registry, key, CD_Object), true).pop();
                    code.return_();
                }));
    }
}
