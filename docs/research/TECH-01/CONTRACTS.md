# TECH-01 contracts · v1

All paths below are relative to the experiment directory unless absolute. shared/ is read-only. Use isolated empty output directories. Test case names and expected/ are harness data. The converter receives the input directory only. Keep each case in a separate project and game profile. The two valid builds share a probe mod ID.

## A · standalone environment

A provides experiments/tech-01/a/ with an independent Gradle multi-project smoke test, version and integrity inventory, and a runbook for clean Linux and Windows hosts. Supply a reproducible procedure to select JAVA_HOME, PATH and an isolated GRADLE_USER_HOME. Do not require other sections to use A scripts before integration.

## B → C · file interface

B builds a Java CLI runnable as `java -jar converter.jar INPUT PAYLOAD`. INPUT contains BP/ and RP/. Read both manifests and verify the exact RP dependency. Parse the one item, resolve its icon key via item_texture.json, check the bounded PNG and copy its bytes. Never invoke input logic. Expose source → typed IR → emission plan in tests. Experimental interchange is intentionally narrower than the product IR.

Success exits 0 and writes only item.json and icon.png in PAYLOAD. item.json is UTF-8 JSON with the six exact keys and types shown in shared/cases/ruby/expected/payload/item.json. Parse structurally, reject duplicate keys, require integer schema 1, namespaced lowercase id, plain display name, integer stack size 1–64, literal icon.png and lowercase SHA-256 of its content. No absolute paths. The missing case exits 2 with the object in expected/failure.json as JSON on stdout, diagnostics on stderr, no usable payload and no generated JAR. Preserve any preexisting outputs. Other operational errors return nonzero and a distinct diagnostic.

C supplies an independent Java-side generator with documented invocation `java -jar emitter.jar PAYLOAD PROJECT`. Reject wrong schemas, hashes, invalid identifiers and unexpected paths before writing. Generate a complete isolated Fabric project with a verified wrapper, source, resources, pinned metadata and a README. Generate a common entrypoint and register the input ID with the specified stack size. Use JavaPoet or a reviewed equivalent for generation. No client imports in common code. For namespace N and item path P emit assets/N/items/P.json, assets/N/models/item/P.json, assets/N/textures/item/P.png and assets/N/lang/en_us.json under src/main/resources. Use localization key item.N.P. Copy the original PNG intact. Report generated project and runtime evidence separately.

C can begin from each expected/payload directory. B separately evaluates JavaPoet by generating and compiling a small pure-Java descriptor from IR under test output only. This experiment must not create a second production generator. A, B and C may each bootstrap an isolated verified JDK and wrapper independently.

## Test vectors

| Input | Identifier | Name | Stack | Appearance |
|---|---|---|---:|---|
| ruby | b2j_test:ruby | Test Ruby | 16 | Red diamond |
| azure | b2j_test:azure | Test Azure | 8 | Blue diamond |
| missing | b2j_test:missing | Missing Icon | 16 | Absent file triggers TEXTURE-001 |

Alter one property in a temporary copy and prove that it propagates. No hardcoded fixture branches. Record source-to-output mappings. Compare generated source and resource hashes across clean runs and different paths. Exclude build directories, caches, timestamps in logs and host paths.
