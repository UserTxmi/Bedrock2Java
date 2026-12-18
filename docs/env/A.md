# ENV-01-A · DOT 01

**Status: IN_PROGRESS (publication checkpoint).** Assessment date: 2026-12-18, UTC. This is an environment assessment, not stage acceptance. No integration or TECH-01 work was performed.

- **Baseline:** `888a7ca5d3bddc158d686c53aa51ee5cc454389b`; existing head `research/env-01-a`; integration target `research/env-01`. Both remote refs equaled the baseline at 21:16:40. An authenticated read also resolved each ref to that SHA.
- **Actor:** GitHub connector authenticated as `UserTxmi`. Bare HTTPS reads of this public repository do not prove authentication. The cloud shell did not have a working GitHub CLI login. Git commit authorship and authenticated GitHub identity are distinct.
- **Environment:** DOT 01's managed cloud only. Worker selection requested and accepted for all three direct workers: `gpt-6.2-astra`, reasoning effort `max` (not High/Ultra). This is launch-configuration evidence, not hardware/backend attestation. No recursive delegation.
- **Method:** One writer and two independent read-only research roles. Only `docs/env/A.md` is eligible for staging; local probes use private disposable paths outside the checkout. No system installation, game build, CI changes, or access to the director's computer.

## Results

Times are UTC on 2026-12-18. PASS means only the stated operation was demonstrated. BLOCKED denotes an unavailable prerequisite or measurement; FAIL denotes an attempted capability that did not meet the stated criterion.

| Check | Capability | State | UTC · Sanitized experiment / observation | Impact and alternative |
|---|---|---|---|---|
| ENV-01.01 | Distribution | PASS | 21:16:49–21:17:11 · `/etc/os-release`: Debian GNU/Linux 13 (trixie). | Linux environment; no Windows inference. |
| ENV-01.02 | Architecture | PASS | 21:16:49–21:17:11 · `uname -m`: x86_64. | Select compatible Linux tools. |
| ENV-01.03 | CPU availability and quota | BLOCKED | 21:16:49–21:17:11 · `nproc` and online processors: 9; affinity 0–8. Unified cgroup membership, but no visible cgroup mount/quota file. | Visible CPUs are not 9 guaranteed cores. Obtain the scheduler quota or measure workload later. |
| ENV-01.04 | RAM and container limit | BLOCKED | 21:16:49–21:17:11 · `/proc/meminfo`: total 10,206,448 KiB; available 9,603,312 KiB at sample. No container limit file was visible. | Do not treat visible memory as a guaranteed container allowance; use conservative concurrency or a specified CI runner. |
| ENV-01.05 | Free workspace storage | PASS | 21:16:49–21:17:11 · `df -B1 .`: 19,866,894,336 bytes available of 20,957,446,144 at measurement. | Point-in-time space; recheck before large downloads. |
| ENV-01.06 | JRE and JDK | FAIL | 21:16:49–21:17:37 · Runtime OpenJDK 21.0.13.1+2; no `javac` launcher on PATH (127), no launcher, `jar`, or `lib/ct.sym` in java.home. The compiler module built a disposable class with no release option; `java -cp` printed its expected marker. Source-file launch with explicit `--source 21` failed: release version 21 not supported. | A JVM and limited compiler functionality work; a complete JDK/release toolchain is not established. Use a pinned full JDK in cloud or CI for future build tests. |
| ENV-01.07 | Gradle or wrapper | FAIL | 21:16:49–21:17:37 · `gradle --version` exited 127. Baseline tree contained no gradlew, wrapper JAR/properties or Gradle settings/build files. | No Gradle build or dependency graph was run. Provide a pinned wrapper/distribution in a separately authorized phase. |
| ENV-01.08 | Python | PASS | 21:16:49–21:17:28 · Python 3.12.16 executed a calculation (2 + 2 = 4). | Suitable for bounded probes. |
| ENV-01.09 | Git | PASS | 21:16:40–21:17:05 · Git 2.56.1: remote ref lookup, single-branch clone, object and worktree operations succeeded. | Shell write authentication is a separate check, not implied. |
| ENV-01.10 | Authenticated repository read and base | PASS | 21:16 · Connected GitHub account returned `UserTxmi`; read AGENTS.md, environment protocol and A.md at the exact SHA. Git HTTPS separately confirmed both refs and the clone HEAD. Initial A.md blob: `f03b4e074efe75b55183e0f0b400f060423fbeaf`. | Authenticated connector and public Git read both demonstrated, not shell write permission. |
| ENV-01.11 | Isolated branch push and remote recovery | BLOCKED | 21:17:46 · `git push --dry-run` to the assigned ref exited 128: could not read Username; terminal prompts disabled. | Native HTTPS shell authentication missing. Authenticated connector publication and independent remote recovery pending at this checkpoint. |
| ENV-01.12 | Maven Central metadata | PASS | 21:17:02 · HTTPS GET of `repo.maven.apache.org/maven2/org/slf4j/slf4j-api/maven-metadata.xml`: 200, 3,887 bytes; XML coordinates and versions validated. | Metadata via proxy only; no transitive resolution or JAR download. |
| ENV-01.13 | Fabric Maven metadata | PASS | 21:17:02 · HTTPS GET of `maven.fabricmc.net/net/fabricmc/fabric-loader/maven-metadata.xml`: 200, 9,509 bytes; XML coordinates and versions validated. | Fabric metadata reachable; Loom/Fabric compilation was not tested. |
| ENV-01.14 | Minecraft dependency metadata | PASS | 21:17:02 · HTTPS GET of `piston-meta.mojang.com/mc/game/version_manifest_v2.json`: 200, 283,077 bytes; parsed release and version entries. | Manifest only. No game assets, library graph or game runtime verified. |
| ENV-01.15 | Scoped tool installation | PASS | 21:17:36 · Installed a locally created harmless executable with `install -m 700` into a temporary private prefix; its expected marker was returned. | Demonstrates scoped installation, not package downloads, full toolchains or system installation. |
| ENV-01.16 | Separate Git worktree | PASS | 21:17:05 · `git worktree add --detach` in the isolated clone; distinct Git directory, identical base HEAD, identical A.md blob. | Separate checkout usable without touching another remote branch. |
| ENV-01.17 | Concurrent delegation observed | PASS | 21:16:07 · Two workers observed running; 21:16:29 · all three direct workers observed running in the same snapshot. See independent intervals below. | Three concurrent launched workers, not proof of unused capacity or three simultaneous builds. |
| ENV-01.18 | Persistence across sessions | PASS | 21:17:05 → 21:17:45 · Writer stored a harmless marker in private scratch. After completing its first turn, the network worker reattached to the same cloud host in a subsequent turn, opened a fresh shell and read the identical SHA-256. | Same-host cross-turn persistence only. Reboot, replacement hosts and long-term retention not tested; recover tracked work from Git. |
| ENV-01.19 | Local loopback | PASS | 21:17:07 · IPv4 TCP listener on `127.0.0.1:0`: bind, connect, accept, exchange marker/ACK, close. | Not an external service or a Minecraft server test. |
| ENV-01.20 | Display and Xvfb | FAIL | 21:17:07–21:17:16 · DISPLAY unset; Xvfb and xvfb-run absent from PATH and standard locations; xdpyinfo exists. | No usable shell display demonstrated. Use configured headless CI or separately authorized graphical acceptance; game client UNTESTED. |

