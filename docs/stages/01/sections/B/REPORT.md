# E01-B section report · DOT 02 · 2026-12-19 UTC

**Latest: E01-B R3 / ES-1.** [Spanish public findings and non-author R3](R3.md) supersedes the earlier English-prose observations at the Analyzer boundary. All 104 new cases went from FAIL to PASS; the structural projection stayed identical in 100/100 observations. Evidence: [individual D108 ledger](R3-CHECKS.tsv) and [public branch inventory](R3-INVENTORY.tsv). Section draft only.

**Current correction: [E01-B R2 / BC-01](R2.md)** with the [before/fixed/reverted ledger](R2-CHECKS.tsv). R1 and the original evidence below are retained as history.

**Previous correction:** [E01-B R1 / issue #14](R1.md) and its [individual before/after checks](R1-CHECKS.tsv) supersede the original display-formatting result. The initial research and measurements below are retained as history.

## Deliverable and scope

An `Analyzer` loaded by `ServiceLoader` accepts `Ports.Snapshot` and a mode, and returns an immutable typed plan with per-property evidence or a rejection with no plan. Production B has no path/stream input, test-vector or Fabric dependency. Its data sources are the values already in the snapshot. No sibling section was inspected or consumed. No cache, binary, credentials, main/stage update, license acceptance, game, CI or inter-section integration is part of this delivery.

[Contract and P01 choices](BOUNDARIES.md) · [Task state](STATUS.md) · [Individual test rows](CHECKS.tsv) · [Open boundary limitations](BLOCKERS.md).

Base and initial section head: `047789f07fec1e801d27ca622004c34acd553138`; base tree `376ec568a2b170e0dd7834267bb12e8247cab47f`. Preflight matched the existing section and target via remote refs and history, no B-only progress or existing section PR. Connected GitHub actor UserTxmi had admin metadata; no settings or permissions were changed and no independent GitHub account identity is claimed. The branch was never recreated. Local worktrees were distinct; only the consolidator publishes. Git and PR publication proof is in the section draft because a committed file cannot contain the hash of its own commit.

**Reproducible software evidence:** full local code-and-probe commit `4f6a648c413bd4dda716780c685045a6cf6308ca`, tree `9cbfffc9171a03c457d782056cb1e856bf418696`. Earlier complete production tree `facae4d6f7383d1251685dbdab5e9fa5a0f24c01` (commit `797fe8d65f1f40eb67a9ee8045d338c55fa01378`); later changes between those snapshots were all isolated probes or test source, not runtime code. The final heading/evidence changes are documentation-only relative to the code-and-probe tree. The draft identifies the equivalent published tree and exact final head.

## Reproduction

Check out the section PR head in a clean, dedicated checkout, verify base ancestry and `sha256sum -c vectors/SHA256SUMS`. Use a private absolute `GRADLE_USER_HOME` and the verified JDK in [TOOLS](../../TOOLS.md). No cache paths or operator secrets belong in Git.

```sh
export GRADLE_USER_HOME="$(mktemp -d)"
# Set JAVA_HOME to the verified private Temurin 25.0.5.1+2 installation.
export PATH="$JAVA_HOME/bin:$PATH"
python3 gradle/bootstrap.py
./gradlew --no-daemon -Psection=B :bedrock:check :analysis:check
./gradlew --no-daemon -Psection=B -Pdelivery=true :bedrock:check :analysis:check --rerun-tasks
./gradlew --offline --no-daemon -Psection=B :contracts:jar :bedrock:jar :analysis:jar
python3 analysis/src/isolatedProbe/run.py
python3 gradle/bootstrap.py --offline
./gradlew --offline --no-daemon -Psection=B -Pdelivery=true :bedrock:check :analysis:check --rerun-tasks
```

`bootstrap.py` verifies six development JARs and the wrapper JAR; the wrapper independently checks the Gradle distribution. For a fresh offline checkout, first provision its ignored wrapper JAR from the identical verified lock and use an already provisioned cache; `--offline` alone cannot create missing artifacts. The shell initially had Java 21; the section used private Temurin 25.0.5.1+2, Gradle 9.8.2, Debian GNU/Linux 13 x86_64, Git 2.56.1, Bubblewrap 0.12.0. Tool hashes: JDK archive `760f91b22c3efc9bd1b64ff950598231be82928cc807e30691a0e7a2995a62c0`; Gradle ZIP `21bd5da2de49b642904077f38c0efdc7778e92b3ed0889392dca61b97e389607`; catalog `afcb9619fd4929f0316ceb7eea18621efde3697160dfba4e8648e5b571926e90`; frozen vector list `f3e007893502c9edb07c2985f2dd311ccabe2391ee05615c81501d609838b67f` (26 members).

## D108 evidence

| Criterion | Actual result | Evidence and scope |
|---|---|---|
| Toolchain and immutable examples | PASS | Verified JDK, Gradle, seven bootstrap artifacts and all 26 synthetic files. HostProbe identified a Unix secure directory stream in temp only; not a claim for A or another OS. |
| Frozen skeleton | PASS for plain checks; **FAIL** for expected pre-implementation delivery | 03:00:37–03:00:56Z. Plain had 5 passed, 2 conditional skips; real delivery correctly reported missing Analyzer, not a pass from mock providers. Initial native Java ZIP download was blocked; verified official ZIP fallback worked. |
| Strict JSON and typed manifests/item | PASS | 33 B1 invocations including duplicate names at distinct levels, invalid encoding/escapes, depth 32/33, canonical unique UUID/module linkage, versions, unknown components and stack types. No coercion or renaming. |
| IR, compatibility and plan | PASS | 20 B2 cases including independent asset hash, types, origin, all four original properties and both compatibility modes. True glint: strict ERROR / UNSUPPORTED / LOSS-001; permissive WARNING / PARTIAL / LOSS-001, no shine. False: equivalent to absence. |
| Atlas and image | PASS | 9 asset + 9 PNG JUnit cases. Resolves the declared key and dynamic path; missing resolved PNG TEXTURE-001 vs mismatched atlas key ITEM-001. CRC, chunk order, zlib termination and scanline filters are checked; bytes and lowercase original digest preserved. Valid out-of-profile feature is unsupported, malformed PNG is invalid. |
| Real provider regressions | PASS | 23 B4 cases. All three positive plans and each PNG compared in **both** modes; Missing reported exact source/item/TEXTURE-001 in both, without a plan. Eight independent mutations varied identifier, literal, stack, item filename, atlas key, texture path, PNG bytes and pack UUID; a separate missing-case renamed both paths/IDs. Verified 1/64, 0/65, unknown and duplicate, paths, file and total bytes, count, directory depth, aliases and cooperative deadline. |
| Assembled normal Gradle command | PASS | 03:04:51–03:05:02Z plus independent forced replay; 101 discovered, **99 passed / 2 conditional skips**. Neither delivery task was counted. |
| Assembled delivery Gradle command | PASS | 03:05:32–03:05:47Z, forced all tasks, independently repeated. 101 discovered: **100 passed / 1 conditional skip**, zero failures; bedrock's shared delivery test is intentionally inapplicable, while analysis's real provider delivery ran. CHECKS.tsv lists each result. |
| Runtime-only isolated replay | PASS | Eight processes for the four frozen cases × two modes. Test caller supplies bytes on stdin, hands only the immutable Snapshot to the provider, tries to open actual host input and oracle paths in the private mount namespace and verifies they do not exist; no Vectors class on the classpath. Parent compares complete plans/bytes *after* each return. New PID namespace, no repo mount; standard JDK/system libraries still loaded. No network-isolation claim. The harness refuses disabled Python assertions or ambiguous section-JAR selection. Hardened replay 03:06:24–03:06:28Z. |
| Pre-copy check for arbitrary prebuilt Bytes | BLOCKED | Frozen shared interface cannot answer length without a copy. See BLOCKERS; no attempt to change shared or access private data. Metering actual host capture and hard preemption are not section-B claims. |
| Cross-platform / game / integrated acceptance | UNTESTED | No Windows, backend, hardware, game, acceptance or integration run was commissioned. No coverage percentage or nine-way parallelism inferred. |

**Historical test-only failures, not hidden as passes:** a first B2 standalone invocation omitted Jackson on the runtime classpath; a second tried an ImageIO filesystem cache in a read-only fixture environment. Correcting the classpath and using explicit in-memory test encoding gave 20/20; neither change broadens runtime privileges. First B3 compilation used an unavailable Jackson field enumerator; the pinned API's `properties()` passed the full repeated asset tests. The expected baseline delivery and direct ZIP transport failures above are distinct from final results.

SHA-256 (local evidence, **not** a binary distribution): `analysis.jar` 3fc8aca3b357950af423536f70b3ee5b555fe1e340113c975cae6610b7c8c387; `bedrock.jar` dcdaa77885a8425d5403ee62b85e23101f31c665f9965c7f7e20f211d153826e; unchanged `contracts.jar` 268e0a4cafe21beb25eca755b765449e8daa42737ab4fbe14fcf3983d205cfc4. Independent builds reproduced these values.

## Independent review and remaining action

Pre-implementation non-author review 02:58:22–02:59:17Z examined e01/v1, shared DTOs, synthetic cases, budgets and the copying-Bytes boundary. Separate non-author R3 source and runtime review began 03:03:20Z; its own synthetic input used independently chosen manifests, identifier, routes, literal, key, stack and freshly produced PNG. At 03:05:09Z the isolated production-only ServiceLoader probe produced **35/35 assertions**, JARs matched, no test classes/fixture mounts; reviewer probe fingerprint c119b2208c1b656d1399b5ab9b1f0471459a5dc9a1d048d739f8eee54b84caa9. R3 recommended hardening the separate test-only launcher; it now uses `--unshare-pid`, refuses optimized Python and requires one JAR per module. R4 for that launcher is recorded below. No claim about sandboxing an arbitrary plugin or about production isolation of a hostile component.

All technical work used direct workers launched with gpt-6.2-astra / max, no recursive delegation; 3 active at most. Configuration of the launch is observable; backend weights/CPU exclusivity are not. The reader/consolidator started 02:58:15Z. Initial non-author gate reader then implemented B2; the toolchain worker implemented B3. Three overlapped during B1–B3, and final reviewers did not author those source changes. Private work intervals and reviewed trees are recorded above and in the PR. The director may review the draft and decide how the shared length API should evolve. Neither completion nor this evidence is stage acceptance.

### Final independent reviews and published implementation identity

- **R3 PASS within e01/v1's prebounded in-memory scope.** Non-author interval 03:03:20–03:07:02Z. Verified no production/build delta between the first full candidate and hardened probe candidate. Forced offline final delivery: 100 PASS / 1 conditional skip of 101 discovered; 8/8 confined oracle comparisons, independent 35/35 synthetic assertions; the disabled-assertion negative returned nonzero and emitted no PASS. Residual copy and cooperative deadline limitations are recorded above.
- **R4 PASS for the new Linux test launcher only.** A different non-author reviewed from 03:06:09–03:07:14Z. On tree `9cbfffc9171a03c457d782056cb1e856bf418696` the reviewer bootstrapped all 7 locked artifacts offline, ran a clean delivery, then passed 8/8 actual children at 03:07:08–03:07:11Z. The two owned modules reported 99 passes out of 100 discovered (1 conditional skip); adding the separate contracts assertion gives 100/101. Optimized Python, missing section JAR and unavailable bwrap each correctly refused to report PASS. The positive is restricted to selected files, paths, classpath and PID/mount namespace. Network denial was not tested. Caller SHA-256 `deadb91279b0e7e79ffe52e94be45e56255de4fb1e384765a395096e47c9bbad`; launcher `6ad46f5c737e1cc6e8087179c0aea331be805cc2faa8ab2ca6dc4762b226579c`.
- Verified [remote implementation commit](https://github.com/UserTxmi/Bedrock2Java/commit/b10dd85c42b0fb407075d30039232db27c312c16) is a direct child of the frozen base, tree `9cbfffc9171a03c457d782056cb1e856bf418696`, byte-identical to the reviewed candidate. The final evidence revision changes four English records only. See [draft section PR #11](https://github.com/UserTxmi/Bedrock2Java/pull/11) for final remote head/tree and post-publication replay. GitHub write used a non-forced expected-head update; no stage/main operation, Actions, releases or binary uploads.
