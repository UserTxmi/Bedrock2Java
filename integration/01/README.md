# D137 · first private E01 installation

This Linux x64 experiment composes immutable sources outside its publication checkout. It neither merges the section branches nor changes e01/v1. The only payload here is a development recipe and separate test callers. See the [report](../../docs/stages/01/integration/REPORT.md) and [D108 ledger](../../docs/stages/01/integration/CHECKS.tsv).

## Verify and compose, before bootstrap

Use a fresh Git clone from the approved remote, verify the integration PR/ref and all four pinned commits/trees against the director's handoff, and run the following as the private workspace owner. If any expected ref changed, stop without rewriting it. No global Git settings or tokens. `RECIPE` is the verified integration checkout; the composition is a different temporary worktree, never pushed.

```sh
set -eu
umask 077
RECIPE=$(pwd -P)
H="$RECIPE/integration/01"
W=$(mktemp -d)  # choose a private development volume with sufficient capacity
python3 -B "$H/compose.py" "$RECIPE" "$W/src"
```

The staging index for the disposable worktree names tree `ff9e72ec346c9bce33a851f2b47c7d1bd9bb1879` *before* harness/bootstrap. Its HEAD remains the base by design. The recipe rejects non-disjoint deltas, unexpected totals, tree, modes, vector hashes or on-disk BAT bytes. Its negative control changes only a disposable copy.

## Pin and install (development downloads only)

Follow [TOOLS](../../docs/stages/01/TOOLS.md). Network is allowed only to provision trusted development inputs before the disconnected check. Never download product originals for this experiment. Use a new private development prefix; do not import previous build outputs, user settings or Gradle caches.

```sh
export JAVA_HOME="$W/jdk" GRADLE_USER_HOME="$W/gradle" TZ=UTC
mkdir -m 700 "$JAVA_HOME" "$GRADLE_USER_HOME"
curl --fail --location --proto '=https' 'https://github.com/adoptium/temurin25-binaries/releases/download/jdk-25.0.5.1%2B2/OpenJDK25U-jdk_x64_linux_hotspot_25.0.5.1_2.tar.gz' -o "$W/jdk.tgz"
curl --fail --location --proto '=https' 'https://services.gradle.org/distributions/gradle-9.8.2-bin.zip' -o "$W/gradle.zip"
(cd "$W"; printf '%s\n' '760f91b22c3efc9bd1b64ff950598231be82928cc807e30691a0e7a2995a62c0  jdk.tgz' '21bd5da2de49b642904077f38c0efdc7778e92b3ed0889392dca61b97e389607  gradle.zip' | sha256sum -c -)
tar -xf "$W/jdk.tgz" --strip-components=1 -C "$JAVA_HOME"
export PATH="$JAVA_HOME/bin:/usr/bin:/bin"
cd "$W/src"
python3 gradle/bootstrap.py
python3 gradle/bootstrap.py --offline
D="$GRADLE_USER_HOME/wrapper/dists/gradle-9.8.2-bin/8wepis63pzuhrlfaiy04bagwu"
mkdir -p "$D"; cp "$W/gradle.zip" "$D/gradle-9.8.2-bin.zip"
guard() { env -i TZ=UTC HOME="$W" JAVA_HOME="$JAVA_HOME" GRADLE_USER_HOME="$GRADLE_USER_HOME" PATH="$PATH" PYTHONDONTWRITEBYTECODE=1 python3 "$H/netbuild.py" "$@"; }
guard ./gradlew --offline --version
guard java gradle/HostProbe.java
guard ./gradlew --offline --no-daemon -Pdelivery=true check
INSTALL="$W/production"                # must not exist; outside source and recipe
env -i TZ=UTC HOME="$W" PATH="$PATH" JAVA_HOME="$JAVA_HOME" GRADLE_USER_HOME="$GRADLE_USER_HOME" PYTHONDONTWRITEBYTECODE=1 \
  python3 "$H/assemble.py" "$W/src" "$INSTALL"
```

`assemble.py` executes `:app:installPrivate :analysis:jar :bedrock:jar :build-adapter:jar :fabric:jar` with the new destination. It appends just the four section module JARs and the locked JavaPoet JAR to A's stock production distribution; no common Gradle files or module dependencies change. The 11-JAR allowlist, both launchers, four embedded Gradle resources, four C catalog locks/269 unique entries, launcher modes and classpath uniqueness are checked before handoff. The canonical installation fingerprint hashes sorted UTF-8 lines of `SHA256  relative/path\n`; it is not a JAR or signature. Keep installation bytes private. For final repeat, create a second fresh composition and destination, supply only the verified development inputs and use `check --rerun-tasks` before assembly.

