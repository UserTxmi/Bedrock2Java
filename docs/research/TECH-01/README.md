# TECH-01 · Experiment plan for Bedrock2Java

**Approved for section execution under D110–D120.** Start only the assigned section from the frozen base. ENV-01 merged at dbcca06a6cc4c1eef97ca700f6d427ad8a56123d. Joint integration, acceptance and E01 require separate decisions.

## Decision to make

Can a cloud worker turn an unpacked synthetic Bedrock pack pair into a clean, editable Fabric project, build its JAR and demonstrate it in singleplayer and on a dedicated server? Identify the viable build environment and the remaining constraints. Do not claim support for arbitrary add-ons, packaging formats or game versions.

Read CONTRACTS.md, then A.md, B.md or C.md. See INTEGRATION.md and ACEPTACION_ES.md for the joint trial. Always follow repository AGENTS.md and SECURITY.md. Use one direct worker per independent unit, up to three active per DOT including reviewers. No recursion. Each section owns its report and tests.

## Base preparation and section execution

1. The director approved the candidate stack, fixtures and roles. Stage these files under docs/research/TECH-01/ on a preparation branch based on the reviewed main. Check for drift, validate the manifest with sha256sum -c SHA256SUMS from this directory and freeze the common commit after review. Use its actual SHA in every assignment. The ENV-01 commit does not contain these fixtures.
2. Seed research/tech-01 and research/tech-01-a, -b, -c at the identical frozen SHA. Assign one DOT per letter. Each branch opens one draft PR to research/tech-01. No sibling inputs, changes to main, shared contracts, secrets, permissions or global installations.
3. Each DOT records worker roles, UTC start and end, actual model evidence, environment, commands, revisions, checksums and failures. Measure observed overlap, including the common intersection across all nine when available. Do not delay work to manufacture concurrency.
4. Cover TECH-02 and TECH-11 before dependent tasks in each section. TECH-03 belongs to B, TECH-04 to A and integration, TECH-12 to C and integration. Inspect the legacy implementation under P01. Record exact versions and license decisions for tools selected by a section. One section cannot silently change the shared target.

## Experimental version set

See shared/target.json. Minecraft Java 26.3, full JDK 25, Gradle 9.8.2, Loom 1.19.6, Fabric Loader 0.20.1 and Fabric API 0.169.0+26.3. This combination needs a real build. Pin exact JDK distribution, patch, artifact and verified hash per OS in the trial reports. Treat differences between A and C as an experimental variable. Use a single verified toolchain for the joint trial.

- [Official Fabric example at the inspected revision](https://github.com/FabricMC/fabric-example-mod/tree/2ae3675a718835ca03da63c7d5da92766e26ddbb) provides target, wrapper, loader, API and Java release. Replace its moving Loom snapshot with the concrete candidate above.
- [Fabric Maven](https://maven.fabricmc.net/net/fabricmc/fabric-loom/) publishes Loom releases. [Previous generator](https://github.com/UserTxmi/Bedrock-Port-Toolkit/blob/1bff68b54b457e1f44313786a6a34a3035e6f7e7/bedrock_port/generator.py) uses that Loom patch and an earlier API (0.167.0+26.3). This is evidence for selection, not validation of the new combination.
- [Gradle compatibility](https://docs.gradle.org/current/userguide/compatibility.html), [dependency caching](https://docs.gradle.org/current/userguide/dependency_caching.html), [Fabric testing](https://docs.fabricmc.net/develop/automatic-testing), [Fabric item assets](https://docs.fabricmc.net/develop/items/first-item).
- [Bedrock icon](https://learn.microsoft.com/en-us/minecraft/creator/reference/content/itemreference/examples/itemcomponents/minecraft_icon?view=minecraft-bedrock-stable) and [display name](https://learn.microsoft.com/en-us/minecraft/creator/reference/content/itemreference/examples/itemcomponents/minecraft_display_name?view=minecraft-bedrock-stable). Fixtures are original synthetic inputs, pending Bedrock runtime validation.