## Evidence and recovery

- Worker markers: **A-WRITER** (Git, scratch tests, report and publication) observed running by 21:16:07 and still working at 21:17:59; **A-REQ/A-TOOLS** (requirements, resources, toolchain) 21:16:06–21:17:28; **A-NET** (metadata, loopback, display) 21:16:27–21:17:16. A-NET's separate persistence turn: 21:17:34–21:17:45. The three-way overlap includes 21:16:29, independently confirmed by the coordinator's live worker-state snapshot.
- Each HTTPS response was read with a 10-second timeout and 2 MiB size limit. Direct shell resolver calls returned EAI_AGAIN for all three hosts while proxied HTTPS succeeded. SHA-256 prefixes in table order, ENV-01.12–14: `25c85978e007536b`, `37ad303050042333`, `c0109981c28bc3dc`.
- Marker digest (not its path or contents): `c12fd0931c9d3085516350942d6b9516f4a4fc52ec2887cd762270e2489e9610`.
- PR capability is separate from native push. At this checkpoint no draft PR has been asserted; only one against `research/env-01` is authorized. Final remote SHA and verified PR URL belong in the external handoff.

## Recommendation

Git-based remote recovery and the actual publication route must be distinguished from public clone access. For a later, separately approved TECH-01, select a pinned full JDK, Gradle wrapper, and game/Fabric versions, then test artifact resolution and a build on a documented runner. Route graphics to a suitable CI runner or director acceptance. No target/version was selected or build, game test or TECH-01 run started here.
