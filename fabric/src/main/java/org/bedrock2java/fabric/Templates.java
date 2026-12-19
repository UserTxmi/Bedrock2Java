package org.bedrock2java.fabric;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/** Static Gradle surface. Only a pack UUID-derived identifier is serialized to gradle.properties. */
final class Templates {
    private static final Map<String, String> LAUNCHER = Map.of(
            "gradlew", "a5a5c199ba02189ae8c46a334223371a20599d9c298ef65e7540ede4a3f72d59",
            "gradlew.bat", "f17917f8dbe61182b149273ee78090fec1197442c3f38276af907bfa5190db16",
            "gradle/wrapper/gradle-wrapper.jar", "3b8a25775a69158b5ad2b1d17a80a88dc7b40a352a73eb27d06c612a7ce68e98",
            "gradle/wrapper/gradle-wrapper.properties", "62779c1edca4389b50577428c5cab724a2ddd3ea4cac0685ce48bab709cce6c6");
    private static final String SETTINGS = """
            pluginManagement {
                repositories {
                    maven {
                        name = 'E01VerifiedPlugins'
                        url = new File(settingsDir, '../repository').toURI()
                        metadataSources { gradleMetadata(); mavenPom() }
                    }
                }
            }
            rootProject.name = 'converted-item'
            """;
    private static final String BUILD = """
            plugins { id 'net.fabricmc.fabric-loom' version '1.19.6' }
            version = '0.1.0'
            base { archivesName = providers.gradleProperty('archives_base_name').get() }
            dependencies {
                minecraft 'com.mojang:minecraft:26.3'
                implementation 'net.fabricmc:fabric-loader:0.20.1'
                implementation 'net.fabricmc.fabric-api:fabric-api:0.169.0+26.3'
            }
            java { toolchain { languageVersion = JavaLanguageVersion.of(25) } }
            tasks.withType(JavaCompile).configureEach { options.release = 25; options.encoding = 'UTF-8' }
            tasks.withType(AbstractArchiveTask).configureEach {
                preserveFileTimestamps = false
                reproducibleFileOrder = true
            }
            """;
    private static final String README = """
            # Proyecto Fabric editable (E01)
            Este árbol de 14 archivos es independiente del directorio temporal del conversor. Generarlo no
            demuestra que exista un JAR. Para reconstruirlo, guardá una copia privada del proyecto y el
            checkout de Bedrock2Java de la revisión de entrega; no uses un perfil personal ni un pack.
            Desde la carpeta de tu COPIA externa, en Linux x86-64 autorizado con namespaces funcionales,
            exportá las rutas absolutas del checkout confiable (KIT), JDK 25 verificado (JAVA_HOME),
            caché de desarrollo privada (GRADLE_USER_HOME) y originales verificados (E01_VERIFIED_CACHE).
            Prepará antes el wrapper en el KIT y los originales según la guía. No ejecutes directamente
            ./gradlew aquí: pide ../repository y faltaría la política local y el metadato de Loom.

            ```sh
            export E01_EDITABLE="$(pwd -P)"        # copia estable, privada (0700), no el directorio del checkout
            export E01_REBUILD_OUT="$(mktemp -d)"  # directorio de salida privado, vacío y fuera de la copia
            "$KIT/gradlew" -p "$KIT" --no-daemon --offline -Psection=C :build-adapter:cEditablePrepareOnly
            # Solo con autorización de este host y sonda positiva, misma configuración:
            "$KIT/gradlew" -p "$KIT" --no-daemon --offline -Psection=C :build-adapter:cEditableRebuildOffline
            ```

            El operador es independiente del conversor. Verifica el scaffold fijo antes de usar una copia
            privada de src/main, aplica la receta de la revisión y prepara un HOME nuevo en cada corrida.
            No edites settings.gradle, build.gradle, las cuatro propiedades fijadas ni el wrapper. El
            repositorio de insumos se monta solo lectura; --offline sin aislamiento de red no alcanza.
            Si el proceso sale con error, no hay evidencia de reconstrucción. Si tiene éxito, el JAR queda
            solo en E01_REBUILD_OUT. Compará su SHA-256 con el Built original antes de probar una edición.
            Para la guía completa y la prueba Lima 12→3 sin regenerar: docs/stages/01/sections/C/RECONSTRUIR_ES.md
            del KIT. No se ejecuta Minecraft, no se aceptan licencias y no se distribuyen dependencias.
            """;

    private Templates() {}

    static void addTo(Map<String, byte[]> files, String modId) throws IOException {
        for (var entry : LAUNCHER.entrySet()) {
            String path = entry.getKey();
            String name = path.substring(path.lastIndexOf('/') + 1);
            try (var in = Templates.class.getResourceAsStream("launcher/" + name)) {
                if (in == null) throw new IOException("Trusted launcher resource not provisioned");
                byte[] contents = in.readNBytes(128 * 1024 + 1);
                if (contents.length > 128 * 1024 || !PlanRules.sha256(contents).equals(entry.getValue())) {
                    throw new IOException("Trusted launcher checksum mismatch");
                }
                files.put(path, contents);
            }
        }
        files.put("settings.gradle", text(SETTINGS));
        files.put("build.gradle", text(BUILD));
        files.put("gradle.properties", text("archives_base_name=" + modId + "\norg.gradle.daemon=false\n"
                + "org.gradle.jvmargs=-Xmx1G\norg.gradle.java.installations.auto-download=false\n"));
        files.put("README.md", text(README));
    }

    private static byte[] text(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }
}
