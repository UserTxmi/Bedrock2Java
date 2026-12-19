package org.bedrock2java.e01.inspection;

import java.io.IOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassHierarchyResolver;
import java.lang.constant.ClassDesc;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.bedrock2java.e01.Vectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static org.bedrock2java.e01.inspection.RegistryJarFixture.Shape.*;

final class RegistryVerifierTest {
    @TempDir Path dir;
    private static final ClassHierarchyResolver PLATFORM =
            ClassHierarchyResolver.ofResourceParsing(ClassLoader.getPlatformClassLoader());

    @Test void acceptsRealRegistryOperandCrossingInSyntheticArchive() throws Exception {
        var plan = Vectors.plan("lima");
        ProductionJarInspector.inspect(RegistryJarFixture.write(dir, plan, VALID), plan);
    }

    @Test void platformOnlyFailureRequiresTheRegistryDestination() throws IOException {
        var missing = new java.util.ArrayList<ClassDesc>();
        ClassHierarchyResolver traced = descriptor -> {
            var info = PLATFORM.getClassInfo(descriptor);
            if (info == null) missing.add(descriptor);
            return info;
        };
        var verifier = ClassFile.of(ClassFile.ClassHierarchyResolverOption.of(traced));
        byte[] bytes = RegistryJarFixture.classBytes(Vectors.plan("lima"), VALID);
        var errors = verifier.verify(verifier.parse(bytes));
        assertEquals(List.of("java.lang.IllegalArgumentException: Could not resolve class Registry"),
                errors.stream().map(VerifyError::getMessage).toList());
        assertTrue(missing.contains(RegistryJarFixture.REGISTRY), missing::toString);
    }

    @Test void rejectsParseableClassWithInvalidOperandStack() throws Exception {
        var plan = Vectors.plan("lima");
        var typeFacts = ClassHierarchyResolver.of(List.of(RegistryJarFixture.REGISTRY), Map.<ClassDesc, ClassDesc>of());
        var verifier = ClassFile.of(ClassFile.ClassHierarchyResolverOption.of(typeFacts.orElse(PLATFORM)));
        var parsed = verifier.parse(RegistryJarFixture.classBytes(plan, INVALID_STACK));
        assertFalse(verifier.verify(parsed).isEmpty(), "Wrong operand type must fail static verification");
        var file = RegistryJarFixture.write(dir, plan, INVALID_STACK);
        assertTrue(assertThrows(IOException.class, () -> ProductionJarInspector.inspect(file, plan))
                .getMessage().startsWith("JAR-001"));
    }

    @Test void rejectsUnresolvedVerificationDestination() throws Exception {
        var plan = Vectors.plan("lima");
        var verifier = ClassFile.of(ClassFile.ClassHierarchyResolverOption.of(PLATFORM));
        var parsed = verifier.parse(RegistryJarFixture.classBytes(plan, UNKNOWN_TARGET));
        var errors = verifier.verify(parsed);
        assertEquals(List.of("java.lang.IllegalArgumentException: Could not resolve class UnreviewedRegistry"),
                errors.stream().map(VerifyError::getMessage).toList());
        var file = RegistryJarFixture.write(dir, plan, UNKNOWN_TARGET);
        assertTrue(assertThrows(IOException.class, () -> ProductionJarInspector.inspect(file, plan))
                .getMessage().startsWith("JAR-001"));
    }
}
