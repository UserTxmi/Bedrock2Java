# TECH-01 B · Section verification

**R1 correction:** [Results and individual D108 evidence](research/R1.md) · [How to reproduce](README.md). The original B1–B6 results below are retained as historical observations on the earlier B commit.

**Result:** Under the frozen v1 contract, a Linux JDK 25 CLI transformed two independent synthetic unpacked BP/RP pairs into exactly the required editable JSON and unmodified PNG, rejected the missing input without clobbering output, and transformed fresh unseen content without oracle access. This is evidence about **Bedrock input → payload**, not Bedrock execution, downstream Fabric emission, game compilation, gameplay or stage acceptance.

- Repository: [Bedrock2Java](https://github.com/UserTxmi/Bedrock2Java); starting section and target both verified at [341a36ad1bb246c83429bcca4e02ef14f1eb56ef](https://github.com/UserTxmi/Bedrock2Java/commit/341a36ad1bb246c83429bcca4e02ef14f1eb56ef); `sha256sum -c SHA256SUMS` from the frozen TECH-01 directory matched **27/27** before implementation and again after assembly. Checksum-list SHA-256: `87c62275256cc298555b201bcface3a5ef96ab2c3ef1571da22e73cbaa3a1eea`.
- One integration owner, distinct local Git branches/worktrees for concurrent writers. The only remote ref written was `research/tech-01-b`; [draft PR #6](https://github.com/UserTxmi/Bedrock2Java/pull/6) targets `research/tech-01`. No merge, main write, other-section implementation, shared-contract change, global install, E01, release or director computer. The accepted ENV-01-B limitations motivated a separate private toolchain and the authenticated Git Data API route.
- Tested `converter.jar`: **2,414,009 bytes**, SHA-256 `a04992d1040a2590f0c7bead2fe0e7509b63ad3b5b8ae21e7671a36d23540266`. Use [README](README.md) to reconstruct and verify; no generated binary is checked into Git. Copies from two clean output paths compared byte for byte.

## Tasks and results

| Task | Implementation and evidence |
|---|---|
| B1 | [Reader/planner audit, parser selection and build](research/B1.md). Previous Bedrock-Port-Toolkit inspected at `1bff68b54b457e1f44313786a6a34a3035e6f7e7`, MIT; concepts adapted, no source copied. Locked and tested Jackson vs. Gson; 11 individual parser criteria, including duplicate names, number types, diagnostic and limit behavior. |
| B2 | [Typed immutable Source → IR → Plan](research/B2-domain.md): exact RP UUID/version, property origins as relative source + pointer, bounded input adapter and pure domain separation. All 27 independent in-memory criteria passed in the section build; the historical failed compiler attempts remain documented. |
| B3 | [Black-box test design](tests/README.md), written against the shared cases/contract before a CLI existed. Linux bubblewrap and libseccomp isolate the child from the harness, original repo and oracles. No mock converter result counts as evidence. |
| B4 | [Actual reader, CLI and atomic two-file publisher](research/B4.md). Scoped BP/RP manifest roles, referenced atlas/PNG, typed values, exact image preservation, stable diagnostics and secure relative file operations. A source-driven ID, not a fixture filename, identifies the item. |
| B5 | [JavaPoet experiment](research/javapoet/README.md) generated and compiled pure-Java descriptors **from typed IR**. Strings with quotes, backslash, Unicode and changed integer values round-tripped through compiled classes. Separate from the runtime JAR. First generated source SHA-256 `89a0a711dbed2f0960abd5a4c6f2584cd0c817ebaf476894899b523c936bf314`. |
| B6 | [28 individual black-box results](evidence/blackbox.json); [independent repeat](evidence/independent-blackbox.json) 28/28 on the same artifact; [12 individual package checks](evidence/artifact.json). Clean build and replay measurements in [builds.json](evidence/builds.json). |

### Dynamic evidence, not a lookup table

- Ruby and Azure emitted structurally equal six-field JSON and byte-identical original PNGs. JSON whitespace is not part of the golden contract. Missing returned **exit 2** and exactly the expected structured stdout; stderr remained diagnostic. Both absent and prepopulated destination cases were checked.
- A fresh copy of Ruby changed **only** maximum stack size from 16 to **5**. A separately generated case then changed namespace, item ID, filename, quoted/escaped/accented display name, stack, atlas key, texture path and original pixel bytes. After JAR build the consolidator drew nonce `cfbc662af717`; output contained `pcfbc662af717:item_cfbc662af717`, stack 5 and independently computed PNG SHA-256 `cf38a3924ec2c38c10bf14beafb618427639dad90793eed227dce56752676afa`. A distinct unseen missing path/ID also propagated into the negative diagnostic. The reviewer drew a different nonce, `ee5a29c5af45`.
- Repeated clean executions at different visible input/output paths produced the same two payload hashes. Concurrent attempts to publish different valid items to the same private target gave one winner and one rejection; the result was exactly one intact original pair, no partial pair or staging residue. This is not a claim of resilience to hostile writers or power loss.
- The harness is a separate process. It copies **only INPUT**, mounts that copy and the standalone artifact read-only, provides a private output parent and omits the checkout, goldens and host home. The child's preflight actually attempted to open known host oracle paths and received ENOENT; a permitted manifest and JAR could be opened. Socket creation returned EPERM. Oracle comparison occurs in the parent **after** the child exits; the converter has no expected path or test-case argument. Package/source inspection supplemented, rather than replaced, the process-level experiment.

## Toolchain, dependencies and licensing

| Use | Selected/pinned version | Decision and distribution |
|---|---|---|
| Build | Eclipse Temurin Linux x64 **25.0.5.1+2**; Gradle **9.8.2** | Isolated B-only cache; JDK GPL-2.0 with Classpath Exception and component notices; Gradle Apache-2.0 with component notices. Tools not shipped inside the converter. [URLs and SHA-256s](build-lock.json). |
| JSON | Jackson core/databind **2.23.1**, annotations **2.23** | Apache-2.0. Bundled with all nine relevant license/notice files, including Jackson's third-party notices, and project Apache-2.0 license. Gson **2.15.0** (Apache-2.0) was a comparator only; neither Gson nor a schema framework is bundled. |
| Source trial | Palantir JavaPoet **0.24.0** | Apache-2.0, test only; exact artifact, source commit and limits in [B5](research/javapoet/README.md). No JavaPoet classes in converter.jar. |
| Test boundary | Python 3.12.16; bubblewrap **0.12.0**; libseccomp **2.6.0** | Host test prerequisites only. Python PSF license; bubblewrap LGPL-2.1-or-later; libseccomp LGPL-2.1. They are not part of the distributed JAR. The test deliberately fails closed if the isolation backend cannot launch. |
| Shared target | Minecraft Java 26.3, Loom 1.19.6, Fabric Loader 0.20.1 and Fabric API 0.169.0+26.3 | Frozen interface context, **not** section B dependencies. No silent version change or validation of this complete game stack. |

## D108 scope and measurements

Detailed files above give a PASS, FAIL, BLOCKED or UNTESTED per executed or expressly deferred criterion, not a single grade for the whole system. Key boundary checks:

| Observable criterion | State | Evidence / limitation |
|---|---|---|
| Process-level positive/negative, preservation and fresh propagation on Linux | PASS | Each of 28 criteria, exits, UTC timestamps and observations in [black-box evidence](evidence/blackbox.json). The reviewer repeated all 28. |
| Standalone JAR contents | PASS | 12 [individual checks](evidence/artifact.json), including main class (Java class major 69), CRCs, runtime parser, licensing and absence of embedded fixture resource or fixture-ID literals in our classes. Static scan alone cannot prove isolation. |
| Independent R3/R4 review of the actual bytes | PASS | Reviewer who did not write B4 inspected reader, output publication, final PNG checks and artifact; verified direct failed oracle opens, permitted input/JAR reads, socket denial and independently ran the full public entrypoint. No unresolved release-blocker **for this test scope**; private stable input/output parents and Linux filesystem capabilities required. |
| Clean binary reproducibility across different paths | PASS | 2 initially unbuilt checkouts, one provisioned B cache, no downloads: 11.127 s and 10.677 s, same final JAR SHA. A subsequent warm invocation took 7.947 s, same SHA. Observed peak RSS from Linux wait4: 503,944 / 496,032 / 422,496 KiB, not per-stage memory or provider quotas. These are samples, not a speed claim. |
| Bootstrap and Gradle offline replay | PASS | Section `--offline --probe` uses pinned cached artifacts; Gradle ran with no external repositories. No OS-level network-disconnected **build** claim. Conversion sandbox socket denial is a separate test. |
| OS-level network-disabled **build** | UNTESTED | Only the converter execution ran under the socket-denying policy. |
| Native authenticated Git push | BLOCKED | Explicit noninteractive CLI push returned 128, no username available. Nothing was forced or overwritten. |
| Authenticated API recovery and PR | PASS | The connector published a tree checked against local Git, expected predecessor and non-force ref update. First 14-file checkpoint [b300ca7](https://github.com/UserTxmi/Bedrock2Java/commit/b300ca72953ee21ef7d9b07cfc03647b659f20dd) recovered by fresh Git fetch with identical tree; open draft #6, correct base/head. Final SHA is delivered outside this report to avoid self-reference. |
| Arbitrary Bedrock formats / behavior across all valid PNG encodings | UNTESTED | This is a strict, bounded single-item unpacked family. See [B4](research/B4.md) for limits. |
| Windows and non-secure-directory-stream providers | UNTESTED | Build and oracle-isolation verification ran on Linux x86-64 only. Do not infer a portable host test from Java bytecode alone. |
| Hostile concurrent mutation of parent directories, external hard links or crash/power-loss durability | UNTESTED | Require trusted/stable private parents and immutable unpacked input; no robustness claim outside those assumptions. |
| Fabric project or mod JAR, server, graphical client, multiplayer, manual director acceptance | UNTESTED | Await separately authorized integration; never substituted downstream expected payloads. |
| Per-stage coverage, per-component performance and game frame/tick measurements | UNTESTED | No coverage instrumentation or game execution. Fixture input sizes: Ruby 5 files/1,737 B; Azure 5/1,743 B; Missing 4/1,628 B. Per-invocation wall times include sandbox/JVM startup and are recorded in evidence. |

## Execution and concurrency · 2026-12-18 UTC

| Direct technical worker | Work actually performed / UTC |
|---|---|
| Parser/build → reader | B1 21:48:44–21:52:04; B4 21:52:06–21:55:51, after B1 and B2 results were available. |
| Domain → generator probe → independent isolation reviewer | B2 21:48:50–21:51:48; B5 21:51:49–21:53:39; R3/R4 21:54:12–21:55:50 (final-artifact replay 21:55:23–21:55:34). Did not write the B4 reader or the B3/B6 harness. |
| Black-box author and sole consolidator | B3 21:49:00–21:52:00 (first local harness commit); B6 exercised after B3/B4/B5 candidates existed; integration and publication continued through the external SHA verification recorded in the director handoff. |

All three were direct workers launched with `gpt-6.2-astra`, effort **max** (not High or Ultra); this is invocation evidence, not independent backend attestation. Overlap is evidenced by worker clocks plus the coordinator observing three running workers: for example **21:49:00–21:51:48 (168 s)**, **21:52:06–21:53:39 (93 s)**, and **21:54:12–21:55:50 (98 s)**. At most three active workers, no delegation below them. No measurement of nine-way concurrency, separate VMs or simultaneous model compute. No authorization for combining sections, main, release or E01 is inferred.
