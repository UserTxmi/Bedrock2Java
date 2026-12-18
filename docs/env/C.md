# ENV-01-C · DOT 03

**Status: IN_REVIEW** · Observed 2026-12-18 UTC. Cloud computer only. No TECH-01, project compilation, merge, CI change or other section work.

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
| ENV-01.07 | Gradle or wrapper | FAIL | `gradle --version` exit 127. `git ls-tree -r --name-only <base>`: no Gradle wrapper, wrapper JAR/properties or Gradle build files. | No Gradle build tested. Supply an approved compatible wrapper/JDK in TECH-01; do not infer compatibility. |
| ENV-01.08 | Python | PASS | Python 3.12.16 executed arithmetic; stdlib also validated network metadata. | Available for bounded auxiliary checks. |
| ENV-01.09 | Git | PASS | `git --version`: 2.56.1. Fresh HTTPS clone of assigned branch and detached worktree both returned the base SHA. | Native read/checkout work; authenticated push is a separate check. |
| ENV-01.10 | Authenticated repository read and base | PASS | GitHub connector authenticated as `UserTxmi` and fetched all three assigned documents by the exact SHA. Repository public. Git `ls-remote` independently returned the same base for both requested refs. | Connector identity verified; public CLI reads alone are not proof of authentication. No separate DOT identity verified. |
| ENV-01.11 | Isolated branch push and remote verification | BLOCKED | Native HTTPS `git push --dry-run` to the exact C ref: could not read Username with terminal prompts disabled; `gh api user` reported no CLI login. | Read access does not grant Git transport write access. Testing the authenticated connector as an alternative; see handoff. |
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
| `C-WRITE` | 21:19:11 | 21:20:54 or later | Opened repository at base, cloned C, tested worktrees and created persistence marker. |
| `C-REQ-LECTURA` | 21:19:15 | 21:20:47 | Read the directives; measured resources and toolchains (21:19:47–21:20:34). |
| `C-RED-RUNTIME` | 21:19:38 | 21:20:24 | Performed HTTPS/format and loopback/display checks (21:20:06–21:20:24). |

The common interval was **21:19:38–21:20:24 (46 s)**. The coordinator also observed all three in the running state at ~21:19:40. The later persistence read was a new turn of the same reader, not a fourth worker.

Network probes used bounded HTTPS GETs (12 s timeout, 1.5 MB cap), parsed the returned body and checked the expected coordinates/JSON relationship. Exact URL and SHA-256 of bytes as observed; upstream metadata can change:

- `https://repo.maven.apache.org/maven2/org/junit/jupiter/junit-jupiter-api/maven-metadata.xml` · `071ff614eb46a4207054f2ba04199b488251c41151e3b0f958cb10a726daf8aa`
- `https://maven.fabricmc.net/net/fabricmc/fabric-loader/maven-metadata.xml` · `37ad3030500423339a0e3558fb641bce93944da0657ada7e11772bf4f1887eeb`
- `https://piston-meta.mojang.com/mc/game/version_manifest_v2.json` · `c0109981c28bc3dca2790ebd751521c88d773b998c581f1288fe9ecb1cc093c5`

## Handoff

This is the first documentation checkpoint. Publishing, isolated remote recovery and draft-PR rights are not inferred from reported repository permissions. The final handoff will record those operations only after observation.

For a separately approved TECH-01, pin the target/toolchain and demonstrate a full JDK + Gradle dependency resolution and build in cloud/CI first. Use graphics-enabled CI for client checks or later director acceptance. Do not rely on direct parallel Git pushes without an authenticated transport or an explicitly accepted connector recovery route.
