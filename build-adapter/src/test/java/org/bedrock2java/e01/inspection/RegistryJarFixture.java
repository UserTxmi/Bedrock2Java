package org.bedrock2java.e01.inspection;

import java.io.IOException;
import java.lang.classfile.ClassFile;
import java.lang.constant.ClassDesc;
import java.lang.constant.MethodTypeDesc;
import java.nio.file.Files;
import java.nio.file.Path;
import org.bedrock2java.e01.Ports.Plan;

import static java.lang.constant.ConstantDescs.*;

/** Synthetic test data, never executed. All game types below are symbolic descriptors. */
public final class RegistryJarFixture {
    public enum Shape { VALID, INVALID_STACK, UNKNOWN_TARGET }

    private static final ClassDesc BUILT_INS = ClassDesc.of("net.minecraft.core.registries.BuiltInRegistries");
    private static final ClassDesc DEFAULTED = ClassDesc.of("net.minecraft.core.DefaultedRegistry");
    static final ClassDesc REGISTRY = ClassDesc.of("net.minecraft.core.Registry");
    static final ClassDesc UNKNOWN = ClassDesc.of("test.r4.UnreviewedRegistry");
    private static final ClassDesc KEY = ClassDesc.of("net.minecraft.resources.ResourceKey");
    private static final ClassDesc IDENTIFIER = ClassDesc.of("net.minecraft.resources.Identifier");
    private static final ClassDesc PROPS = ClassDesc.of("net.minecraft.world.item.Item$Properties");
    private static final MethodTypeDesc NO_ARGS = MethodTypeDesc.of(CD_void);

    public static Path write(Path directory, Plan plan, Shape shape) throws IOException {
        var members = ProductionJarInspectorTest.entries(plan);
        String entry = className(plan).replace('.', '/') + ".class";
        members.put(entry, classBytes(plan, shape));
        return Files.write(directory.resolve(plan.modId() + "-0.1.0.jar"), ProductionJarInspectorTest.zip(members));
    }

    static byte[] classBytes(Plan plan, Shape shape) {
        var owner = ClassDesc.of(className(plan));
        var destination = shape == Shape.UNKNOWN_TARGET ? UNKNOWN : REGISTRY;
        var id = plan.item().id().split(":", 2);
        return ClassFile.of().build(owner, c -> {
            c.withVersion(ClassFile.JAVA_25_VERSION, 0).withFlags(ClassFile.ACC_PUBLIC | ClassFile.ACC_SUPER)
                    .withInterfaceSymbols(ClassDesc.of("net.fabricmc.api.ModInitializer"))
                    .withField("fixtureKey", KEY, ClassFile.ACC_PRIVATE | ClassFile.ACC_STATIC)
                    .withMethodBody("<init>", NO_ARGS, ClassFile.ACC_PUBLIC,
                            b -> b.aload(0).invokespecial(CD_Object, "<init>", NO_ARGS).return_());
            c.withMethodBody("onInitialize", NO_ARGS, ClassFile.ACC_PUBLIC, b -> {
                b.ldc(id[0]).ldc(id[1]).invokestatic(IDENTIFIER, "fromNamespaceAndPath",
                        MethodTypeDesc.of(IDENTIFIER, CD_String, CD_String)).pop();
                b.new_(PROPS).dup().invokespecial(PROPS, "<init>", NO_ARGS).loadConstant(plan.item().stack())
                        .invokevirtual(PROPS, "stacksTo", MethodTypeDesc.of(PROPS, CD_int)).pop();
                // The first operand on the registration stack is ITEM : DefaultedRegistry, never null.
                b.getstatic(BUILT_INS, "ITEM", DEFAULTED);
                if (shape == Shape.INVALID_STACK) b.iconst_1(); // int in a ResourceKey slot: parseable, invalid.
                else b.getstatic(owner, "fixtureKey", KEY);
                b.new_(CD_Object).dup().invokespecial(CD_Object, "<init>", NO_ARGS)
                        .invokestatic(REGISTRY, "register", MethodTypeDesc.of(CD_Object, destination, KEY, CD_Object), true)
                        .pop().return_();
            });
        });
    }

    private static String className(Plan plan) {
        return "org.bedrock2java.generated." + plan.modId() + ".ConvertedMod";
    }
    private RegistryJarFixture() {}
}
