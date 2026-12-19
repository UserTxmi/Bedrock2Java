# E01-C1 · Plan-to-project generator

`org.bedrock2java.fabric.FabricProject.validate(Plan)` examines only immutable e01/v1 transport values.
It never opens origin paths, source packs, a cache, the network or a tool. Invalid values throw a fixed
`IllegalArgumentException`; the Backend maps it to `PLAN-001` with `generated=false`. Only a syntactically
valid, verified plan reaches `emit(plan, newProject)`. Call it in an **exclusive, empty, private work
directory**. The project target itself must not exist; the caller owns incomplete private staging on I/O
errors. This is not final-output publication. The frozen `Bytes` accessor supplies a defensive copy; C
bounds it at 65,536 bytes before hashing or parsing, and inflates at most 1,041 bytes for a 16×16 RGBA8 PNG.
It cannot bound the allocation of the original upstream DTO or the first accessor copy.

E01 names are literal text. The validator rejects Bedrock's two-character notation (a section sign
followed by an ASCII letter or digit, including style/reset and case variants); it does not strip it.
The code is already decoded in the typed Plan: literal `§c` and the JSON spelling `\u00a7c` denote
the same string. This is distinct from Unicode category FORMAT. Standalone section punctuation,
combining marks and supplementary characters otherwise allowed by e01/v1 remain unchanged.
Source: [Bedrock raw-message formatting codes](https://learn.microsoft.com/en-us/minecraft/creator/reference/content/rawmessagejson?view=minecraft-bedrock-stable#formatting-codes).

`emit` writes 14 files: a private editable build, two verified wrapper launchers plus their configuration and JAR,
README, one common Java entrypoint, Fabric metadata, two models, literal English translation and the **original**
PNG. Each entrypoint lives in its own pack-UUID-derived package. Code identifiers are typed; the display name
is stored only in JSON, never interpolated into Java, Gradle or shell. There is no real-game or build process
in this module. A generated tree is not a compiled, inspected or playable mod. On platforms that cannot
represent some names or prove safe staging, the enclosing provider must fail closed; do not rename content.
For example, a valid item ID `other:aux` would require the reserved output filename `aux.json` on Windows.
The emitter declines such materialization on a Windows filesystem before creating the project. The path rule
is covered as a pure decision in Linux; a native Windows run is not demonstrated.
The build stage embeds only the development bootstrap's checksum-verified Gradle wrapper into the backend's
resources; no wrapper JAR, game files or tool caches are committed or added to mod contents.

## Reproduce

Use the frozen [E01 tool instructions](../docs/stages/01/TOOLS.md) and a private Gradle user home; run
`python3 gradle/bootstrap.py` and `./gradlew --no-daemon -Psection=C :fabric:check :build-adapter:check`.
Use `-Pdelivery=true` additionally against the combined real provider. To repeat only this module's new
generation evidence: `./gradlew --no-daemon -Psection=C :fabric:test --tests '*FabricProjectTest' --rerun-tasks`.
JUnit's XML records the SHA-256 of each sorted manifest (one lowercase digest, two spaces, relative slash path
and LF per file). Each fresh project is compared byte-for-byte by path hash across two distinct private roots.
Vectors.plan for Ruby, Azure, Lima, stack variants and a fourth UUID/namespace/Unicode name exercise the same
production generator. No BP/RP snapshot or sibling provider is read by these tests. The shared baseline tests
separately read the frozen corpus by design.

## P01 · 2026-12-19 UTC

Compared the [reviewed MIT toolkit generator](https://github.com/UserTxmi/Bedrock-Port-Toolkit/blob/1bff68b54b457e1f44313786a6a34a3035e6f7e7/bedrock_port/generator.py)
(item/model resource layout and typed registry call) with the [pinned Fabric CC0 example](https://github.com/FabricMC/fabric-example-mod/blob/2ae3675a718835ca03da63c7d5da92766e26ddbb/build.gradle)
(Loom plugin and 26.3 coordinates). Adopted a minimal fixed common initializer and omitted publishing, client
source sets, mixins and the example's snapshot Loom. No upstream source tree is needed at runtime. See the
[earlier experiment's scope](../docs/research/TECH-01-CLOSURE.md); no old binary substitutes for a stage build.

The frozen Palantir JavaPoet 0.24.0 (108,010 bytes of development cache) renders typed Java; Jackson
core/annotations/databind 2.23.x (2,411,956 bytes as locked) serializes sorted maps of safe scalars.
Both are Apache-2.0; retain their notices in distributions which include them. Neither library is a dependency
of the output mod. The alternative, hand-built Java/JSON strings, offers no advantage here. Upstream projects'
[JavaPoet advisories](https://github.com/palantir/javapoet/security/advisories),
[Jackson databind](https://github.com/FasterXML/jackson-databind/security/advisories) and
[Jackson core](https://github.com/FasterXML/jackson-core/security/advisories) were consulted, not treated as a
warranty. The project consumes exact locked releases and does **not** use polymorphic deserialization or parse
untrusted JSON in the fabric module. Re-review on dependency, license, advisory, target or data-boundary change.
