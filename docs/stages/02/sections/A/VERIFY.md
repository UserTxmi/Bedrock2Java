# Reproduce the A4 R3 checks

Use the private non-root Linux capsule in the runbook below. Start from the frozen baseline for the comparison or from the reviewed R3 section for the final gates. Use a new clean source export, a verified private development cache and an empty external installation parent. Do not mount profiles or credentials. Do not enable network for tested code. Before both gates confirm that examples and the JVM temporary root are on qualified stores.

```sh
python3 gradle/bootstrap.py --offline
java gradle/HostProbe.java
./gradlew --offline --no-daemon --version
./gradlew --offline --no-daemon -Psection=A :app:inspectBase
./gradlew --offline --no-daemon -Psection=A -Pdelivery=true --rerun-tasks check
./gradlew --offline --no-daemon -Psection=A :app:installPrivate :app:packageInspectTestProviders \
    :app:packageTestProviders "-PinstallDir=$NEW_PARENT/tool"
```

The full gate includes `R3NameBindingTest` (11 intact, 12 independently incomplete visible projections) and `R3AssignmentBudgetTest` (six positive, cancellation, expiry and assignment controls). They reuse R2RoleSamples and Samples; the expected bytes are made *before* Command is invoked. To replay only these classes on **corrected** code:

```sh
./gradlew --offline --no-daemon -Psection=A -Pdelivery=true :app:test --rerun-tasks \
    --tests '*R3NameBindingTest' --tests '*R3AssignmentBudgetTest'
```

For the historical comparison, overlay only the R3 test controls in a fresh, pinned R2 checkout, never R3 production classes. Run only `R3NameBindingTest.intact` or the default two intact launcher cases. Do not run the incomplete-input controls on the preceding implementation.

**Detached stock launcher.** Package just the temporary synthetic ports and the two fixture families outside the distribution. Use the detached, no-route, unprivileged bwrap invocation below with the read-only production destination at `/tool`. The private control directory at `/controls` contains *only* the script and its separate synthetic JAR. Its `run` makes a disposable copy of the installation for the injected ports, snapshots all inputs, and invokes `/tmp/.../tool/bin/bedrock2java inspect --input INPUT --output NEW` from outside the checkout. There is one Reader and one Reporter marker per case.

```sh
# Build namespace only (after the full gate); private staging outside the production destination:
cp app/tests/inspect_r3_names.py "$CONTROLS/"
python3 -B app/tests/inspect_r3_names.py pack app/build/classes/java/test "$CONTROLS/roles.jar"
# In the detached capsule, first line for the legitimate baseline; second on the corrected tree only:
python3 -B /controls/inspect_r3_names.py run /tool /controls/roles.jar
python3 -B /controls/inspect_r3_names.py run /tool /controls/roles.jar --corrected
```

Verify the exact 12 production entries against [INSTALLED.SHA256](INSTALLED.SHA256) before and after. Keep fixture binaries separate. For independent process controls and the frozen E01/inspect suite, use the four section commands in the historical runbook below; use a foreground shell so real SIGINT is observable. [Measurements](REPORT.md) · [hashes](R3-FINGERPRINTS.tsv).

---

## Historical R2 and earlier section records

# E02-A · reproduce A4 R2

Use the private non-root Linux x64 setup below. Provision the exact pinned tools, then disconnect external routes. Keep the wrapper and Gradle cache outside the published changes; use a new exported source and a new external installation each time.

```sh
python3 gradle/bootstrap.py
java gradle/HostProbe.java
./gradlew --no-daemon --version
python3 gradle/bootstrap.py --offline
./gradlew --offline --no-daemon -Psection=A :app:inspectBase
./gradlew --offline --no-daemon -Psection=A -Pdelivery=true --rerun-tasks check
./gradlew --offline --no-daemon -Psection=A :app:installPrivate :app:packageInspectTestProviders \
    :app:packageTestProviders "-PinstallDir=$NEW_PARENT/tool"
```

The two primary gates are independent. Reproduce just the role cases on the corrected candidate with JUnit (do not run the incomplete suite on old code):

```sh
./gradlew --offline --no-daemon -Psection=A -Pdelivery=true :app:test --rerun-tasks \
    --tests '*R2RoleBindingTest' --tests '*DetachedAddressTest' --tests '*DeclarationBudgetTest'
```

