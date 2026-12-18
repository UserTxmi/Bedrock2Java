package dev.bedrock2java.emitter;

import com.palantir.javapoet.*;
import javax.lang.model.element.Modifier;

final class JavaEmitter {
    static final String PACKAGE = "org.bedrock2java.probe";
    static final String CLASS = "ProbeMod";

    static String render(Payload item) {
        var identifier = ClassName.get("net.minecraft.resources", "Identifier");
        var key = ClassName.get("net.minecraft.resources", "ResourceKey");
        var registry = ClassName.get("net.minecraft.core", "Registry");
        var registries = ClassName.get("net.minecraft.core.registries", "Registries");
        var builtins = ClassName.get("net.minecraft.core.registries", "BuiltInRegistries");
        var gameItem = ClassName.get("net.minecraft.world.item", "Item");
        var init = MethodSpec.methodBuilder("onInitialize")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .addStatement("var id = $T.fromNamespaceAndPath($S, $S)", identifier, item.namespace(), item.path())
            .addStatement("var key = $T.create($T.ITEM, id)", key, registries)
            .addStatement("var item = new $T(new $T().setId(key).stacksTo($L))",
                gameItem, gameItem.nestedClass("Properties"), item.maxStackSize())
            .addStatement("$T.register($T.ITEM, key, item)", registry, builtins)
            .build();
        var type = TypeSpec.classBuilder(CLASS).addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addSuperinterface(ClassName.get("net.fabricmc.api", "ModInitializer")).addMethod(init).build();
        return JavaFile.builder(PACKAGE, type).build().toString();
    }
    private JavaEmitter() {}
}
