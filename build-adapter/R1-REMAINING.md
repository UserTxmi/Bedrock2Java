# E01-C R1 · what is and is not pinned

The byte list is **not an offline build graph**. At the frozen target, Fabric Loom 1.19.6 declares 16 immediate dependencies in its published Gradle `runtimeElements` variant. Fabric API 0.169.0+26.3 declares 47 immediate modules in its POM. Their exact release coordinates and the standard release representations observed are listed below. Source declarations: [Loom module](https://maven.fabricmc.net/net/fabricmc/fabric-loom/1.19.6/fabric-loom-1.19.6.module) (SHA-256 `6168ff203c4e074763ad7490877cc9339f0330efa056274e1818bce3c17eab01`) and [Fabric API POM](https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/0.169.0+26.3/fabric-api-0.169.0+26.3.pom) (`d17e7e33950cb7b01bab4ed99d48b9ffa11b07fb519bd5b6a6ae5c971a3bda17`).

Each release URL is a fixed path at [Fabric Maven](https://maven.fabricmc.net/) or [Maven Central](https://repo.maven.apache.org/maven2/). An independent worker read the files as **data only**, with at most 32 MiB per object and 256 MiB aggregate in the initial pass (six concurrent HTTP reads, no agent subdivision); twelve timed-out readings were verified separately at lower network concurrency. No JAR, POM or module descriptor was executed, imported as a build, or published. 03:38:32–03:41:50 UTC, 2026-12-19: **132 entries, 18,056,776 bytes**: 62 JAR, 63 POM and seven Gradle module files. SHA-256 of the initial direct-only installation resource [official-direct-v1.lock](src/main/resources/org/bedrock2java/e01/adapter/official-direct-v1.lock): `f85af86a9b03cb409cc56db22b4aefd526b27167810a781507fd50ecffb8a98a`. The file contains observed length, SHA-256 and URL per artifact, not checksums supplied by the cache. SHA-256 matched the publisher's HTTPS sidecar for 130 entries. For Kotlin's metadata-JVM JAR and POM the publisher SHA-1 sidecar matched; the stored SHA-256 was independently calculated over the downloaded bytes. This is transport/release-file provenance, not independent vendor signature verification. The 56 absent optional Gradle metadata files and one POM-only aggregate JAR returned 404; no byte, size or digest was invented for them.

| Pin prefix | Group:artifact:version | Verified release files |
|---|---|---|
| `loom-01-` | `com.google.code.gson:gson:2.14.0` | jar, pom |
| `loom-02-` | `org.ow2.asm:asm:9.10.1` | jar, pom |
| `loom-03-` | `org.ow2.asm:asm-analysis:9.10.1` | jar, pom |
| `loom-04-` | `org.ow2.asm:asm-commons:9.10.1` | jar, pom |
| `loom-05-` | `org.ow2.asm:asm-tree:9.10.1` | jar, pom |
| `loom-06-` | `org.ow2.asm:asm-util:9.10.1` | jar, pom |
| `loom-07-` | `net.fabricmc:stitch:0.6.2` | jar, pom, module |
| `loom-08-` | `net.fabricmc:tiny-remapper:0.15.0` | jar, pom, module |
| `loom-09-` | `net.fabricmc:class-tweaker:0.3.0` | jar, pom, module |
| `loom-10-` | `net.fabricmc:mapping-io:0.8.0` | jar, pom |
| `loom-11-` | `net.fabricmc:lorenz-tiny:4.0.2` | jar, pom, module |
| `loom-12-` | `net.fabricmc:mercury:0.4.3` | jar, pom |
| `loom-13-` | `net.fabricmc:mercurymixin:0.2.2` | jar, pom, module |
| `loom-14-` | `net.fabricmc.unpick:unpick:3.0.0-beta.13` | jar, pom, module |
| `loom-15-` | `net.fabricmc.unpick:unpick-format-utils:3.0.0-beta.13` | jar, pom, module |
| `loom-16-` | `org.jetbrains.kotlin:kotlin-metadata-jvm:2.4.10` | jar, pom |
| `api-01-` | `net.fabricmc.fabric-api:fabric-advancement-api-v1:1.0.4+12f409e25d` | jar, pom |
| `api-02-` | `net.fabricmc.fabric-api:fabric-api-base:2.1.1+83db0abb5d` | jar, pom |
| `api-03-` | `net.fabricmc.fabric-api:fabric-api-lookup-api-v1:2.0.27+3434d6d95d` | jar, pom |
| `api-04-` | `net.fabricmc.fabric-api:fabric-biome-api-v1:20.2.3+423307765d` | jar, pom |
| `api-05-` | `net.fabricmc.fabric-api:fabric-block-api-v1:3.1.3+12f409e25d` | jar, pom |
| `api-06-` | `net.fabricmc.fabric-api:fabric-block-getter-api-v2:2.0.12+ac417a8a5d` | jar, pom |
| `api-07-` | `net.fabricmc.fabric-api:fabric-client-gametest-api-v1:6.0.15+131f8d475d` | jar, pom |
| `api-08-` | `net.fabricmc.fabric-api:fabric-command-api-v2:3.1.5+12f409e25d` | jar, pom |
| `api-09-` | `net.fabricmc.fabric-api:fabric-content-registries-v0:15.0.10+74ed1ea55d` | jar, pom |
| `api-10-` | `net.fabricmc.fabric-api:fabric-convention-tags-v2:4.10.8+187b64905d` | jar, pom |
| `api-11-` | `net.fabricmc.fabric-api:fabric-crash-report-info-v1:1.0.9+fcdff87f5d` | jar, pom |
| `api-12-` | `net.fabricmc.fabric-api:fabric-creative-tab-api-v1:5.0.25+12f409e25d` | jar, pom |
| `api-13-` | `net.fabricmc.fabric-api:fabric-data-attachment-api-v1:2.2.38+af2d4d095d` | jar, pom |
| `api-14-` | `net.fabricmc.fabric-api:fabric-data-generation-api-v1:27.4.6+187b64905d` | jar, pom |
| `api-15-` | `net.fabricmc.fabric-api:fabric-debug-api-v1:1.0.8+5af7744b5d` | jar, pom |
| `api-16-` | `net.fabricmc.fabric-api:fabric-dimensions-v1:5.1.23+12f409e25d` | jar, pom |
| `api-17-` | `net.fabricmc.fabric-api:fabric-entity-events-v1:6.0.7+12f409e25d` | jar, pom |
| `api-18-` | `net.fabricmc.fabric-api:fabric-events-interaction-v0:5.3.13+12f409e25d` | jar, pom |
| `api-19-` | `net.fabricmc.fabric-api:fabric-game-rule-api-v1:4.0.13+3434d6d95d` | jar, pom |
| `api-20-` | `net.fabricmc.fabric-api:fabric-gametest-api-v1:4.0.39+3434d6d95d` | jar, pom |
| `api-21-` | `net.fabricmc.fabric-api:fabric-item-api-v1:14.8.4+12f409e25d` | jar, pom |
| `api-22-` | `net.fabricmc.fabric-api:fabric-key-mapping-api-v1:2.1.2+eef706a05d` | jar, pom |
| `api-23-` | `net.fabricmc.fabric-api:fabric-lifecycle-events-v1:4.1.12+12f409e25d` | jar, pom |
| `api-24-` | `net.fabricmc.fabric-api:fabric-loot-api-v3:4.0.12+12f409e25d` | jar, pom |
| `api-25-` | `net.fabricmc.fabric-api:fabric-menu-api-v1:2.0.34+ed66f0a35d` | jar, pom |
| `api-26-` | `net.fabricmc.fabric-api:fabric-message-api-v1:7.1.3+12f409e25d` | jar, pom |
| `api-27-` | `net.fabricmc.fabric-api:fabric-mod-protocol-api-v1:1.0.2+35b73b605d` | jar, pom |
| `api-28-` | `net.fabricmc.fabric-api:fabric-model-loading-api-v1:8.1.4+54bb04825d` | jar, pom |
| `api-29-` | `net.fabricmc.fabric-api:fabric-networking-api-v1:6.4.4+12f409e25d` | jar, pom |
| `api-30-` | `net.fabricmc.fabric-api:fabric-object-builder-api-v1:24.1.16+12f409e25d` | jar, pom |
| `api-31-` | `net.fabricmc.fabric-api:fabric-particles-v1:5.0.31+12f409e25d` | jar, pom |
| `api-32-` | `net.fabricmc.fabric-api:fabric-permission-api-v1:1.0.11+fcdff87f5d` | jar, pom |
| `api-33-` | `net.fabricmc.fabric-api:fabric-recipe-api-v1:10.0.15+12f409e25d` | jar, pom |
| `api-34-` | `net.fabricmc.fabric-api:fabric-registry-sync-v0:8.0.8+12f409e25d` | jar, pom |
| `api-35-` | `net.fabricmc.fabric-api:fabric-renderer-api-v1:17.0.22+79385d0b5d` | jar, pom |
| `api-36-` | `net.fabricmc.fabric-api:fabric-renderer-indigo:9.1.30+b9d63e335d` | jar, pom |
| `api-37-` | `net.fabricmc.fabric-api:fabric-rendering-fluids-v1:6.0.9+3434d6d95d` | jar, pom |
| `api-38-` | `net.fabricmc.fabric-api:fabric-rendering-v1:27.3.4+12f409e25d` | jar, pom |
| `api-39-` | `net.fabricmc.fabric-api:fabric-resource-conditions-api-v1:6.2.3+fd3b1d565d` | jar, pom |
| `api-40-` | `net.fabricmc.fabric-api:fabric-resource-loader-v1:3.1.3+67333dbc5d` | jar, pom |
| `api-41-` | `net.fabricmc.fabric-api:fabric-screen-api-v1:5.2.7+12f409e25d` | jar, pom |
| `api-42-` | `net.fabricmc.fabric-api:fabric-serialization-api-v1:2.0.10+bb0d41e65d` | jar, pom |
| `api-43-` | `net.fabricmc.fabric-api:fabric-sound-api-v1:2.0.9+3434d6d95d` | jar, pom |
| `api-44-` | `net.fabricmc.fabric-api:fabric-tag-api-v1:2.1.14+fcdff87f5d` | jar, pom |
| `api-45-` | `net.fabricmc.fabric-api:fabric-transfer-api-v1:8.0.30+c8357e785d` | jar, pom |
| `api-46-` | `net.fabricmc.fabric-api:fabric-transitive-access-wideners-v1:8.1.19+e2f63d3e5d` | jar, pom |
| `api-47-` | `net.fabricmc.fabric-api:fabric-api-deprecated:0.169.0+26.3` | pom |

## Loader-specific additions

The Loader 0.20.1 `fabric-installer.json` additionally names common SpongeMixin 0.17.5+mixin.0.8.7 and development MixinExtras Fabric 0.5.5. Five ASM releases duplicate the Loom list. Two workers independently retrieved the additional release JAR/POM pairs from Fabric Maven and agreed on SHA-256 and byte length. These four entries add **2,282,525 bytes**; a development-scoped entry in an inventory is not evidence that it runs in production. The resulting **136-entry** resource is `d02aeeeace32a5d190e86eab1a92e07662cb49ef3fa45e42e1005b75a00fdb0e` (SHA-256). It still is not an executable projection.

## Remaining *execution* gate

1. Resolve and independently approve the **transitive** variant graph, not simply these 63 direct coordinates: effective parent POMs, BOMs, conflict resolution, runtime/compile variant metadata and the selected downstream artifacts for the exact JDK/Gradle/Loom target. The POM-only `fabric-api-deprecated` is a dependency grouping, not a missing executable; its children still require resolution. The approved installation should name any compatibility exclusions and independent hash for each retained file. Direct JAR ≠ ready-to-execute dependency closure.
2. Reconcile the release's [26.3 metadata](https://piston-meta.mojang.com/v1/packages/8a56e718e635b6285e362744be29149f3402cc6c/26.3.json) with Loom's **build** requirements, separately from launch assets/natives. This metadata's 114 library rows include platform rules (53 unconditional, 13 Linux, 27 macOS, 21 Windows); the row count is not the number of unique Linux build artifacts. Neither unrestricted downloads nor invoking Minecraft are a way to determine that boundary. Verify the corresponding Loader installation metadata and account for every remaining Loom tool and transformed/derived input actually required; do not infer mappings or JAR contents from names.
3. Produce and independently verify the **offline projection for Gradle 9.8.2 and Loom 1.19.6**. Gradle documents [two distinct cache stores](https://docs.gradle.org/9.8.2/userguide/dependency_caching.html): raw artifacts and version/repository/variant-specific binary resolution metadata. A pile of verified raw Maven objects is not this metadata. The ordered path-to-object projection also needs the precise Loom cache layout, any required game-derived bytes and their provenance; private game bytes are *never* committed. Bind this mapping to the exact trusted catalog fingerprint via an independent release review before marking it REVIEWED. Do not sign off using the writable cache, user options, or hashes computed after an unverified tool was executed.
4. On a separately authorized, positively contained host, prove the independent control, then the five plan builds using the verified projection, actual JAR/receipt inspection and replay under real network isolation. Neither these HTTP checks nor synthetic transaction/process controls establish any of those positive outcomes. No additional namespace attempt or game execution was part of the catalog measurement.
