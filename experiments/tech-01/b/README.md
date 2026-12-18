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

From the section directory above, on Linux with bubblewrap, libseccomp and standard Python 3 available:

```sh
python3 -B tests/artifact.py "$converter"
python3 -B tests/blackbox.py --jdk "$JAVA_HOME" --jar "$converter" \
    --cases "$repo/docs/research/TECH-01/shared/cases"
```

See [B1: tools, versions and notices](research/B1.md), [B2: typed model and in-memory tests](research/B2-domain.md), [B3/B6: isolated black-box harness](tests/README.md), [B4: bounded parsing and atomic output](research/B4.md), [B5: JavaPoet descriptor](research/javapoet/README.md) and the [section verification report](REPORT.md). JavaPoet is used by its own test only. The PR contains reproducible sources and evidence, not a published release. Only B was assembled: game build, downstream emission, multiplayer, graphics, Windows and manual acceptance are not established.
