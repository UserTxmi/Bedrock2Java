# D124 | What the real conversion proved

**Last proven boundary: generated Fabric project.** The Java converter read real synthetic Bedrock behavior/resource packs. Its verified two-file output, not a golden payload, was passed to the rebuilt emitter. Five generated projects contain the expected registration source and assets; two Missing inputs were rejected before the emitter or Gradle. The standalone Java smoke build is **not** a generated mod. No production Loom JAR was obtained here; static inspection, gameplay and TECH-01 acceptance did not follow.

## Scope, base and evidence

DOT 01, 2026-12-19 UTC, single authorized Linux x86-64 cloud. The sole consolidator published tools and text evidence, not the candidate source trees, generated code, JARs or raw logs. [INPUTS.json](INPUTS.json) records both the immutable tree of each contributor and **different** identifiers for the temporary assembly and runnable harness. [RUNBOOK.md](RUNBOOK.md) is the replay recipe, [BLOCKERS.md](BLOCKERS.md) separates the measured host restriction from omitted tests. Dependencies: full Temurin 25.0.5.1+2; Gradle 9.8.2; audited control pins Loom 1.19.6, Minecraft 26.3, Fabric Loader 0.20.1 and Fabric API 0.169.0+26.3. Pins are not evidence that all these dependencies resolved or ran here.

