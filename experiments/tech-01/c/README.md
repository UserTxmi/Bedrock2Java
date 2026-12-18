# TECH-01 C · Fabric emission and real mod verification

**Result: partial validation, draft for review.** Two editable, independently generated projects
produced different mod JARs in a stock Gradle Java harness against the real target classes.
The headless Fabric Loader test loaded each JAR, invoked its actual common entrypoint and observed
registration and real item stack behavior. **The unmodified Loom builds did not complete on this
cloud. No running client, dedicated server or playable experience was verified.**

## What is here

- [Control and pinned toolchain](control/README.md) · [exact versions, sources, licenses, receipts, measurements and hashes](evidence/C1-C4.md)
- [Java emitter: build, inputs and exact command](emitter/README.md) · [59 CLI assertions and parser comparison](emitter/RESULTS.md)
- [Alternative compilation and packaging procedure](tools/plain-java/README.md) · [archive inspector](tests/InspectModJar.py)
- [Runtime protocol and private-server/client handoff](RUNTIME.md) · [runtime measurements and regression](evidence/C5.md)
- [Independent generator review](evidence/C6-emitter-review.md) · [compiler and runtime review](review/c6-control-runtime.md)

### Reproduce without relying on another section

From a clean checkout of the section commit select this directory as `SECTION` and use separate
empty private output roots. Confirm the frozen inputs with `(cd docs/research/TECH-01 && sha256sum -c SHA256SUMS)`
from the **repository root**. Follow the control runbook to provision the verified full JDK, add
`JAVA_HOME/bin` to PATH and set a private `GRADLE_USER_HOME`. Use no shared project caches or input scripts.

```sh
# Absolute paths; NEW and outputs must be private and not exist beforehand.
SECTION="$REPO/experiments/tech-01/c"; CASES="$REPO/docs/research/TECH-01/shared/cases"
mkdir -m 700 -- "$NEW"
bash "$SECTION/emitter/build.sh" "$SECTION/control" "$NEW/emitter.jar"
python3 "$SECTION/emitter/tests/EmitterTest.py" "$NEW/emitter.jar" "$CASES"
for c in ruby azure; do
    java -jar "$NEW/emitter.jar" "$CASES/$c/expected/payload" "$NEW/$c"
    (cd "$NEW/$c" && ./gradlew --no-daemon --console=plain clean build)
    # On this cloud the preceding Loom command failed during configuration: report it.
    # To test the independent alternative use tools/plain-java/README.md, never relabel it Loom.
done
```

For a warm Loom run use the very same cache and `./gradlew --offline --no-daemon clean build`.
For registration use the fallback JAR with the exact command in [RUNTIME.md](RUNTIME.md).
The frozen Missing case has *no* payload. Its `TEXTURE-001` diagnostic is a **converter** oracle,
not a substitute success/failure message for this emitter. No A/B trial, no stage integration, no E01.

### Exact target and files

Experimental target: **Minecraft Java 26.3 release**, not a snapshot/pre-release. Mojang metadata
identifies `type=release` and published time `2026-09-15T11:23:02Z`. JDK Temurin
25.0.5.1+2-LTS Linux x64, Gradle 9.8.2, Loom 1.19.6, Fabric Loader 0.20.1 and Fabric API
0.169.0+26.3. JavaPoet 0.24.0 / Jackson Core 2.23.1 in the emitter only. Debian 13 x86_64,
9 visible CPUs; no provider quota assumed. The scope is the two synthetic expected payloads,
not arbitrary Bedrock add-ons, operating systems or versions.

| Artifact (outside tracked files) | SHA-256 |
|---|---|
| emitter.jar | `a3a91872138e463ea3446aa488af08369ff60676a98b9b1a801e11e2926335a8` |
| Ruby, alternative Gradle Java JAR | `2a9289c3e8fa9e2b12465c4d320b830b8733c4b76e9c7e9df46496fc0964131d` |
| Azure, alternative Gradle Java JAR | `feec861716b3ea70ca7f8b6a4e10763620f14f105c167a51f5bd98aae2057f24` |
| Mutated Ruby max=5, alternative Gradle Java JAR | `33cbd6a7490f9eefcbd11819e97f8a7bde33e6e3a22dd6f6a97b6cee0e57128e` |