`netbuild.py` gives Gradle its own loopback-only network namespace; it verifies namespace separation and no external interface/route before bringing up *only* that namespace's loopback for local Gradle IPC. The installed launcher is instead tested with no live external network in a minimal mount view. Neither wrapper changes C's own build capsule. No host isolation means no fallback to unrestricted execution.

## Real installation, detached checks and product gate

```sh
EXAMPLES="$W/src/examples"
CASE=$(mktemp -d /tmp/d137-case.XXXXXXXX); mkdir -m 700 "$CASE/empty" "$CASE/out"
OBS="$W/observer"; mkdir -m 700 "$OBS"
javac -proc:none -cp "$INSTALL/lib/*" -d "$OBS" \
  "$H/ProviderProbe.java" "$H/PositiveGate.java" \
  "$W/src/build-adapter/src/test/java/org/bedrock2java/e01/adapter/HostEvidence.java"
# The observer directory is mounted only for explicit standalone observations.
det() { python3 -B "$H/detached.py" --jdk "$JAVA_HOME" --install "$INSTALL" --case "$CASE" "$@"; }
det -- probe
det --observer "$OBS" -- observe ProviderProbe
# Fresh provider-removal control: copy the installation except analysis.jar, not an in-place deletion.
python3 - "$INSTALL" "$W/no-analyzer" <<'PY'
import shutil, sys
shutil.copytree(sys.argv[1],sys.argv[2],ignore=shutil.ignore_patterns('analysis.jar'))
PY
# Expected code 1 / PROVIDER-001; no destination is created.
if python3 "$H/detached.py" --jdk "$JAVA_HOME" --install "$W/no-analyzer" --case "$CASE" -- \
  launch convert --input /case/incoming --output /case/out/result --mode strict --offline; then exit 1; else test "$?" = 1; fi
python3 -B "$H/tests/crossings.py" matrix --launcher "$H/detached.py" --examples "$EXAMPLES" --jdk "$JAVA_HOME" --install "$INSTALL"
```

For **positive** operation the director must supply a qualified private host and an already available catalog-complete product cache. A verified Java/JDK and bundled catalog *definitions* do not satisfy either prerequisite. Validate the actual intended operating context, not just the build host:

```sh
# Gate 1: actual fixed harmless C capsule probe. A nonzero status stops positive runs.
det --observer "$OBS" -- observe org.bedrock2java.e01.adapter.HostEvidence probe
# Gate 2: checks JDK, exact owner-only/disjoint paths, and all 269 original file lengths and bytes in-place.
# Place pre-existing authorized originals ONLY at "$CASE/out/.b2j-cache-v1" before calling;
# if absent, do not fill or fetch them. No verification code belongs to the installed lib directory.
det --observer "$OBS" -- observe org.bedrock2java.e01.adapter.PositiveGate /case/empty /case/out
```

On this cloud the *native* C HostEvidence probe was blocked; no second positive attempt was made. A separate negative check verified an empty supplied private cache returned the expected precondition failure. Our no-checkout wrapper is sufficient for the observed negatives; it is **not** proof that nested C containment can be created. On a future, authorized, physically offline private Linux VM with no checkout or personal profile mounted, operator-provisioned operating roots and verified system ownership, the same gate classes can run directly using `java -cp "$OBS:$INSTALL/lib/*" ...` under the same production identity. Use only a deployment for which C's **unchanged** host probe actually succeeds; never disable its namespace checks. A native or nested failure remains BLOCKED.

After both prerequisites pass on the *actual* operating context, prepare/verify fresh renamed examples using the [matrix runbook](tests/README.md). Start with Lima stack 12; if reference evidence demands a verified real JAR and the gate fails, stop that path. Inspect static bytes only: no loading the mod, no game, no downloads or binary publication. Keep actual CLI, independent pass-through observation and controlled simulations separate.

## Targeted simulations (not a production result)

```sh
cd "$W/src"; guard ./gradlew --offline --no-daemon :app:packageTestProviders
python3 -B "$H/simulated.py" "$W/src" "$JAVA_HOME" "$INSTALL" "$W/src/app/build/test-only/section-a-test-providers.jar"
```

This uses only a disposable copy with injected providers. It checks a rehashed receipt missing one required property; a late generated failure; actual SIGINT with a waiting backend; and competing launcher processes. Original installation and existing result are hashed before/after. It is not a historical product campaign, Loom run, or acceptance test.