| Section PR | Source commit | Git subtree | Added files / executable |
|---|---|---|---:|
| [A #8](https://github.com/UserTxmi/Bedrock2Java/pull/8) | `f1f3bd81569df217b52a86488924b0d6a15c6ed9` | `ff95ed50ae4de42898606fbffd7477c3de578fe8` | 33 / 1 |
| [B #6](https://github.com/UserTxmi/Bedrock2Java/pull/6) | `fa116df7fdfb2ef325357de69bac20e0cb05573a` | `b4460d68d32deb32614feb38082aa81268a19564` | 42 / 0 |
| [C #7](https://github.com/UserTxmi/Bedrock2Java/pull/7) | `f4da03d517f14aa7b281793851d9c8a78de83f92` | `e6d1620b58e339033357b3dff2a3aef518968363` | 45 / 3 |

No merge SHAs; draft PRs are inputs, not approvals. Original integration/target SHA `341a36ad1bb246c83429bcca4e02ef14f1eb56ef`. Temporary full Git tree `1a220b3d2ca80bf37dee084a8a568dd168ff7a05`; before adding any harness, `experiments/tech-01` = `aae5e5196819d1ad07f48adfdd61e82e2b96fb73` (120 entries). Git modes and canonical bytes were checked, not just file names. The assembly was not committed to a remote branch.

### Controls before crossing (D108)

| Criterion | Result | Command / observed evidence |
|---|---|---|
| I0.01 Owner, base, prior work, section pins and recovery | PASS | Public Git clone + authenticated connector metadata/manifest; `git ls-remote --heads`, initial root empty, assigned branch at frozen base, no existing integration PR, all three open/draft, all descendants of base. |
| I0.02 Internal review, contracts and frozen checks | PASS | Read required frozen policies and contracts; reviewed full 33/42/45 add-only diffs, file types, modes, textual credential indicators, and inherited independent section review records (A `evidence/a6.md`, B `evidence/r1-review.json`, C `evidence/R1-review.md`). `sha256sum -c SHA256SUMS` 27/27; manifest SHA-256 `87c62275256cc298555b201bcface3a5ef96ab2c3ef1571da22e73cbaa3a1eea`. No change to contracts/fixtures/sections. A pattern scan is not a universal absence-of-secrets claim. |
| I0.03 No automatic CI for these push/PR paths | PASS | Checked workflow inventory, default/target/integration trees, event filters and branch-specific run count. Only active workflow file: `tech-01-loom-control.yml` on `ci/tech-01-loom-control-r1`, `push` restricted to that branch and its creation; no PR trigger. The earlier D123 control is historical, not trial evidence. No workflow dispatched or run as part of D124. |
| I1-A.01 Linux JDK, wrapper and smoke | PASS | Java/Javac/Jar 25; `javac --release 25`; probe JAR ran. All 32 A file checks and 4 wrapper checks matched. Empty-cache, warm and Gradle-offline two-module runs: 59.067 / 13.091 / 12.372 s, each exit 0, 3/3 JUnit tests, class major 69. Outputs and sampled resources: [A-builds.json](evidence/A-builds.json). |
| I1-A.02 Host Java AF_UNIX | BLOCKED | `SocketChannel.open(StandardProtocolFamily.UNIX)`, no bind/listen/connect, exit 1: `java.net.SocketException: Operation not permitted`. Independent of B's deliberate socket filtering. |
| I1-B.01 Dependencies, converter and isolation | PASS | Seven pins; actual bubblewrap child, user namespace and libseccomp. Jar and input manifest readable; repo, repository witness and five existing oracle files invisible; socket creation denied. No fallback to an unrestricted converter JVM. |
| I1-B.02 Effective suites | PASS | `build.py --verify` and `--offline --verify`: 11 parser + 27 domain + 13 descriptor + 12 artifact + 28 black-box assertions on **each** run. Separate `tests/r1_profile.py`: 42/42. [I1-B.json](evidence/I1-B.json). |
| I1-C.01 Trusted control, emitter and suites | PASS | 9/9 template files, 2/2 pinned libraries; rebuilt JAR. `EmitterTest.py` 59/59; `R1ProfileTest.py` 40/40. Only these independent emitter regressions may feed it golden payloads. [I1-C.json](evidence/I1-C.json). |
| I2.01 Composition and working-tree bytes/modes | PASS | `assemble.py` used separate index and Git checkout/readback; independently checked 116 regular / 4 executable files and prescribed LF→CRLF for BAT. No merge. |
| I2.02 Components revalidated in composition | PASS | A smoke: 56.210 / 12.917 / 13.482 s (3 tests per phase, same three artifacts). B rebuilt, 91 + 91 + 42 checks. C rebuilt, 59 + 40. Both JARs have the same measured SHA-256 and sizes as the independent I1 runs. [I2-components.json](evidence/I2-components.json). |
| I2.03 Admission and execution boundary | PASS | `cases.py` uses the original `preflight` + `run_child`. No stage scans directories for prior successes. Gradle dispatch needs an actual zero-exit pair and verifies the exact 19-file generated project plus both payload hashes against its case receipt; code, URL, wrapper and distribution pin checked before invocation. Missing cannot enter. |

P01: reused the pinned A runbook/measurements, B's parser/CLI/sandbox, C emitter/control, and C static JAR inspector; no substitute converter, patched Loom or custom replacement for the inspector. RSS is sampled Linux process-tree residency, not a cgroup quota. Across A standalone cold/warm/offline: 1,069,628 / 785,520 / 777,404 KiB; composed: 1,114,032 / 776,568 / 752,620 KiB. Fresh dependency cache only for cold starts; `--offline` is not physical disconnection.

### I3 · Conversion, per private root

Same pipeline for all rows: preflight → `java -jar converter.jar INPUT PAYLOAD` → if and only if B succeeds and payload is valid, `java -jar emitter.jar PAYLOAD PROJECT` → if C succeeds, verify and admit the project to I4. Below, numbers are actual exit codes; “not invoked” is an observed control-flow result. [Case receipts](evidence/cases.json) contain subprocess events, elapsed times, exact payload fields, 6 individually hashed sources/resources and C report digests; [independent clean reproduction](evidence/r4-replay.json) confirms the same outputs.

| Criterion / input | D108 | B | C | What was independently observed |
|---|---|---:|---:|---|
| Ruby-1, pristine | PASS | 0 | 0 | `b2j_test:ruby`, Test Ruby, 16, red diamond; typed 6-field JSON + original icon only, then 19-file GENERATED project. |
| Ruby-2, disjoint repeat | PASS | 0 | 0 | Identical payload and per-path source/resource hashes to Ruby-1; not stale output. |
| Azure-1, pristine | PASS | 0 | 0 | `b2j_test:azure`, Test Azure, 8, blue diamond; typed 6-field JSON + original icon, then GENERATED. |
| Azure-2, disjoint repeat | PASS | 0 | 0 | Identical to Azure-1, different from Ruby. Generated projects were never mixed (all use mod ID `b2j_probe`). |
| Ruby mutation 16→5, from BP/RP | PASS | 0 | 0 | Only the max-stack input field changed; the real payload and registration source have 5. ID, display name and PNG did not change. Bytecode was **not** inspected. |
| Missing-empty | PASS (required rejection) | 2 | not invoked | Structured stdout exactly `TEXTURE-001`, `b2j_test:missing`, `RP/textures/items/missing.png` and stderr diagnostic; no new payload, project, JAR or admission. 0 C and 0 Gradle. |
| Missing-prior | PASS (required rejection) | 2 | not invoked | Same live error, 0 C and 0 Gradle; prior real Ruby payload/project file inventories and SHA-256 identical before/after. No old success reported; no previous production JAR existed to test. |

Connection from input to output: original RP PNG = B icon = generated resource = oracle. Ruby `5e2e3182c6a049dd4757e2ec6e5c7855ad9d59183c348e330e15088c8e1430aa`; Azure `93478d8f5eb117bdf25ddc0d132b6c6f098e1a72b80d3444a13fcf8575ce7b3c`. The independent reader decoded each unmodified PNG to a centered 16×16 diamond: 112 opaque pixels; RGB (215, 22, 66) and (12, 110, 218). This is file evidence, not a screenshot from Minecraft. Full source/resource manifest SHA-256: Ruby `de668fce885ae2cf69e82d9eba0041ca46104f1d2cf797bb5de1e1ec28979014`, Azure `8372eb5f11aae094af3801143e8728944a49f624520bc6c54a129c7bd1ad6bd8`, mutation `c19460692358372ec85f37282d7a458e3da5f861ddf9e7cf920f239f6730cc27`. These establish source determinism under the two clean repeats, not byte-identical mod JARs.

### I4 · Actual Fabric build, distinct from C's GENERATED status

See [per-project build/inspection matrix](I4.md) and [sanitized measured evidence](evidence/I4.json). The production artifact, its size and SHA-256 are **unavailable**. Do not use the converter/emitter JAR, Gradle wrapper, A's smoke JARs, historical CI artifact, or a prior project as a stand-in.

### I5 · Independent review, provenance and limits

Three direct workers, configured and accepted as `gpt-6.2-astra`, reasoning `max`; a live scheduler snapshot at **00:07:19 UTC** showed all three running concurrently. This verifies the chosen scheduling configuration and actual overlap, not hidden backend identity. Scope-separated writers used their own branch/worktree; only one worker consolidated and published. No recursion or contact with DOT 02/03.

| Worker (UTC, Dec 19) | Roles and independent evidence |
|---|---|
| Integrator, started 00:06:54 | I0, I1-A, I2/I3 orchestration, I5 consolidation/publication. I1 cold began 00:09:10; composed A cold began 00:12:26; crossing 00:15:12–00:15:17. Not its own approving reviewer. |
| B validator / R4 non-author, started 00:07:07 | I1-B online 00:08:57–00:10:21, offline 00:10:31–00:11:04, R1 00:11:04–00:11:31. Separate clean build, I3 replay 00:15:14–00:15:19 and comparison through 00:15:43, plus independent I4 readback through 00:17:23 and final whitelist review. [R4 replay](evidence/r4-replay.json). |
| C validator / I4 author, 00:07:19–00:17:38 | I1-C 00:09:39–00:10:04, separately authored the I4 dispatcher and measured it, reviewed the integrator's assembly, modes and I3 case bytes (not its own build code). [Independent assembly/I3 review](evidence/review-C.md). |

Review findings addressed before the applicable execution: decode JSON as UTF-8 explicitly; do not overwrite unchanged fixture expectations; reject links before reading project files; bind admission to label, ID, stack and output hashes; include C's legitimate HTML report and conversion log in the strict file allowlist. Both worker-written protocols were reviewed by non-authors. This is technical review, not formal PR approval or director acceptance.

**Private artifacts:** the rebuilt converter (`4ceef7db8b1444143247dd23e6bf96449fbc559a598a2fa6814285a953a9e0fb`, 2,417,011 bytes) and emitter (`a3a91872138e463ea3446aa488af08369ff60676a98b9b1a801e11e2926335a8`, 746,782 bytes) existed in this cloud scratch session. Generated payloads/projects also existed privately. Temporary files are not promised to persist. None are uploaded. Only source pins, the integration scripts, recorded values and checksums are public/recoverable.

**What the director can check without reading code:** compare the two Ruby/Azure rows, the red/blue and stack values, and the two stopped Missing rows against [case receipts](evidence/cases.json) and [non-author replay](evidence/r4-replay.json); read the I4 exit and first cause from its matrix. Use the PR's Files changed tab to see that only the integration directory is added, and compare the pinned section refs and `SHA256SUMS`. This cannot establish Fabric loadability, in-game appearance, use by a client or server, reconnect or two-player behavior. Each of Windows-native, single-player, server, reconnect and two-player was **UNTESTED**. This experiment carries no acceptance, tag, release or E01 authorization.