## Section acceptance matrix · D108

**50 section criteria (R1 classification): 32 PASS / 1 FAIL / 6 BLOCKED / 11 UNTESTED.**
See the [R1 independent review and tested revisions](evidence/R1-review.md).
The [original matrix at `47cc5bb`](https://github.com/UserTxmi/Bedrock2Java/blob/47cc5bb7eb7f7be30f9786b14bab35ccc2ad3883/experiments/tech-01/c/README.md#section-acceptance-matrix--d108)
recorded **32 / 1 / 10 / 7** in the same order. R1 changes four status labels, not any
observed result: neither GameTest, singleplayer nor dedicated startup was invoked. A missing
prerequisite is not a blocked launch unless the launch was actually attempted. The display
and Loom attempts retain their original results. See the [runtime disposition](evidence/C5.md).
This is the count of the uniquely identified criteria below, **not** a sum of overlapping unit
test assertions, archive checks and independent replays. The linked component reports show those
finer results (including per-case assertions) and initial failures separately.

| Criterion | Observable | D108 | Evidence / limit |
|---|---|---|---|
| `base` | Frozen base is an ancestor of the recovered assigned branch | PASS | At start, both refs equalled `341a36ad1bb246c83429bcca4e02ef14f1eb56ef`; no existing section-C progress. |
| `integrity` | Frozen fixture/contract checksums match | PASS | 27/27 from the manifest directory; rechecked before handoff. |
| `C1/jdk` | Full JDK 25 compiles with release 25 | PASS | Temurin Linux x64 HotSpot 25.0.5.1+2, verified tarball; actual javac compiles. |
| `C1/wrapper` | Template wrapper matches Gradle and verifies its distribution | PASS | 9.8.2 wrapper and distribution SHA-256 in [C1/C4 evidence](evidence/C1-C4.md). |
| `C1/loom` | Pinned Loom artifact resolves | PASS | 1.19.6 loaded, publisher SHA-256 matched; no snapshot plugin. |
| `C1/graph` | Resolve full Loom production dependency graph | BLOCKED | Configuration hits AF_UNIX EPERM before full resolution. |
| `C1/control-loom` | Build an unchanged control using Loom | BLOCKED | Actual clean build rc=1 at Loom platform initialization, no control Loom JAR. |
| `C1/control-plain` | Build control via separate Gradle Java harness | PASS | Actual JDK 25/Gradle compilation against real game artifacts. |
| `C1/offline-loom` | Rebuild intact warmed control in Gradle offline mode | BLOCKED | Actual --offline attempt hits same platform probe; no claim of cache completeness. |
| `C2/package` | Build the executable emitter JAR | PASS | Independent second build from source/verified template produced identical SHA-256. |
| `C2/cli` | Pass all defined emitter black-box checks | PASS | 59/59, individually listed in [emitter results](emitter/RESULTS.md). |
| `C2/parser` | Compare two explicit v1 validation strategies | PASS | 7 samples × 2 parsers; PASS per cell in the comparison, not general JSON Schema support. |
| `C2/ruby` | Emit standalone editable Ruby project from the golden payload | PASS | New private directory; independent command exit 0. No converter used. |
| `C2/azure` | Emit standalone editable Azure project from the other payload | PASS | Independent output with different code, assets, label and stack. |
| `C2/missing` | Do not generate a project from the absent Missing payload | PASS | Fixture has only converter failure oracle, no consumable payload. Emitter rejected absent input; no converter diagnostic claimed. |
| `C3/display` | Use the existing host display | FAIL | xdpyinfo cannot open a display; DISPLAY and WAYLAND_DISPLAY unset. |
| `C3/xvfb` | Get the isolated Xvfb package with verified origin/integrity | PASS | Verified Debian Release and Packages → package digests, extracted in scratch. |
| `C3/graphics` | List a Vulkan software device without creating a surface | PASS | llvmpipe CPU 1.4.305 enumerated; no game rendered. |
| `C3/surface` | Create a private display suitable for a client | BLOCKED | Xvfb could not create local listener sockets with TCP disabled. |
| `C4/classpath` | Resolve verified real compilation inputs | PASS | 56 pinned game/Fabric/library artifacts; no stubs. See [C1/C4](evidence/C1-C4.md). |
| `C4/ruby-loom` | Build original emitted Ruby project with Loom | BLOCKED | Wrapper invoked; Loom 1.19.6 Unix-domain socket probe denied, exit 1. |
| `C4/azure-loom` | Build original emitted Azure project with Loom | BLOCKED | Different original project; same failure before compilation, exit 1. |
| `C4/ruby-compile` | Compile Ruby using real target APIs | PASS | Independent javac --release 25; then stock Gradle Java harness packaged it offline. |
| `C4/azure-compile` | Compile Azure using real target APIs | PASS | Same pinned inputs in a separate build, without Loom. |
| `C4/ruby-jar` | Inspect the compiled Ruby mod JAR | PASS | Seven expected files, matching resources/hash/entrypoint and Java 25 class. No game bytes. |
| `C4/azure-jar` | Inspect the compiled Azure mod JAR | PASS | Seven expected files, matching resources/hash/entrypoint and Java 25 class. No game bytes. |
| `C4/ruby-repeat` | Reproduce Ruby source, resources and fallback JAR in a different root | PASS | Byte-for-byte comparison across clean outputs. |
| `C4/azure-repeat` | Reproduce Azure source, resources and fallback JAR in a different root | PASS | Byte-for-byte comparison across clean outputs. |
| `C4/mutation` | Propagate changed stack through code and compiled JAR | PASS | Mutation from 16 to 5 without changing PNG; checked bytecode. |
| `C5/ruby-reg` | Register real Ruby via discovered production-JAR initializer | PASS | Initially absent; exact lookup after initialization in a real Fabric Loader/Knot JVM. |
| `C5/ruby-stack` | Observe Ruby max and split on real ItemStack | PASS | 16 and 16+1 at 21:57:28Z; not an inventory /give test. |
| `C5/azure-reg` | Register real Azure via discovered production-JAR initializer | PASS | Separate JVM. No client/server main or world; exact lookup. |
| `C5/azure-stack` | Observe Azure max and split on real ItemStack | PASS | 8 and 8+1 at 21:57:35Z. |
| `C5/mutation-reg` | Register the mutated Ruby artifact | PASS | Third JVM, same ID, independently mutated project/JAR. |
| `C5/mutation-stack` | Observe mutated stack limit and division | PASS | 5 and 5+1 at 21:57:42Z, no hardcoded fixture return. |
| `C5/server-gametest` | Run server GameTest in a suitable authorized setup | UNTESTED | Not invoked. Prerequisite: a suitable server test environment with licensing resolved by its owner. |
| `C5/client-gametest` | Run a graphical client GameTest | UNTESTED | Not invoked. Prerequisite: a working graphical surface for the authorized client test. |
| `C5/singleplayer` | Play and inspect translated item/icon and inventory in singleplayer | UNTESTED | No client/world or /give command was launched. Prerequisites: usable display and an entitled profile. |
| `C5/dedicated` | Start and load the mod on a private dedicated server | UNTESTED | No dedicated process was started. Prerequisite: private server environment with license resolved by its owner. |
| `C5/connection` | Perform an authenticated client join | UNTESTED | No licensed server/client session was started. |
| `C5/reconnect` | Disconnect and reconnect with quantities intact | UNTESTED | No game session; see [runtime protocol](RUNTIME.md). |
| `C5/restart` | Verify same-world inventory after dedicated-server restart | UNTESTED | No game world or server process. |
| `C5/two-clients` | Transfer item and observe synchronized inventories | UNTESTED | No two authorized clients. |
| `C6/emitter-review` | Independent generator/isolation review, additional independent valid case | PASS | C1 rebuilt the emitter at the same hash, inspected source/paths and validated an additional nested Unicode case; [review](evidence/C6-emitter-review.md). |
| `C6/independent-build` | Independent reconstruction of both mod artifacts | PASS | C2 used independent outputs/Gradle home, identical artifact hashes to C1. |
| `C6/independent-registry` | Independent replay of the real registry/max checks | PASS | C2 observed 16/8/5 in new JVMs; wrong expected maximum was detected, not accepted. |
| `Cross/parallel` | Observe three genuinely overlapping direct workers | PASS | UTC launch, progress and running snapshot, see provenance below; no recursive delegation. |
| `Cross/windows` | Run builds on Windows | UNTESTED | This section used only the assigned Debian cloud; no personal device. |
| `Cross/offline` | Replay using OS-enforced network isolation | UNTESTED | Gradle --offline is evidenced on fallback builds, not equivalent to network isolation. |
| `Cross/acceptance` | Director manual playable acceptance | UNTESTED | Reserved for the director; no E01, section merge or release. |

## Roles, concurrency, decision and handoff

All work took place on the same managed cloud, using independent Git branches/checkouts for
concurrent writers. Each worker was launched directly as **gpt-6.2-astra**, effort **max**;
the control-plane setting was observed, not independent measurement of a model's internals.
No recursive delegation. Times on 2026-12-18 UTC:

| Marker | Interval | Work |
|---|---|---|
| TECH-C1-PLATFORM | 21:49:02–21:57:31 | C1 target and Gradle, C4 direct builds/inspection, independent review of C2. |
| TECH-C2-EMITTER | 21:49:08–21:59:03 | C2 emitter and 59 cases, independent review of C1/C4/C5. |
| TECH-C3-GEN | 21:49:17–final Git handoff | C3 graphics/protocol, C5 registry/stack trials, C6 integration and sole publication authority. |

Three worker task windows intersected for **8 min 14 s (21:49:17–21:57:31)**; coordinator
also observed all three running at ~21:49:23 and received distinct progress/receipts.
No claim of simultaneous CPU instructions, nine-way concurrency or exclusive hardware.

**Dependency queue:** C1/C2/C3 researched in parallel; C4 after control + emitter were available;
C5 after protocol and independent case artifacts were inspected; C6 closed with independent
reviews and validation of the assembled section. The server licensing and
display blockers remain open; no substitute build or static inspectors override them.

**Pending control; separate authorization required.** On a compatible host supporting local Unix
sockets, test the unchanged control and each original emitted project with Loom **1.19.6**:
`./gradlew --no-daemon --console=plain clean build` and then the same command with `--offline`
and the warmed cache. Record toolchain, command, UTC, exit, hashes (if produced) and limitations.
Do not patch Loom or use a Gradle Java harness JAR in place of a Loom result. An OS-isolated,
network-denied replay is a separate check from the Gradle flag. The authorized R1 run starts
no new runner, client, server or GameTest and enables no CI. The graphics/entitlement and
private license-cleared server prerequisites are independent of the compiler control.

Initial section ref and target were both `341a36ad1bb246c83429bcca4e02ef14f1eb56ef`.
Publication uses only the existing `research/tech-01-c` ref, one parent per GitHub API commit,
even when a native CLI lacks credentials. Expected old ref + non-forced advance, local/remote
tree comparison and a fresh read-only clone protect against lost work and validate recovery.
Only `experiments/tech-01/c/` changes. Final SHA and draft-PR state are reported externally
so the final commit need not contain its own hash.
