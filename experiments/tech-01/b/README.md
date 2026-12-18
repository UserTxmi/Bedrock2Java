# TECH-01 B · Bedrock input to v1 payload

This experiment reads **one unpacked synthetic behavior/resource pack pair** and yields a two-file interchange payload. It is a converter CLI, **not a playable Minecraft mod**. The input never supplies scripts, build logic, code generation templates or answers. Do not put untrusted processes in the same writable output parent.

## Build and run (Linux x86-64)

At the repository root, choose a private cache **outside the working tree**. The first build needs HTTPS access; keep that cache to rebuild without fetching. The bootstrap verifies the exact tool archives and Java libraries in [build-lock.json](build-lock.json). Nothing is installed globally.

```sh
repo="$PWD"
section="$repo/experiments/tech-01/b"
cache="$(mktemp -d)"
out="$(mktemp -d)"
cd "$section"
python3 build.py --cache "$cache" --probe
python3 build.py --cache "$cache" --offline --probe
export JAVA_HOME="$cache/jdk-25.0.5.1+2"
converter="$section/build/libs/converter.jar"
"$JAVA_HOME/bin/java" -jar "$converter" \
    "$repo/docs/research/TECH-01/shared/cases/ruby/input" "$out/payload"
```

Exit 0 means `payload/item.json` and `payload/icon.png` were published together. The JSON has exactly `schema`, `id`, `name`, `maxStackSize`, `icon`, and `sha256`. The icon contains the original bytes from the resolved atlas reference. Missing referenced PNGs produce exit **2**, the frozen rejection JSON on stdout and diagnostics on stderr, without clobbering preexisting files. Other errors exit nonzero with a different diagnostic. Supply the BP/RP **input directory**, not a case directory, expected directory, archive or JAR.

## Reproduce verification

Use a clean worktree at the candidate commit. On Linux x86-64, bubblewrap user namespaces, system libseccomp, Python 3.11+ (with tarfile data filtering), unzip and a private scratch parent are required. From the section directory above, the first command provisions only the B-pinned cache; the second is a provisioned, offline replay:

```sh
python3 build.py --cache "$cache" --verify
python3 build.py --cache "$cache" --offline --verify
```

Each call runs Gradle 9.8.2 offline with `--rerun-tasks compileTestJava check build`. `check` executes
the parser comparison and the typed-domain main programs. The standard JUnit-style `test` task is
intentionally skipped: no JUnit engine is declared, and that task is **not** evidence. Check the individual
`PASS` lines from `jsonProbe` and `domainProbe`. The command then executes the JavaPoet descriptor
(including generated-source compilation and round trips), audits the actual JAR, and runs the frozen
black-box regressions in mandatory isolation. It checks non-empty per-case results and fails on a missing
oracle boundary or other unsuccessful evidence. Gson and JavaPoet are test-only, not in the converter.
`--probe` runs the parser comparison alone and is **not** full verification.

**Additional required R1 profile regression from the assembled round** (run after both builds above;
the profile checks are separate from the original five suites):

```sh
python3 -B tests/r1_profile.py --jdk "$JAVA_HOME" --jar "$converter" \
    --cases "$repo/docs/research/TECH-01/shared/cases"
```

The profile runner and black-box verifier use only a copied input, the selected JDK, the CLI and a private
output parent for the actual conversion. They do not fall back to an unrestricted JVM.

See [B1: tools, versions and notices](research/B1.md), [B2: typed model and in-memory tests](research/B2-domain.md), [B3/B6: isolated black-box harness](tests/README.md), [B4: bounded parsing and atomic output](research/B4.md), [B5: JavaPoet descriptor](research/javapoet/README.md) and the [section verification report](REPORT.md). JavaPoet is used by its own test only. The PR contains reproducible sources and evidence, not a published release. Only B was assembled: game build, downstream emission, multiplayer, graphics, Windows and manual acceptance are not established.

[R1 disposition, including the independent review](research/R1.md) · [Optional exact valid-PNG byte-cap replay](research/R1-exact-png.md).
