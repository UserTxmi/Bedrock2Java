# ENV-01-C · DOT 03

**Status: IN_REVIEW** (assessment complete; draft for the director, no merge). **14 PASS · 3 FAIL · 3 BLOCKED.** Observed 2026-12-18 UTC. Cloud computer only. No TECH-01, project compilation, merge, CI change or other section work.

- Repository: `UserTxmi/Bedrock2Java`. Director's frozen base: `888a7ca5d3bddc158d686c53aa51ee5cc454389b`.
- Existing head `research/env-01-c` and PR base `research/env-01` both resolved to that SHA before any write. No open matching PR was found. No branch was created.
- Worker model requested: GPT Astra 6.2 Max. Control plane selected `gpt-6.2-astra`, reasoning effort `max`, for all three workers. This is launch evidence, not independent inspection of model weights.
- Checked `AGENTS.md`, this brief, `ENV-01.md` and the linked decisions, workflow, engineering, test and security guides at the frozen base. Only `docs/env/C.md` is in the write scope.

## Capability checks

One state per row. A mixed row is marked FAIL for a known missing required component, or BLOCKED when the required limit/operation could not be established. A passing metadata test is deliberately narrower than dependency resolution.

| Check | Capability | State | Sanitized evidence | Impact and alternative |
|---|---|---|---|---|
| ENV-01.01 | Distribution and version | PASS | `/etc/os-release`: Debian GNU/Linux 13 (trixie). | Scope these results to this cloud image. |
| ENV-01.02 | CPU architecture | PASS | `uname -m`: `x86_64`. | Use x86-64 toolchains; other architectures not tested. |
| ENV-01.03 | Available CPUs and quota | BLOCKED | `nproc`/`getconf`: 9; affinity 0–8. No readable CPU cgroup mount/limits; JVM reported no platform metrics. | Nine logical CPUs visible, not a guaranteed CPU quota. Measure future CI/build loads. |
| ENV-01.04 | Memory and container limit | BLOCKED | `/proc/meminfo`: 10,206,448 KiB total; 9,606,200 KiB available at sample. AS/RSS process limits unlimited; no observable memory cgroup quota. | Snapshot only; hard provider memory limit unknown. Use conservative worker/heap limits. |
| ENV-01.05 | Free workspace storage | PASS | `df` on workspace: 19,866,877,952 bytes available of 20,957,446,144 bytes. | Snapshot, not a reserved cache budget. |
| ENV-01.06 | JRE and JDK | FAIL | OpenJDK 21.0.13.1. Disposable Java source ran; embedded `jdk.compiler/com.sun.tools.javac.Main` compiled a class and `java -cp` ran it (printed `ENV-JAVA-OK=7`). `javac --version` exit 127; `--release 21` via the module exit 2, `lib/ct.sym` absent. | Runtime and minimal compilation work. No complete command-line JDK/release toolchain demonstrated. Provision a full pinned JDK in cloud or CI. |
| ENV-01.07 | Gradle or wrapper | FAIL | `gradle --version` exit 127. No executable in PATH or examined system, SDKMAN or wrapper-cache locations (21:23:28Z); frozen Git tree contains no wrapper, wrapper JAR/properties or Gradle build files. | No distribution/version pinned; did not install an arbitrary Gradle or resolve a project. Supply an approved compatible wrapper/JDK in TECH-01. |
| ENV-01.08 | Python | PASS | Python 3.12.16 executed arithmetic; stdlib also validated network metadata. | Available for bounded auxiliary checks. |
| ENV-01.09 | Git | PASS | `git --version`: 2.56.1. Fresh HTTPS clone of assigned branch and detached worktree both returned the base SHA. | Native read/checkout work; authenticated push is a separate check. |
| ENV-01.10 | Authenticated repository read and base | PASS | GitHub connector authenticated as `UserTxmi` and fetched all three assigned documents by the exact SHA. Repository public. Git `ls-remote` independently returned the same base for both requested refs. | Connector identity verified; public CLI reads alone are not proof of authentication. No separate DOT identity verified. |
| ENV-01.11 | Isolated branch push and remote verification | BLOCKED | Real `git push origin HEAD:refs/heads/research/env-01-c` exit 128: no HTTPS username available without prompting. `gh api user` indicated no login. Connector fast-forward and native readback succeeded independently (handoff). | Native authenticated push is blocked in this shell. The verified API route does not prove CLI push rights or independent credentials for three workers. |
| ENV-01.12 | Maven Central metadata | PASS | HTTPS GET, HTTP 200; parsed XML for `org.junit.jupiter:junit-jupiter-api`, 115 versions, 4,101 bytes. | Metadata works; no Gradle graph resolution or build inferred. |
| ENV-01.13 | Fabric Maven metadata | PASS | HTTPS GET, HTTP 200; parsed XML for `net.fabricmc:fabric-loader`, 255 versions, 9,509 bytes. | Metadata works; no pinned loader or artifact build tested. |
| ENV-01.14 | Mojang metadata / Minecraft dependency access | PASS | HTTPS GET version manifest v2, HTTP 200; parsed JSON, located `latest.release` among 936 versions, 283,077 bytes. | Metadata only. No game binary, library graph, assets or target download; defer to TECH-01. |
| ENV-01.15 | Scoped tool installation | PASS | Created a harmless local script; `install -m 0700` into a private scratch prefix and executed it → `ENV01C-scoped-tool-ok` (21:20:36Z). Independent temp-prefix install also succeeded. | No global install, package registry or administrative access inferred. |
| ENV-01.16 | Separate Git worktree | PASS | `git worktree add --detach <scratch> <base>`; independent HEAD matched base, `git ls-files --error-unmatch docs/env/C.md` succeeded. | Isolated tracked checkout; did not add another branch or update remote refs. |
| ENV-01.17 | Observed concurrent delegation | PASS | Three distinct direct workers were reported running together at about 21:19:40Z. Independent markers/timestamps and overlapping task activity below. | Observed three, no recursion. Not a claim of dedicated cores, simultaneous CPU instructions or continued availability. |
| ENV-01.18 | Persistence across sessions | PASS | Writer created a mode-0600 synthetic marker at 21:20:18Z; in a subsequent worker turn, after reattaching the same cloud, the reader computed the same SHA-256 at 21:20:54Z (`5e072927…84c1a9`). | Demonstrates same-machine persistence across worker turns, not restart, suspension, re-provisioning or disaster recovery. Git recovery checked separately. |
| ENV-01.19 | Loopback listener | PASS | Ephemeral `127.0.0.1:0` listener; connected, accepted and read a synthetic marker; both ends closed (21:20:11Z). | Local TCP only; no public ingress or running Minecraft server demonstrated. |
| ENV-01.20 | Display and Xvfb | FAIL | `DISPLAY`/`WAYLAND_DISPLAY` unset; `xdpyinfo` exit 1. `Xvfb`/`xvfb-run` unavailable in PATH; standard locations checked. | No shell display/game client verified. Use CI with Xvfb or separate future acceptance. No personal computer used. |

