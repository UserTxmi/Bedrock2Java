# D139 · first-hand Spanish reports, no product build

This Linux x64 procedure installs the three **real** providers from the five immutable refs in the [integration record](../../docs/stages/01/integration/INTEGRATION.md). It is **not** another section fix or a positive product-build campaign. A new development build of the application is required; the converter may generate an editable project but must stop at the empty private cache. Do not run host/product qualification probes, fetch game inputs, run Loom, start a server or use private deliveries. [D137's commands at their original commit](https://github.com/UserTxmi/Bedrock2Java/tree/dd9afc252cc5bf823f0ac05e82bbf548b828e417/integration/01) are historical only.

## Recover, compose and provision

Use the existing integration branch from the approved origin. Reconcile the remote, draft/base, complete trees, expected parents, visible events and automatic-workflow triggers before writes and again before publication. An unexpected change is a stop; do not replace the branch. Fetch only the four required section/base refs if they are not in the private clone. No Git merge or global configuration is needed.

```sh
set -eu
umask 077
RECIPE=$(pwd -P)                   # verified task/01-integration checkout
H="$RECIPE/integration/01"
W=$(mktemp -d)                     # private filesystem, outside RECIPE; allow sufficient space
python3 -B "$H/compose.py" "$RECIPE" "$W/src"
mkdir -m 700 "$W/jdk" "$W/gradle" "$W/install-root"
export JAVA_HOME="$W/jdk" GRADLE_USER_HOME="$W/gradle" TZ=UTC
export PATH="$JAVA_HOME/bin:/usr/bin:/bin" PYTHONDONTWRITEBYTECODE=1
```

The reconstructed Git index must equal `ef8089e71d26eda7d10dff1cbcce272e648eb607` **before** adding any ignored tools. Checks include all 278 file modes, 26 fixture digests, the expected failure of an altered disposable copy, executable POSIX launcher, and a complete CRLF BAT on disk corresponding to the LF blob. Do not put a harness or module copy in the publication tree.

Provide **only** the reviewed development inputs in [TOOLS](../../docs/stages/01/TOOLS.md): set `JDK_ARCHIVE` and `GRADLE_ZIP` to the pinned archives and `DEV_JARS` to the directory containing the six Maven JARs named by `gradle/e01.lock`. No project JAR, previous build, user profile, pre-populated Gradle user home or game catalog is an input. The wrapper JAR can be extracted from the **verified development ZIP**. The following example uses an already provisioned set, as in the measured run:

```sh
: "${JDK_ARCHIVE:?pinned development tar.gz}" "${GRADLE_ZIP:?pinned development zip}" "${DEV_JARS:?pinned development JAR directory}"
printf '%s  %s\n' 760f91b22c3efc9bd1b64ff950598231be82928cc807e30691a0e7a2995a62c0 "$JDK_ARCHIVE" \
  21bd5da2de49b642904077f38c0efdc7778e92b3ed0889392dca61b97e389607 "$GRADLE_ZIP" | sha256sum -c -
tar -xf "$JDK_ARCHIVE" --strip-components=1 -C "$JAVA_HOME"
D="$GRADLE_USER_HOME/wrapper/dists/gradle-9.8.2-bin/8wepis63pzuhrlfaiy04bagwu"
mkdir -p "$D" "$GRADLE_USER_HOME/b2j"; cp "$GRADLE_ZIP" "$D/gradle-9.8.2-bin.zip"
cd "$W/src"
python3 - "$GRADLE_ZIP" "$DEV_JARS" "$GRADLE_USER_HOME/b2j" <<'PY'
import hashlib, io, sys, zipfile
from pathlib import Path
archive, artifacts, target = map(Path, sys.argv[1:])
for row in Path('gradle/e01.lock').read_text().splitlines():
    if not row or row.startswith('#'):
        continue
    digest, name = row.split()
    if name == 'gradle/wrapper/gradle-wrapper.jar':
        with zipfile.ZipFile(archive) as release:
            with zipfile.ZipFile(io.BytesIO(release.read('gradle-9.8.2/lib/plugins/gradle-wrapper-main-9.8.2.jar'))) as plugin:
                data = plugin.read('gradle-wrapper.jar')
        out = Path(name)
    else:
        out = target / Path(name).name
        data = (artifacts / out.name).read_bytes()
    if hashlib.sha256(data).hexdigest() != digest:
        raise SystemExit('Development input mismatch: ' + out.name)
    with out.open('xb') as f:
        f.write(data)
PY
guard() { python3 -B "$H/netbuild.py" "$@"; }
guard python3 gradle/bootstrap.py --offline
guard ./gradlew --offline --no-daemon -Pdelivery=true check --dry-run
guard ./gradlew --offline --no-daemon -Pdelivery=true check
INSTALL="$W/install-root/production"           # new leaf; parent must be private, empty, dedicated
python3 -B "$H/assemble.py" "$W/src" "$INSTALL"
```

Review the ordinary task graph and tests at the exact pins: development Java compilation and tests only. No operator evidence tasks. The tested empty-cache Backend branch stops in offline preparation **before** external tool execution. `netbuild.py` verifies a new loopback-only network namespace, then runs in a cleared environment with new PID, IPC and mount views, only the source and private Gradle home writable, read-only JDK and OS tools, private tmpfs, and an empty external destination parent only for `:app:installPrivate`. No readable home, personal settings or credentials. If a required check is unsupported, stop the affected path rather than removing isolation.

The installer reuses A's `:app:installPrivate` and runs `:analysis:jar :bedrock:jar :build-adapter:jar :fabric:jar`. Only the fresh B/C module closure and verified JavaPoet dependency supplement A's launcher. New checks compare each internal JAR entry and its bytes with the corresponding production class/resource outputs, exclude test resources/classes including B's Spanish oracles, verify uniqueness, lock files and all wrapper resources. A separate ServiceLoader call corroborates the declarations. The scripts never add a provider to production or edit a Gradle dependency.

## Use the new installation, outside the checkout

```sh
CASE=$(mktemp -d /tmp/d139-check.XXXXXXXX); mkdir -m 700 "$CASE/out"
cd "$W"
python3 -B "$H/compile_observer.py" "$JAVA_HOME" "$INSTALL" "$W/classes" "$H/ProviderProbe.java"
python3 -B "$H/detached.py" --jdk "$JAVA_HOME" --install "$INSTALL" --case "$CASE" -- probe
python3 -B "$H/detached.py" --jdk "$JAVA_HOME" --install "$INSTALL" --case "$CASE" --observer "$W/classes" -- observe ProviderProbe
# This 'probe' checks only our detached mount/environment shape; it is NOT C's HostEvidence or a product gate.
python3 - "$INSTALL" "$W/no-analyzer" <<'PY'
import shutil, sys
shutil.copytree(sys.argv[1],sys.argv[2],ignore=shutil.ignore_patterns('analysis.jar'))
PY
rc=0; omission=$(python3 -B "$H/detached.py" --jdk "$JAVA_HOME" --install "$W/no-analyzer" --case "$CASE" -- \
  launch convert --input /case/incoming --output /case/out/result --mode strict --offline 2>&1) || rc=$?
test "$rc" -eq 1; printf '%s\n' "$omission" | grep -q PROVIDER-001; test ! -e "$CASE/out/result"
python3 -B "$H/tests/crossings.py" matrix --launcher "$H/detached.py" --examples "$W/src/examples" \
  --jdk "$JAVA_HOME" --install "$INSTALL"
```

[Sixteen cases, observer and oracles](tests/README.md). Each child sees private `/tmp`, one case mount with disjoint input/output subdirectories and empty output-parent cache, a read-only install/JDK and OS tools. The ordinary CLI never receives the caller or oracle. The observer is separately compiled with `-proc:none` in its own filesystem/network namespace. Only the trusted parent reads the published historical digest ledger. Safe example paths in this recipe are not input paths included in diagnostic text.

For four separate simulations only, build the fixture from the same source; never install it in the production directory:

```sh
cd "$W/src"; guard ./gradlew --offline --no-daemon :app:packageTestProviders
cd "$W"; python3 -B "$H/simulated.py" "$W/src" "$JAVA_HOME" "$INSTALL" \
  "$W/src/app/build/test-only/section-a-test-providers.jar"
```

Each simulation uses a throwaway distribution with injected Analyzer/Backend. The receipt omission, late failure, signal and writer arbitration are **not** positive conversions by the real providers. See the [D139 report](../../docs/stages/01/integration/REPORT.md) and [per-criterion results](../../docs/stages/01/integration/D139-CHECKS.tsv).
