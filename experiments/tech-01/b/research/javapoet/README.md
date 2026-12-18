# B5: Palantir JavaPoet descriptor trial (test only)

**Decision: INTEGRATE for this experiment only, DEFER any production generator choice.** Use Palantir
JavaPoet 0.24.0 to render one tiny pure-Java descriptor from the B2 typed IR. This probe belongs to tests,
not src/main, the converter JAR or the B-to-C file interface. No generated file is written to the project.
It does not produce a Fabric project, run Minecraft or read other sections' code.

## P01 evidence and dependency

The [pinned upstream README](https://github.com/palantir/javapoet/blob/458baee671119122d9219d7a493a7702570ec580/README.md)
identifies this fork of Square's JavaPoet and its com.palantir.javapoet package. The upstream 0.24.0 tag
peels to 458baee671119122d9219d7a493a7702570ec580, also the origin revision in its published POM.
FieldSpec, TypeSpec, JavaFile and NameAllocator generate source and allocate legal symbols without custom
escaping logic. Hand-built strings would add a source-escaping and identifier-collision burden; one
small descriptor does not warrant a code-generation framework or a second production emitter.

| Input | Pin / provenance |
|---|---|
| Artifact | [com.palantir.javapoet:javapoet:0.24.0](https://repo.maven.apache.org/maven2/com/palantir/javapoet/javapoet/0.24.0/) |
| JAR SHA-256 | 5c3e67c253150147ddd553f5ec36c5bd2febbf6d49141f7dd5871df97c73eb21, matched [Central sidecar](https://repo.maven.apache.org/maven2/com/palantir/javapoet/javapoet/0.24.0/javapoet-0.24.0.jar.sha256) |
| POM SHA-256 | 219c484992562ef72adc694e96c8cb631d35543eb6e2003fced2a2f2eff494b1, matched [Central sidecar](https://repo.maven.apache.org/maven2/com/palantir/javapoet/javapoet/0.24.0/javapoet-0.24.0.pom.sha256) |
| License | Apache-2.0, confirmed in [published POM](https://repo.maven.apache.org/maven2/com/palantir/javapoet/javapoet/0.24.0/javapoet-0.24.0.pom) and [upstream license at the release revision](https://github.com/palantir/javapoet/blob/458baee671119122d9219d7a493a7702570ec580/LICENSE.txt). No JavaPoet bytecode or source is redistributed by B5. Recheck license and notices before future bundling. |
| Compiler and execution | Eclipse Temurin 25.0.5.1+2 LTS, Linux x86-64, section B's verified isolated installation. Generated descriptor uses Java SE only. |

The POM declares an optional javapoet-root runtime dependency. This narrow test compiled and ran with only
the JavaPoet JAR, the domain and JDK; that does not claim every upstream function is dependency-free.
HTTPS checksums from the same origin establish byte consistency, not independent publisher signatures.
Retest on changing the artifact pin, JDK target, escaping policy or descriptor schema.

## Reproduce

Use a new output directory. Do not run untrusted sources. From experiments/tech-01/b, with the verified full
JDK 25 selected in JAVA_HOME:

    cache=$(mktemp -d)
    base=https://repo.maven.apache.org/maven2/com/palantir/javapoet/javapoet/0.24.0
    curl --fail --location --output "$cache/javapoet.jar" "$base/javapoet-0.24.0.jar"
    sh research/javapoet/run.sh "$cache/javapoet.jar" "$cache/outputs"

The script verifies the pinned digest before use. An existing local verified JAR can replace the first
download; no resolver or network is used by the probe itself. It compiles the probe and IR in scratch,
renders two independent copies of one descriptor plus an edited descriptor, compiles generated source with
--release 25, UTF-8, -Xlint:all, -Werror, -proc:none, and no application dependencies on its classpath.
The runtime check reads constant fields using an isolated class loader whose parent is the platform loader.

The ID and display name are passed through JavaPoet's string placeholder ($S), never concatenated into
source code. Only the typed stack integer goes through $L. Fixed field suggestions deliberately contain
a Java keyword, punctuation and a normalization collision. Synthetic Bedrock identifiers remain strings;
a successful Java symbol mapping is not a change to a Bedrock ID.

## D108 results · 2026-12-18 UTC

| Observable criterion | Status | Evidence |
|---|---|---|
| JAR matches recorded SHA-256 | PASS | Digest above, recomputed before each run. |
| POM matches recorded SHA-256 | PASS | sha256sum and the published digest matched. |
| License identification | PASS | POM and frozen upstream LICENSE.txt name Apache License 2.0. |
| Wrong artifact refused before code execution | PASS | Passed the POM bytes instead of the JAR: exit 2, no output created. |
| Existing destination not overwritten | PASS | Replayed with the populated destination: mkdir refused; exit 1. |
| Legal, distinct identifiers | PASS | Keyword class and colliding suggestions became class_, display_name and display_name_. |
| Clean-path generated source reproducibility | PASS | Both independently rendered UTF-8 sources hashed to 89a0a711dbed2f0960abd5a4c6f2584cd0c817ebaf476894899b523c936bf314. |
| First descriptor compiles | PASS | Target JDK 25 compiler exited 0, only JDK classes on its classpath. |
| First descriptor modifiers | PASS | Reflection confirmed public and final. |
| First ID round-trip | PASS | Compiled field value exactly matched a_namespace:ore/blue. |
| Escaped first label round-trip | PASS | Exact Java string equality for a label combining accented text, quoted words, a literal backslash, Han text and an astral emoji. |
| First integer round-trip | PASS | Compiled int field = IR stack 19. |
| Edited IR changes generated bytes | PASS | New ID, name and stack gave source digest 6afb09c9af55c311fb0cae5063c2201c8bd4d61d60b80897305420eb0ad75798. |
| Edited descriptor compiles | PASS | Second isolated compiler run exited 0. |
| Edited descriptor modifiers | PASS | Public/final class independently loaded. |
| Edited identifier round-trip | PASS | Compiled value other:revised exactly matched the edited IR. |
| Edited display-name round-trip | PASS | Compiled value Una vitrina exactly matched the edited IR. |
| Edited integer round-trip | PASS | Compiled int field = IR stack 5. |
| JavaPoet in a Minecraft production generator | UNTESTED | Outside B5; no implementation or tests from C consulted. |

The test's positive run exits 0. The emitted descriptor never leaves the designated test directory. The
decision is only about a single Java descriptor, not runtime gameplay, general source safety for arbitrary
templates or Minecraft emitter suitability.
