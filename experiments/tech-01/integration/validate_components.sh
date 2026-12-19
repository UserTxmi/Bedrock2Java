#!/usr/bin/env bash
# Revalidate standalone stages in disjoint private roots; never use an expected payload for the crossing.
set -euo pipefail
umask 077
if [ "$#" -ne 3 ]; then echo 'usage: bash validate_components.sh a|b|c ABS_CHECKOUT ABS_NEW_WORK' >&2; exit 64; fi
part=$1 repo=$2 work=$3
[[ "$repo" = /* && "$work" = /* && ! -e "$work" && ! -L "$work" ]]
[[ "$(realpath "$repo")" = "$repo" && "$(realpath -m "$work")" = "$work" ]]
[[ "$work/" != "$repo/"* && "$repo/" != "$work/"* ]]
# Choose a new name under a private, stable directory owned by the operator.
[[ "$(stat -c %u "$(dirname "$work")")" = "$(id -u)" ]]
(( (8#$(stat -c %a "$(dirname "$work")") & 8#077) == 0 ))
mkdir "$work"
shared="$repo/docs/research/TECH-01"
( cd "$shared"; echo '87c62275256cc298555b201bcface3a5ef96ab2c3ef1571da22e73cbaa3a1eea  SHA256SUMS' | sha256sum -c -;
  sha256sum -c --quiet SHA256SUMS )
root="$repo/experiments/tech-01"
case "$part" in
  a)
    section="$root/a"; (cd "$section"; sha256sum -c --quiet SHA256SUMS)
    : "${JAVA_HOME:?supply the independently verified Temurin JDK from A/RUNBOOK.md}"
    export PATH="$JAVA_HOME/bin:$PATH" GRADLE_USER_HOME="$work/gradle-home"
    mkdir "$work/probe" "$GRADLE_USER_HOME"
    java -version; javac -version; jar --version
    javac --release 25 -d "$work/probe" "$section/probes/ReleaseProbe.java"
    jar --create --file "$work/probe.jar" --main-class ReleaseProbe -C "$work/probe" ReleaseProbe.class
    java -jar "$work/probe.jar"
    cp -R "$section/smoke" "$work/smoke"; cd "$work/smoke"
    sha256sum -c "$section/wrapper.SHA256SUMS"
    if [[ "${D124_USE_CLOUD_PROXY:-0}" == 1 ]]; then GRADLE_OPTS="$(python3 "$section/scripts/cloud-proxy-options.py")"; export GRADLE_OPTS; fi
    flags=(--no-daemon --no-build-cache --no-parallel --max-workers=2 --console=plain --dependency-verification=strict --rerun-tasks)
    for phase in cold warm offline; do
      extra=(); [[ "$phase" != offline ]] || extra+=(--offline)
      python3 "$section/scripts/measure_linux.py" --label "$phase" --record "$work/$phase.json" -- \
          ./gradlew "${flags[@]}" "${extra[@]}" clean build >"$work/$phase.log" 2>&1
      python3 "$section/scripts/verify_smoke.py" . >"$work/$phase-artifacts.json"
    done
    ;;
  b)
    : "${B_CACHE:?supply a dedicated B cache (empty for initial provisioning; already verified for the composition)}"
    cd "$root/b"
    python3 build.py --cache "$B_CACHE" --verify >"$work/online.log" 2>&1
    python3 build.py --cache "$B_CACHE" --offline --verify >"$work/offline.log" 2>&1
    python3 -B tests/r1_profile.py --jdk "$B_CACHE/jdk-25.0.5.1+2" --jar "$PWD/build/libs/converter.jar" \
       --cases "$shared/shared/cases" >"$work/profile.json"
    sha256sum "$PWD/build/libs/converter.jar"
    ;;
  c)
    : "${JAVA_HOME:?supply verified Linux JDK}"
    export PATH="$JAVA_HOME/bin:$PATH"
    export EMITTER_DEP_CACHE="$work/deps"
    mkdir "$EMITTER_DEP_CACHE"
    # Optional provisioning copies bytes only from an explicitly named private C cache;
    # build.sh independently checks both dependency SHA-256 values and all nine trusted template files.
    if [[ -n "${C_SEED_CACHE:-}" ]]; then
       cp "$C_SEED_CACHE/jackson-core-2.23.1.jar" "$C_SEED_CACHE/javapoet-0.24.0.jar" "$EMITTER_DEP_CACHE/"
    fi
    cd "$root/c/emitter"
    sh build.sh "$root/c/control" "$work/emitter.jar" >"$work/build.log"
    python3 -B tests/EmitterTest.py "$work/emitter.jar" "$shared/shared/cases" >"$work/original59.log"
    python3 -B tests/R1ProfileTest.py "$work/emitter.jar" "$shared/shared/cases" >"$work/r1.log"
    test "$(grep -c '^PASS ' "$work/original59.log")" -eq 59
    test "$(grep -c '^PASS ' "$work/r1.log")" -eq 40
    sha256sum "$work/emitter.jar" "$work/original59.log" "$work/r1.log"
    ;;
  *) echo 'unknown component' >&2; exit 64;;
esac
( cd "$shared"; sha256sum -c --quiet SHA256SUMS )