The fixture rebuilds the single changed string in frozen synthetic BLUE_BYTES, length, SHA-256, Inventory/Report and JSON. Human projections are built separately, not mined from Command output. Each incomplete case changes only the log and escaped HTML, retaining the same Report and JSON objects/content. The tests invoke the real Command, check both port counters, every result byte, the full input/prior output inventory and absence of staging. Intact-only baseline: overlay only the two R2Role test sources on a clean R1 copy and run the three intact methods; do not overlay production classes.

For the separate process checks use the detached launcher capsule and four frozen Python commands below, with the fresh install read-only, two fixture JARs mounted separately, and no checkout/home or external route. The supplemental F9/SM/FE launcher observation used a temporary SPI built from the same test vectors and checked every output against the independently prepared triplet; hashes and callback observations are in [the report](REPORT.md). That private SPI is not a shipped Reader or Reporter.

---

## Historical R1 and initial section records

# E02-A · R1 verification

Use the non-root private mounts and no-external-network development capsule described below, with an independent external installation destination. Run the infrastructure gate separately from the delivery gate:

```sh
python3 gradle/bootstrap.py --offline
java gradle/HostProbe.java
./gradlew --no-daemon --version
./gradlew --offline --no-daemon -Psection=A :app:inspectBase
./gradlew --offline --no-daemon -Psection=A -Pdelivery=true --rerun-tasks check
./gradlew --offline --no-daemon -Psection=A :app:installPrivate :app:packageInspectTestProviders \
  :app:packageTestProviders "-PinstallDir=$NEW_PARENT/tool"
```

The 50 added JUnit rows are in `DeclarationProjectionTest`, `DeclarationBudgetTest`, `BoundEdgeReceiptTest`, `InspectComponentLimitTest` and `InspectVirtualBudgetTest`. Only the six benign component-length cases were intentionally run on both the original and patched host; unknown/contradictory report cases are **forward regressions on the corrected receipt boundary**. The two independent R4 builds tested the same scoped subtrees, not sibling code.

In the detached launcher capsule below, add only read-only mounts of the frozen synthetic examples (`/examples`) and the *test-only* controls. Never put the fixture JARs in the production distribution. With those mounts the section controls are:

```sh
python3 -B /controls/inspect_installed.py /tool /controls/inspect-a-controls.jar
E01_LONG_CONTROL=1 python3 -B /controls/installed_cli.py /tool /controls/section-a-test-providers.jar /examples
python3 -B /controls/installed_findings.py /tool /controls/section-a-test-providers.jar /examples
python3 -B /controls/installed_capture_guidance.py /tool /controls/section-a-test-providers.jar /examples
```

