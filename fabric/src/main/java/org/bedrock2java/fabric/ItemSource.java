package org.bedrock2java.fabric;

import com.palantir.javapoet.ClassName;
import com.palantir.javapoet.JavaFile;
import com.palantir.javapoet.MethodSpec;
import com.palantir.javapoet.TypeSpec;
import javax.lang.model.element.Modifier;
import org.bedrock2java.e01.Ports.Plan;

/** A single common (not client-only) initializer per BP pack UUID. */
final class ItemSource {
    static final String SIMPLE = "ConvertedMod";
    private ItemSource() {}

    static String pkg(Plan p) {
        return "org.bedrock2java.generated." + p.modId();
    }

    static String render(Plan plan) {
        var id = plan.item().id().split(":", 2);
        var init = MethodSpec.methodBuilder("onInitialize").addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .addStatement("var id = $T.fromNamespaceAndPath($S, $S)",
                        ClassName.get("net.minecraft.resources", "Identifier"), id[0], id[1])
                .addStatement("var key = $T.create($T.ITEM, id)",
                        ClassName.get("net.minecraft.resources", "ResourceKey"),
                        ClassName.get("net.minecraft.core.registries", "Registries"))
                .addStatement("var item = new $T(new $T.Properties().setId(key).stacksTo($L))",
                        ClassName.get("net.minecraft.world.item", "Item"),
                        ClassName.get("net.minecraft.world.item", "Item"), plan.item().stack())
                .addStatement("$T.register($T.ITEM, key, item)",
                        ClassName.get("net.minecraft.core", "Registry"),
                        ClassName.get("net.minecraft.core.registries", "BuiltInRegistries"))
                .build();
        var type = TypeSpec.classBuilder(SIMPLE).addModifiers(Modifier.PUBLIC, Modifier.FINAL)
                .addSuperinterface(ClassName.get("net.fabricmc.api", "ModInitializer")).addMethod(init).build();
        return JavaFile.builder(pkg(plan), type).indent("    ").build().toString();
    }
}
