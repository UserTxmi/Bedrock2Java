# D124 · Isolated integration reproduction

Linux x86-64 only. This procedure is a research trial, not TECH-01 acceptance. Run inside an explicitly authorized private cloud environment with sufficient disk and a real JDK. Do not open a listener, run a client/server, accept license terms, use CI, change system permissions or run a game. Treat input as data. There is no merge of A/B/C, no published binary and no implicit permission to alter any remote branch.

## Inputs and integrity

Use Git 2.x, Python 3.11+ (tarfile data filters for B), Bash, coreutils, curl, Linux user namespaces, bubblewrap and system libseccomp. Acquire the full public repository, including the exact SHA objects in `INPUTS.json`, using ordinary read-only Git or the existing GitHub connector. Verify the repository owner and target and compare current refs and the three draft PRs against the pins; do not silently replace a pin. No formal GitHub approval is inferred from the internal review records. Check the branch/event restrictions of **all** live workflow files and the default/base/head contents before any authorized publication. No new Actions run is part of this procedure. Keep the rehearsal repos, state, raw logs, tool archives, Gradle homes, generated projects, game dependencies and binaries private.

Set the following absolute paths in the same shell, replacing explicit placeholders. `HARNESS` is the published integration directory at the revision whose runnable files match the attestation in REPORT.md. Keep `LAB` available on interruption; each command below refuses a pre-existing trial output. Do not blindly restart writes or reuse an unverified output. Use a new root for a full retry. Do not set these variables to a home directory or a path writable by others.

```bash
set -euo pipefail
umask 077
LAB="$(mktemp -d)"
REPO="$LAB/objects"
git clone --no-checkout https://github.com/UserTxmi/Bedrock2Java.git "$REPO"
BASE=341a36ad1bb246c83429bcca4e02ef14f1eb56ef
A=f1f3bd81569df217b52a86488924b0d6a15c6ed9
B=fa116df7fdfb2ef325357de69bac20e0cb05573a
C=f4da03d517f14aa7b281793851d9c8a78de83f92
HARNESS=/absolute/path/to/verified/experiments/tech-01/integration
for s in a b c; do
  case "$s" in a) pin=$A;; b) pin=$B;; c) pin=$C;; esac
  git -C "$REPO" merge-base --is-ancestor "$BASE" "$pin"
  git -C "$REPO" worktree add --detach "$LAB/$s" "$pin"
  (cd "$LAB/$s/docs/research/TECH-01"; printf '%s  %s\n' \
    87c62275256cc298555b201bcface3a5ef96ab2c3ef1571da22e73cbaa3a1eea SHA256SUMS | sha256sum -c -; sha256sum -c SHA256SUMS)
done
```

## I1 · Standalone, before overlay

For A follow its full `experiments/tech-01/a/RUNBOOK.md` Linux section from `$LAB/a`: verify the exact Temurin Linux x64 archive, extract into an empty private prefix, select its `bin`, and verify the pinned wrapper files, Java/Javac/Jar versions, `--release 25` class/JAR and three builds. The recorded run used the full runbook. For a fresh repeat with a previously verified identical Temurin, the component wrapper below performs the same three build/verification cycles; never prewarm the *cold* Gradle home. `D124_USE_CLOUD_PROXY=1` is only for the documented existing cloud proxy/CA route. Leave it unset for direct HTTPS in a separately approved environment. Do not print proxy options, install new trust roots or disable TLS.

```bash
export JAVA_HOME=/absolute/private/path/to/verified/jdk
export PATH="$JAVA_HOME/bin:$PATH"
export D124_USE_CLOUD_PROXY=1   # only for this documented cloud route
export B_CACHE="$LAB/b-cache"  # B provisions/verifies its own identical JDK and seven pins
bash "$HARNESS/validate_components.sh" a "$LAB/a" "$LAB/a-standalone"
bash "$HARNESS/validate_components.sh" b "$LAB/b" "$LAB/b-standalone"
bash "$HARNESS/validate_components.sh" c "$LAB/c" "$LAB/c-standalone"
```

Separately test the host Java Unix-domain channel directly (no bind, listen or connect); running B intentionally denies sockets even where the host supports them.

```bash
cat >"$LAB/UnixProbe.java" <<'JAVA'
public class UnixProbe {
  public static void main(String[] args) throws Exception {
    try (var s = java.nio.channels.SocketChannel.open(java.net.StandardProtocolFamily.UNIX)) {
      System.out.println("OPEN " + s.isOpen());
    }
  }
}
JAVA
probe_rc=0
"$JAVA_HOME/bin/java" "$LAB/UnixProbe.java" || probe_rc=$?
printf 'Host AF_UNIX probe exit: %s\n' "$probe_rc"    # not a prerequisite for B -> C
```