A complete product or game campaign is neither required nor authorized. See [R1 before/after](https://github.com/UserTxmi/Bedrock2Java/blob/6704dbd3c3ec10f5c07cbde4d18caf9590059513/docs/stages/02/sections/A/CHECKS.tsv), [report](REPORT.md), and [manifest](INSTALLED.SHA256).

---

## Original section setup and launcher recipe

# E02-A · Reproduce the section checks

Use a disposable, operator-owned, non-root Linux x64 cloud workspace. Use only the frozen synthetic fixtures. Do not run game, server, conversion-build, workflow or integration tasks. Do not attach personal profiles or add-on data. These commands apply to the section revision being reviewed, not to B or C.

## Development setup

Use a clean checkout with real Git file modes on a qualified ext or tmpfs store. Pick a *new* private temp directory on a qualified store. Check actual mounts: two bind mounts can refer to the same device but have different mount IDs. Do not weaken the host to make a test pass.

```sh
umask 077
BASE=e00c435e4c8c9ac47fd0d2ef1002af607599a1b4
git merge-base --is-ancestor "$BASE" HEAD
git diff --exit-code "$BASE" -- contracts conformance examples vectors gradle/inspect.lock
stat -f -c '%T' examples "${TMPDIR:-/tmp}"
id -u
export GRADLE_USER_HOME="$(mktemp -d)"
# JAVA_HOME is the private Temurin 25.0.5.1+2 from ../../TOOLS.md and E01's tool register.
export PATH="$JAVA_HOME/bin:$PATH"
python3 gradle/bootstrap.py
java gradle/HostProbe.java
./gradlew --no-daemon --version
python3 gradle/bootstrap.py --offline
```

Provision only the pinned development artifacts. Verify the Linux JDK archive (`760f91b22c3efc9bd1b64ff950598231be82928cc807e30691a0e7a2995a62c0`) and Gradle ZIP (`21bd5da2de49b642904077f38c0efdc7778e92b3ed0889392dca61b97e389607`) before use. Here the verified distribution was preseeded in the private wrapper cache. All 11 locked artifacts, including the wrapper JAR in the disposable checkout, were verified. No system installation, dependency update, signature claim or game assets.

## Offline Gradle gates

Run under a private, physically loopback-only network namespace. A verified JDK, checked-out source, private Gradle cache and (only for installation) an empty installation parent are the only project mounts. Use a private temp filesystem, clear the environment and do not mount the operator account. The frozen `integration/01/netbuild.py` is a development sandbox helper, not an integration run. A temporary local copy in the measured setup made the *inner* build process non-root:

```sh
# All paths are on this disposable cloud host; keep the helper OUTSIDE the source tree.
AUX="$(mktemp -d)"
python3 - "$AUX/devbox.py" <<'PY'
import pathlib, sys
s = pathlib.Path('integration/01/netbuild.py').read_text()
a = "'--unshare-user','--unshare-pid'"
assert s.count(a) == 1
pathlib.Path(sys.argv[1]).write_text(s.replace(a, "'--unshare-user','--uid','1000','--gid','1000','--unshare-pid'"))
PY
python3 "$AUX/devbox.py" sh -ec 'test "$(id -u)" != 0; df -T /src/examples /tmp; cat /proc/net/route'
# On the pristine base worktree, also provision the verified wrapper there:
python3 "$AUX/devbox.py" ./gradlew --offline --no-daemon -Psection=A :app:inspectBase
# On the candidate worktree:
python3 "$AUX/devbox.py" ./gradlew --offline --no-daemon -Psection=A -Pdelivery=true check --rerun-tasks
PARENT="$(mktemp -d)"
python3 "$AUX/devbox.py" ./gradlew --offline --no-daemon -Psection=A :app:installPrivate \
  :app:packageInspectTestProviders "-PinstallDir=$PARENT/tool"
```

The internal namespace UID above corresponds to the observed non-root cloud account. The external mount roots must be distinct, owned by the test account, and mode 0700. Verify the source and output identities again on another host. The bootstrap and wrapper setup need network if their pinned development inputs are absent; Gradle `--offline` does not provision the wrapper. If containment, permissions, or filesystem prerequisites differ, record the block and stop; do not relax them.

## Installed command, no checkout

Copy only `app/tests/inspect_installed.py` and `app/build/test-only/inspect-a-controls.jar` to a private control directory; keep the production distribution separate. Run from a fresh empty working directory with the following no-route, no-profile layout (within a private, qualified Linux deployment):

```sh
CONTROLS="$(mktemp -d)"
cp app/tests/inspect_installed.py "$CONTROLS/probe.py"
cp app/build/test-only/inspect-a-controls.jar "$CONTROLS/controls.jar"
unshare --user --map-root-user --net -- bwrap --unshare-user --uid 1000 --gid 1000 \
  --unshare-pid --unshare-ipc --die-with-parent --new-session --cap-drop ALL --clearenv \
  --ro-bind /usr /usr --symlink usr/bin /bin --symlink usr/lib /lib --symlink usr/lib64 /lib64 \
  --dev /dev --proc /proc --tmpfs /tmp --ro-bind "$CONTROLS" /controls \
  --ro-bind "$PARENT/tool" /tool --ro-bind "$JAVA_HOME" /jdk \
  --setenv JAVA_HOME /jdk --setenv HOME /tmp --setenv PATH /jdk/bin:/usr/bin:/bin \
  --setenv TZ UTC --setenv LANG C.UTF-8 --chdir /tmp -- \
  python3 -B /controls/probe.py /tool /controls/controls.jar
```

The actual operator entry is `bin/bedrock2java inspect --input INPUT --output NEW`. The harness invokes that launcher, and separately the same installed Main at `-Xmx256m`. Only a temporary copy receives the test-only B/C providers. In that copy a deliberately invalid conversion service descriptor proves the inspector does **not** resolve E01. The production distribution remains unchanged, contains no test classes and does not pretend to implement the sibling ports. The harness checks fixtures and all three outputs byte-for-byte as well as missing/duplicate inspection providers and occupied destinations. For section-level archive controls see `InspectInputTest`, `InspectZipPolicyTest` and frozen `ExchangeTest.delivery`; for deterministic arbitration between processes see `InspectPublicationTest`. All system-level tests use empty synthetic directories and inert data.
