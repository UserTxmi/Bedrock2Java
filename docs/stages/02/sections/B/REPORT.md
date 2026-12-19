# E02-B · Reader evidence

**Current revision:** [R1 – #23 fault classification, before/after, independent review, commands and hashes](R1.md).
The original section handoff and its measured counts are retained below as historical evidence.

**Scope.** Source inventory only. This section consumes immutable `inspect/v1` Views and emits Inventories; receipt validation, dependency resolution, CLI/report rendering, archive capture and acceptance are not B claims. No source lookup by pack name, no external resolver, no input execution, no new dependency. Frozen base: `e00c435e4c8c9ac47fd0d2ef1002af607599a1b4` (tree `c176b7978f2f1cbd2acf674ad26dc804fc3365d1`). The stage and existing section refs both pointed there before work; no prior section delta or draft.

## P01 and contract gate

Independent pre-implementation review of the frozen I-AB and I-BC contract: proceed with the observable subset. View has neither empty directory/empty archive metadata nor compressed bytes; B cannot recreate those facts. All visible paths and sizes must be admitted before payload extraction. A Fault transports a stable code, not source paths or original data. Internal interfaces and exclusive files were assigned before parallel writes: discovery + shared counters (B1), strict JSON/manifest projection (B2), single-leaf index (B3), one final assembler (B4). B4 consumes all three; no sibling implementation was used.

* **Reuse:** project-pinned Jackson Core 2.23.1, not permissive object binding or a new JSON grammar. An inspect-only projection keeps E01 limits intact and charges even discarded fields. JDK 25 supplies exact-byte SHA-256 and the service interface. Apache Commons archive libraries remain outside the B reader. No dep/lock change or runtime downloader.
* **Upstream evidence:** [Jackson Core 2.23.1 tag](https://github.com/FasterXML/jackson-core/tree/jackson-core-2.23.1), ref object `be74e8a27242aa422acff822419e95b7212b8072`; upstream activity observed on 2026-12-16. The locked Jackson Core, Databind and Annotations bytes total 2,411,956 (603,591 / 1,724,153 / 84,212). Each embeds LICENSE/NOTICE, Core also embeds FastDoubleParser and Schubfach notices. Preserve these on future approved distribution; none of the JARs is published here. Exact-version GitHub Maven advisory queries for those three coordinates returned zero results on 2026-12-19; this is neither certification nor a guarantee. Reopen on new findings, a pin/rights change, or a failed exact-boundary check.
* **Adapt criteria, not code:** [legacy MIT reader](https://github.com/UserTxmi/Bedrock-Port-Toolkit/blob/1bff68b54b457e1f44313786a6a34a3035e6f7e7/bedrock_port/reader.py), blob `27035489bcd6d9b6eb6cede3a21ef53b06a57b92`, and [legacy inventory](https://github.com/UserTxmi/Bedrock-Port-Toolkit/blob/1bff68b54b457e1f44313786a6a34a3035e6f7e7/bedrock_port/inspect_summary.py), blob `2dc330e963bc8d5d7f7baa5b8fc1cb7e5a22d2e8`. The old root-driven selection is not proof that every leaf has an owner. Reject unowned leaves here; never silently drop them. The [Microsoft manifest reference](https://learn.microsoft.com/en-us/minecraft/creator/reference/content/addonsreference/packmanifest?view=minecraft-bedrock-stable) and [pinned Mojang sample tree](https://github.com/Mojang/bedrock-samples/tree/8f675ac1018d3c170a8cc1027421275c7867ad2b) distinguish manifest/module data. The stricter frozen contract controls optionality, type handling and bounds. The 19-leaf family example is newly synthetic, not a copied add-on.

## Reproduction

On a private Linux x64 checkout and supported JDK/cache prepared according to [TOOLS](../../TOOLS.md), with no sibling sources on the runtime or test classpath:

```sh
python3 gradle/bootstrap.py
java gradle/HostProbe.java
./gradlew --no-daemon --version
python3 gradle/bootstrap.py --offline
./gradlew --offline --no-daemon -Psection=B :analysis:inspectBase
./gradlew --offline --no-daemon -Psection=B -Pdelivery=true check
```

Frozen baseline: seven infrastructure checks passed, the live provider check was deliberately skipped. That is not delivery evidence. Cloud: non-root Linux 6.18.64 x86_64, 9 visible CPUs, 10,206,448 KiB visible RAM; private tmpfs checkout, about 4 GiB available before tests; no cgroup ceilings inferred. Temurin 25.0.5.1+2 SHA-256 `760f91b22c3efc9bd1b64ff950598231be82928cc807e30691a0e7a2995a62c0`; Gradle 9.8.2 distribution `21bd5da2de49b642904077f38c0efdc7778e92b3ed0889392dca61b97e389607`. HostProbe observed UnixSecureDirectoryStream; it does not certify A's capture boundary. Development bootstrap fetched missing pins into a private cache; all eleven pins verified again offline. Reused verified pins are distinguished from cold network acquisition.

## Checkpoints and D108 evidence

The [draft section PR](https://github.com/UserTxmi/Bedrock2Java/pull/20) points to `stage/02`. [First public code/test checkpoint](https://github.com/UserTxmi/Bedrock2Java/commit/2490e4a0cf9a3501c30e164c050f3340d5cf9b4f) has tree `df8d17c9b55ce75bdfcd55686a1b4b3280ae3825`, identical to independently reviewed local pin `4b8ba66905c232cce15c9f74d0c8dc7a5e2c7193`; the public commit has the frozen base as its sole parent. A subsequent records-only commit does not change any code or tests. The PR provides the final ref/tree and remote replay receipt without trying to embed a commit's own SHA in its content.

| Check | D108 | Observation (`inspect/v1` unless noted) |
|---|---|---|
| Frozen live delivery | FAIL (historical) | Selected `ExchangeTest.delivery` at base: expected exactly one Reader, found zero. The default baseline's seven successes and one deliberate skip did not detect this. |
| B1: visible path grammar and ownership | PASS | 23 cases. Root and arbitrary wrappers, loose or `.mcpack!/`, one pack per inner container, visible member/directory/pack limits, leaf/dir and case aliases, invalid grammar, nested or absent roots, unowned leaves and interruption. Original spellings retained; no traversal of host paths. Long total charged for each view member, including repeated Payload instances. |
| B2: strict JSON and manifests | PASS | 72 direct tests using the real B1 Budget. UTF-8/BOM, duplicates, comments, trailing values, unpaired surrogates, integer-only triple, UUID/type/name/selector checks, bounded depth/number/text/file/shared token counts (keys/ignored fields included), order and duplicates across distinct packs. 1 MiB/file, 48 depth, 262144 tokens/file, 1048576 total; no unlimited tree or generic deserialization. No source payload or exception text in Fault. |
| B3: family, evidence, definitions | PASS | 38 tests. Exact pack-relative roots/case; arrays retain order and duplicate identifiers; incomplete shape is OTHER; server/client observations remain distinct. Inert locations are never executed/decoded; every leaf gets its size and raw SHA-256, including changed opaque bytes and a 4 MiB leaf. No inferred links. |
| I-AB actual Reader | PASS | Frozen FULL, SOLO, loose MCPACK and wrapped MCADDON, plain ZIP and directory, new wrappers/renamed inputs. `../manifest.json` → PATH-001; duplicate JSON keys → JSON-001. Invalid and valid unchanged input digests; unowned/nested leaves rejected, not dropped. |
| I-BC actual Reader | PASS | FULL has 2 packs, 3 leaves and 2 observations in one geometry; SOLO keeps both needs including a named external module. Header, module and named requirement remain distinct. Changed RP arrives as 2.0.0, duplicate `rose/` remains separate, module equal to own header → PACK-001. Deterministic sorted records, source-order needs and definitions, layout and provenance unchanged. |
| B4 live regressions beyond the frozen exchange | PASS | 14 cases on the installed Reader. Relative paths, ordering, untouched source strings, byte-only fingerprint mutation, global 4096/4097 definitions and shared recognized/unprojected JSON token limit, oversized recognized JSON before any parse, interrupt before validation. A synthetic 6 BP + 13 RP case yields 19 leaves, four definitions and two declared UUID needs; plain/wrapped and loose splits preserve all observations. These are declared needs, **not resolved edges**. |
| Mutation falsification | PASS | In discarded worktrees: reversing Needs order failed B2's source-order assertion; forcing RP to 1.0.0 failed B4's 2.0.0 assertion (1/1 expected FAIL, XML SHA-256 `e6c3c6bac5124a862c10a3024bfd6e27ee21b2aed1249a64ff8cec63a80e8780`). The unchanged candidate passes both. No mutant was published. |
| Candidate infrastructure | PASS | `:analysis:inspectBase --rerun-tasks`, 7 passing, 1 deliberately skipped real delivery; XML envelope `ca73b489678b0ef424c8129d914c4bca68a8f7f5edc9b74f8efe9ad0116476ce`. |
| Candidate actual delivery | PASS | `-Pdelivery=true check --rerun-tasks`: 646 passed + 1 skipped (647 seen; 0 failures/errors). Analysis 493/493, bedrock 152 passed + 1 existing E01 non-provider module skip, contracts 1/1. Seven ExchangeTest tests ran including actual E02 delivery. All 147 own E02 cases ran. XML envelope `6c91f24b8f27dc573f6e0444ae68a5eed7d79bbce3ac8f92017f3d7d04814f7a` (local run, includes timestamps). |
| Network/host-independent normal corpus | PASS | Production-only classpath; the [committed Linux probe](../../../../../analysis/src/inspectProbe/run.py) tests four presentations on the real Reader with no checkout or Samples, and checks that creating an AF_INET socket returns EPERM under the same filter. 0.215 s measured child wall including startup, Linux JVM VmHWM 57,176 KiB, -Xmx256m. This is a bounded observation, **not** a universal memory/security or physical-archive certificate. Build-time `--offline` alone is not network isolation. |
| E01 preservation | PASS | No E01 implementation, fixtures, tests, schema or limits changed. 26/26 vector pins, unchanged contract; real E01 section delivery and eight Ruby/Azure/Lima/Missing × strict/permissive probes with host inputs/oracles absent. No sibling classifier/emitter. |
| Noninteractive Git CLI publication | BLOCKED | Dry-run rc 128: no usable interactive credential. No secret requested or exposed. Authenticated Git data API succeeded, checked exact tree and expected previous SHA with force=false, then draft PR verified. |
| Physical/absent facts, external behavior, acceptance | UNTESTED by B | See [BLOCKERS](BLOCKERS.md). No test of an absent physical capture artifact through View, graph resolution, physical archive handling, reports, real add-on, product/game, Windows, or integration. No open B1–B4 implementation blocker. |

Supplemental isolated checks:
```sh
./gradlew --offline --no-daemon -Psection=B :contracts:jar :bedrock:jar :analysis:jar
python3 analysis/src/inspectProbe/run.py
python3 analysis/src/isolatedProbe/run.py
sha256sum -c vectors/SHA256SUMS
git diff --check e00c435e4c8c9ac47fd0d2ef1002af607599a1b4 HEAD
```
Linux inspection probe additionally requires bubblewrap, libseccomp, a C compiler (test witness only) and `/proc`. These are test-only, not Reader requirements; missing prerequisites block this proof, never weaken it. This host cannot create the separate network namespace through bubblewrap's NETLINK setup; the tested alternative is the explicit socket-denial filter, not a claim of a network namespace. Sample-input evidence, XML envelopes and toolchain/leaf digests serve different purposes.

## Independent review and time (2026-12-19 UTC)

Direct workers launched as `gpt-6.2-astra` / `max` (scheduler configuration, not backend attestation). No recursion, one publication writer. Initial contract reviewer had not written the provider; the final two reviewers authored none of the section files. B1/B2/B3 actual overlap at least 21:32:50–21:34:30. One new reviewer took B3's freed slot, then the reinforced reviewer took B2's freed slot. Never more than three active technical workers including reviewers.

| Lane | UTC | Evidence |
|---|---|---|
| Section writer: preflight, B1, then B4 and publication | from 21:31:34 | Existing refs/history checked; nothing overwritten. B1 `fb3db1c` + `e02bf9a`; live B4 from `cadb2b0`, complete code/tests `4b8ba66`. |
| Independent frozen-contract gate, then B2 only | gate before parallel writes; B2 21:32:47–21:37:14 | Reviewed View/physical boundary, roots, stable-only Fault, constraints and ownership before implementation. B2 task commit `28102bd8fb66310c14530d2a835e0063841b97f1`, 72/72. |
| P01/tools, then B3 only | B3 21:32:50–21:35:48 | Task pin `a578933e0af4cbd89508fb8da54d76a0aa34bab9`, 38/38 against real B1/B2 seam. |
| Independent final R3 | 21:36:35–21:40:29 | GO for draft on exact reviewed tree. Independent clean delivery 646 PASS/1 conditional skip, E01 8/8; 107/107 separately implemented runtime-only checks. Own probe SHA-256 `f76b764a02e462fc3aeb11c245a47bc020cbc2340b7172d04aca677f38220400`. On warm rejection, 1 MiB+1 JSON allocated 2,280 bytes; rejected 36 MiB aggregate (4 MiB leaves) allocated 5,960. Those measurements exclude View creation. Combined with source review of the sole extraction point after all metadata checks, they support pre-copy rejection; not an allocator proof for all inputs. |
| Additional independent R4 (test harness only) | 21:40:05–21:40:43 | GO, 4/4 layouts, AF_INET denied, missing checkout/oracle; 0.164 s, JVM VmHWM 56,660 KiB. Removing locked cache/tool prerequisites failed closed. No claim of general sandboxing, no bypass exercise. |
| Final candidate replay by writer | 21:39:42–21:40:11 | Infrastructure then actual delivery forced; 8 E01 isolated cases already completed 21:39:29. B2 order and B4 RP-version mutants were not candidates. |

## Integrity

| SHA-256 | Artifact |
|---|---|
| `11b4a8d6cb03da1320ce81ba8a648c17b949d8dbb810487259216d4be3d21622` | Frozen inspect transport |
| `c132baf210810ba249813b5703e4ae48439659a5ceed0d3405864c322ee924bc` | Frozen ExchangeTest |
| `1c42962ea19372d2bd82ab06db45946b0ae3797f805ca9a12650e99a33114379` | Frozen Samples |
| `238ff3487ed190a2e189f4eafc4ee04051df741cdac94eee8eb854648510e2d7` | Frozen ArchiveMetadataTest |
| `f2b12051244f8d2da3ee78d73dbf0c9d31794a8d5ef9553aa8f7234a65fb6e2b` | Section analysis JAR rebuilt privately |
| `56cdfb99bfdcf638d7d901b76666f51dd1d4c19dffea4f1fae453abeffe8f84a` | Section bedrock JAR rebuilt privately |
| `725a79d14a62f69fb727a52b9f601ba7fa1bde17471df831a157bf7e56cf901b` | Shared contracts JAR rebuilt privately, no shared source edit |
| `6a6af3df6a4ab689f49332dc81bdf8a6cf656a79975f8beef4a6a63d3b2ed12e` | Test-only confinement launcher |
| `330cee00396060a1f62ff499a3db0633accf8c7a3518533506f6a6106b002983` | Test-only separate JVM caller |

No binary, fixture copy, cache, credential, private path or full process log is shipped in the PR. Next authorized action is director review of the draft; rotation alone is not authority to integrate.
