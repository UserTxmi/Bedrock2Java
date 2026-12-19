# Dependency register

[E02 ZIP selection and test scope](stages/02/TOOLS.md) · [additional fixed development and application pins](../gradle/inspect.lock). No changes to game dependencies.

See [E01 development locks and target review](stages/01/TOOLS.md). The following list is a candidate pool, not approval. Keep converter and generated-mod dependencies separate.

| Scope | Candidates to evaluate |
|---|---|
| Build | JDK, Gradle Kotlin DSL, Fabric Loader, Loom, Fabric API, official Fabric example |
| Converter | Jackson, JavaPoet (Palantir), Picocli |
| Mappings and structures | GeyserMC mappings, CloudburstMC NBT |
| Visuals and expressions | GeckoLib, MoLang Compiler |
| Testing | JUnit, ArchUnit, JaCoCo, GameTest |
| Auxiliary | Python when justified |

For each adoption record version, upstream, maintenance, integrity evidence, license, redistribution scope, alternatives, target matrix and responsible review. The generated Gradle launcher scripts retain their notices; no dependency JARs are tracked.