Require B's five complete suites on both passes and the separate R1 profile, C's 59 and 40 criteria and both matching JAR hashes before crossing. Any mismatch in tool identity, sandbox, input or oracle access is a stop for the affected component. A replay of the D123 control is neither needed nor allowed.

## I2–I3 · Real input, unchanged components, no stale discovery

```bash
COMPOSITION="$LAB/assembled"
python3 -B "$HARNESS/assemble.py" "$REPO" "$COMPOSITION"
# 120 Git entries; subtree aae5e5196819d1ad07f48adfdd61e82e2b96fb73.
bash "$HARNESS/validate_components.sh" a "$COMPOSITION" "$LAB/a-composed"
bash "$HARNESS/validate_components.sh" b "$COMPOSITION" "$LAB/b-composed"
export C_SEED_CACHE="$LAB/c-standalone/deps"   # optional; both SHA-256 pins checked anew
bash "$HARNESS/validate_components.sh" c "$COMPOSITION" "$LAB/c-composed"
CONVERTER="$COMPOSITION/experiments/tech-01/b/build/libs/converter.jar"
EMITTER="$LAB/c-composed/emitter.jar"
sha256sum "$CONVERTER" "$EMITTER"
python3 -B "$HARNESS/cases.py" --composition "$COMPOSITION" --java-home "$JAVA_HOME" \
  --converter "$CONVERTER" --emitter "$EMITTER" --out "$LAB/generation"
```

Assembly uses a detached worktree and a separate Git index, not a merge, clone of a section into the integration branch or archive overlay. Git restores executable modes and applies the base `.gitattributes` for the Windows launchers. `cases.py` copies only a single input to a neutral directory and calls the original B isolation helper for both a positive/negative read-and-socket preflight and the actual Java converter. Only B's private output directory is writable by B; it does not see the C project. Only an actual zero exit and verified two-file payload allow the emitter to read that unchanged payload. The verifier, **not** B, compares oracles. C's successful output is verified as **GENERATED**, never relabeled COMPILED. The five success receipts reside in a private `admissions.json`; no downstream discovery by scanning previous directories. Missing is rejected twice, including the path of a real earlier successful conversion. Its previous real payload and project are compared byte-for-byte before/after. Do not create a dummy mod to test preservation.

## I4 · Exact Loom build and static inspector

```bash
python3 -B "$HARNESS/build_projects.py" --composition "$COMPOSITION" \
  --admissions "$LAB/generation/admissions.json" --jdk "$JAVA_HOME" \
  --cache "$LAB/loom-cache" --work "$LAB/loom-measurements" --evidence "$LAB/loom-evidence.json" --cloud-proxy
```

Omit `--cloud-proxy` when reproducing later in an authorized environment with direct network access. For a single valid run, add `--case ruby-1` (or `ruby-2`, `azure-1`, `azure-2`, `ruby-stack5`) and regenerate the cases in fresh roots each time. The dispatcher accepts only explicitly admitted successes, compares the verified content with I3, and guards the entire exact template/URL/distribution pin before calling a wrapper. It records Linux elapsed seconds, exit, cache and sampled process-tree RSS via the unchanged A helper. The Gradle home begins empty for each project's first attempt. Commands are `./gradlew --no-daemon --console=plain clean build` twice, then `./gradlew --offline --no-daemon --console=plain clean build` in that project's provisioned cache. Offline is not network isolation. Do not keep repeating the same diagnosed host limitation or claim that unexecuted phases failed. On a successful build the dispatcher retains the actual production JAR **privately** before the next clean, verifies its bytes, and calls the pinned `c/tests/InspectModJar.py PRODUCTION_JAR REAL_PAYLOAD`; its exact entry set must pass. Never patch a generator, inspector or Loom for this trial. If Loom fails, preserve the real generation evidence, the nonzero exit and the minimal cause. Neither fallback JARs nor the separate D123 control qualify.

## Readback, limits and interruption recovery

The report separates authored harness, source trees, actual receipts, the first measured runnable revision and evidence-only final delta. The trial does not accept TECH-01, begin E01 or deliver a redistributable game artifact. Windows, authenticated client, dedicated server, reconnect and multiplayer are not exercised. Recover from a fresh Git clone using INPUTS.json and exact Git objects; recheck the 27 frozen entries. A locally interrupted build may leave a partial output; do not include it in admissions. Start its replay in fresh private roots, preserve failed receipts and resume only when the same gates pass. Never overwrite a concurrent branch update or silently weaken isolation.