### Observation windows and evidence

All times below are UTC on 2026-12-18. These are direct worker task intervals, not inferred model parallelism:

| Worker marker | Start | End / checkpoint | Work observed |
|---|---|---|---|
| `C-WRITE` | 21:19:11 | 21:22:52 checkpoint; handoff continued | Opened repository at base, cloned C, tested worktrees and created persistence marker. |
| `C-REQ-LECTURA` | 21:19:15 | 21:20:47 | Read the directives; measured resources and toolchains (21:19:47–21:20:34). |
| `C-RED-RUNTIME` | 21:19:38 | 21:20:24 | Performed HTTPS/format and loopback/display checks (21:20:06–21:20:24). |

The common interval was **21:19:38–21:20:24 (46 s)**. The coordinator also observed all three in the running state at ~21:19:40. The later persistence read was a new turn of the same reader, not a fourth worker.

Network probes used bounded HTTPS GETs (12 s timeout, 1.5 MB cap), parsed the returned body and checked the expected coordinates/JSON relationship. Exact URL and SHA-256 of bytes as observed; upstream metadata can change:

- `https://repo.maven.apache.org/maven2/org/junit/jupiter/junit-jupiter-api/maven-metadata.xml` · `071ff614eb46a4207054f2ba04199b488251c41151e3b0f958cb10a726daf8aa`
- `https://maven.fabricmc.net/net/fabricmc/fabric-loader/maven-metadata.xml` · `37ad3030500423339a0e3558fb641bce93944da0657ada7e11772bf4f1887eeb`
- `https://piston-meta.mojang.com/mc/game/version_manifest_v2.json` · `c0109981c28bc3dca2790ebd751521c88d773b998c581f1288fe9ecb1cc093c5`

## Handoff

- **Git write transport:** Native CLI push was attempted on the actual report commit and failed before authentication (exit 128), not a rejection by branch protection. The GitHub connector authenticated as `UserTxmi` supplied the alternative: created the reviewed blob, tree and single-parent commit, then advanced only `research/env-01-c` with the expected old SHA and `force=false`. The locally staged tree equalled the API tree; no token was copied to the shell.
- **Recovery:** First remote checkpoint `cd095c6178c9ce09577dd2669457c9168ea8c179`. Writer HEAD = `git ls-remote` for the exact C ref. A fresh isolated single-branch clone recovered that HEAD; `cmp` matched the report byte for byte (SHA-256 `4c9e0570ea5d64f7146e4da0fce5910ae5014743b62dc22db7e2361c31a851fa`). Base-to-checkpoint diff: only `docs/env/C.md`. Observed 21:22:52Z. The final handoff commit's SHA is verified externally, not self-embedded.
- **Draft PR rights: PASS.** [PR #3](https://github.com/UserTxmi/Bedrock2Java/pull/3) was created at 21:23:01Z as `UserTxmi`, then read back: open, draft, not merged. Base `research/env-01` ← head `research/env-01-c`; the PR file list contained only `docs/env/C.md`. No integration branch or main update.
- **Not tested:** hard provider quotas, machine persistence after restart/re-provisioning, a complete JDK + Gradle build, target artifacts/graph resolution, Minecraft client/server or simultaneous independent authenticated Git pushes. No target was pinned at the base. A local harmless Java probe, a loopback socket and successful metadata fetches are not substitutes for these tests.
- **Next decision:** For a separately approved TECH-01, pin the target and a complete JDK/Gradle wrapper; verify dependency resolution and compilation in cloud or CI. Use graphics-enabled CI or later director acceptance for the client. Provision least-privilege Git credentials or explicitly accept the connector route before relying on parallel writes. No TECH-01 work was started.
