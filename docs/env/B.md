# ENV-01-B · DOT 02 cloud assessment

**Assessment complete; draft for director review.** 2026-12-18, UTC. This is an environment assessment, not stage acceptance. No local workstation, CI change, target build, game launch, merge, release, or TECH-01 work was used.

- Repository: [UserTxmi/Bedrock2Java](https://github.com/UserTxmi/Bedrock2Java); exact [director baseline](https://github.com/UserTxmi/Bedrock2Java/commit/888a7ca5d3bddc158d686c53aa51ee5cc454389b): `888a7ca5d3bddc158d686c53aa51ee5cc454389b`.
- The existing `research/env-01-b` and `research/env-01` both matched that SHA on intake. The former was the only remote ref written. Only this report changed.
- Requested technical model/effort: GPT Astra 6.2 Max. The coordinator launched the writer and two read-only technical workers with `gpt-6.2-astra` / `max` explicitly; all three returned results. This is launch-configuration evidence, not separate backend attestation. No recursive delegation. A separate nontechnical requirements pass ended before the two technical readers started.
- Reading the GitHub connector's authenticated profile returned **UserTxmi**. Its permissions, the shell's public Git reads and CLI push credentials were tested separately.

## Results

Times below refer to 2026-12-18 UTC. PASS is limited to the named experiment. FAIL means the requested facility was absent or failed the probe; BLOCKED means a necessary observation or action was unavailable. The three dependency probes fetched actual metadata bytes, not merely a landing page or an HTTP HEAD.

| Check | Capability | State | Sanitized command and observation | Impact / route |
|---|---|---|---|---|
| ENV-01.01 | Distribution and version | PASS | 21:19:41–21:20:06: read `/etc/os-release`: Debian GNU/Linux 13 (trixie). | Evidence for this Linux VM, not Windows. |
| ENV-01.02 | CPU architecture | PASS | Same window: `uname -m` → `x86_64`. | Linux x86-64 tooling can be considered; other targets untested. |
| ENV-01.03 | CPU availability and quota | BLOCKED | `nproc` → 9, affinity CPU 0–8. By 21:20:23, mountinfo and standard v1/v2 paths showed no accessible cgroup controller or time quota. | Nine schedulable CPUs observed, **not** nine guaranteed cores or unlimited CPU. Obtain provider limits or calibrate in CI. |
| ENV-01.04 | RAM and container limit | BLOCKED | 21:19:41–21:20:06: procfs reported 10,206,448 KiB total, 9,621,324 KiB available. No visible memory cgroup control in either probe. | Point-in-time VM-visible figures; no verified container ceiling. Use conservative heap/parallel settings in a later authorized task. |
| ENV-01.05 | Workspace storage | PASS | Same window: workspace ext4 reported 19,866,894,336 B free of 20,957,446,144 B. | Snapshot only. Recheck before downloading a toolchain or filling caches. |
| ENV-01.06 | JRE and compiler | PASS | Same window: `java -version` → OpenJDK 21.0.13.1. No `javac` command on PATH. `java -m jdk.compiler/com.sun.tools.javac.Main` compiled a synthetic class; `java` ran it and printed `ENV01B-JDK-OK`. | Java 21 runtime and compiler module work. A standard JDK launcher layout, Gradle compatibility and the eventual target JDK are **not** established. |
| ENV-01.07 | Gradle executable or wrapper | FAIL | Same window: no `gradle` on PATH or in probed standard install locations. No `gradlew` or `gradle/wrapper/gradle-wrapper.properties` at the pinned repository base. | No Gradle command or build verified. Once separately authorized, pin a supported JDK/Gradle pair and verified wrapper/distribution in cloud or CI. |
| ENV-01.08 | Python | PASS | Same window: Python 3.12.16 executed a calculation and printed 6. | Usable for small probes; no project test suite was implied. |
| ENV-01.09 | Git | PASS | 21:19:30–21:20:57: Git 2.56.1; `ls-remote`, clone, isolated worktree, selective add, diff check and local commit succeeded. | Local Git works; native GitHub push is a distinct check below. |
| ENV-01.10 | Authenticated repo read and base | PASS | 21:18:50–21:19:32: connector profile returned `UserTxmi`; read the commit and assigned briefs at the full SHA. Shell `git ls-remote` returned both expected refs at that exact SHA. | Connected-account read verified; public HTTPS reads alone do not demonstrate authentication. |
| ENV-01.11 | Native GitHub push and remote verification | BLOCKED | At 21:20:57 `git push origin HEAD:refs/heads/research/env-01-b` from the isolated committed worktree failed (128): noninteractive CLI could not obtain a password. `gh api user` returned 4. Remote head remained unchanged. Authenticated API publication **and** clean Git recovery passed separately (below). | Do not rely on independent native pushes or infer PR rights from a write. Use the proven connector route, or separately provide a least-privilege CLI identity and repeat this test. |
| ENV-01.12 | Maven Central metadata | PASS | 21:19:56–59: HTTPS GET [JUnit metadata](https://repo.maven.apache.org/maven2/junit/junit/maven-metadata.xml) → 200; 1,304 B, parsed XML; SHA-256 prefix `e3d8ae645069`. | Real metadata read; no complete dependency graph resolved. |
| ENV-01.13 | Fabric Maven metadata | PASS | Same window: HTTPS GET [Fabric Loader metadata](https://maven.fabricmc.net/net/fabricmc/fabric-loader/maven-metadata.xml) → 200; 9,509 B, parsed XML; SHA-256 prefix `37ad30305004`. | Real Fabric Maven read, not a Loom plugin or mod build. |
| ENV-01.14 | Mojang metadata | PASS | Same window: HTTPS GET [version manifest v2](https://piston-meta.mojang.com/mc/game/version_manifest_v2.json) → 200; 283,077 B, parsed JSON; SHA-256 prefix `c0109981c28b`. | Manifest accessible. Game binaries, assets, native libraries and target downloads were not requested or tested. |
| ENV-01.15 | Scoped tool installation | PASS | 21:19:41–21:20:06: installed a known local `printf` executable into a disposable private prefix and executed it there; prefix removed. | Demonstrates user-scoped local installation/execution, not package-manager access or arbitrary downloads. |
| ENV-01.16 | Separate Git worktree | PASS | 21:19:46: `git worktree add --detach` at the supplied base. `worktree list` showed a separate editing tree; status was clean before editing. | Used a dedicated tree and staged only `docs/env/B.md`. |
| ENV-01.17 | Concurrent delegation | PASS | Role markers/times below. The coordinator observed all three technical workers in the running state; they reported actual activity during the overlap. | Verifies overlapping worker sessions, not independent machines, concurrent JVM workloads or independent write credentials. |
| ENV-01.18 | Scratch persistence across sessions | PASS | 21:19:36: writer created a harmless marker in a private temporary directory. At 21:20:39 another worker in a **subsequent turn** reattached to the same managed VM and read the file; both SHA-256 values were `a7280052e9cc30cafe8c0eb5dab4512a6d2e66dd3dc49b8d367cd1166c2c108f`. | Observed across agent turns on that VM only. VM restart, replacement and long-term retention untested. Use remote Git recovery for durable project evidence. |
| ENV-01.19 | Local loopback capability | PASS | By 21:20:09: bounded TCP bind on ephemeral loopback port, connect and data exchange passed; listener closed. | Local process networking only. No Minecraft server, external ingress or multiplayer claim. |
| ENV-01.20 | Display and Xvfb | FAIL | By 21:20:10: DISPLAY and WAYLAND_DISPLAY absent; no Xvfb/xvfb-run executable or installed Xvfb package. `xdpyinfo` present but exited 1. | No working display shown. Use CI with a verified display stack or separately authorized local acceptance for client rendering. |

**Tally (20 checks):** 15 PASS, 3 BLOCKED, 2 FAIL. Out-of-scope experiments are listed separately; they are not passes.

## Concurrency evidence

| Role | Non-secret marker | UTC observation |
|---|---|---|
| Writer / repository / integration | `WRITE-B-211850` | Started 21:18:50; independently performed Git operations at 21:19:30–46 and was still active at the 21:22:07 reporting cutoff. Final publication and verification necessarily follow this cutoff. |
| Read-only OS, resources and tools | `ENV01B-RES-211916` | 21:19:16–21:20:23; primary probes 21:19:41–21:20:06. |
| Read-only network and runtime | `NET-B-211923Z` | 21:19:23–21:20:10; metadata GETs 21:19:56–59 and TCP follow-up by 21:20:09. |

All three intervals intersect from **21:19:23 through 21:20:10 UTC (47 s)**. The technical readers did not publish or modify the report. The subsequent persistence check was a new turn and is not part of the overlap.

## Remote recovery and handoff

1. A native push of the local report commit was attempted, not merely simulated. It could not authenticate. The authenticated GitHub connector created the reviewed blob, tree and one-parent commit, then updated **only** `research/env-01-b` with the expected old SHA and without force. Before that update the returned blob and full tree IDs were compared to the local object IDs.
2. At 21:21:38 a fresh, isolated Git clone had local HEAD equal to `git ls-remote` for B: [checkpoint `0fe7ef23ed723335b3e12e2b8062d0984bbb63d5`](https://github.com/UserTxmi/Bedrock2Java/commit/0fe7ef23ed723335b3e12e2b8062d0984bbb63d5). The complete tree ID matched, report bytes compared equal, and the baseline diff contained only `docs/env/B.md`. This is independent remote recovery, not proof that the native CLI push succeeded.
3. **PR capability PASS:** `UserTxmi` opened [draft PR #2](https://github.com/UserTxmi/Bedrock2Java/pull/2), head `research/env-01-b`, base `research/env-01`; the response reported draft, open, not merged. The final delivery gives the independently verified final remote SHA outside this file to avoid self-reference.
4. **Next decision:** retain the managed cloud for repository inspection, metadata probes and small Java/Python checks. Use the authenticated API for scoped report publication unless native Git credentials are separately arranged. Before a separately authorized TECH-01, select and pin the target game, JDK and Gradle, then validate full dependency resolution, headless build and server/client tests on an appropriately equipped cloud or CI runner. Stage approval, actual Gradle resolution, any Minecraft run and VM-restart persistence remain **untested**.
