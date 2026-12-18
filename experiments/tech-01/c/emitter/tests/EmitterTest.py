#!/usr/bin/env python3
"""Black-box checks against the actual installed CLI. No fixture is ever modified in place."""
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile

JAR, CASES = (Path(s).absolute() for s in sys.argv[1:3])
JAVA = str(Path(os.environ["JAVA_HOME"]) / "bin/java") if "JAVA_HOME" in os.environ else "java"
CHECKS = []

def check(condition, label):
    if not condition:
        raise AssertionError(label)
    CHECKS.append(label)
    print("PASS", label)

def run(*args):
    return subprocess.run([JAVA, "-jar", str(JAR), *map(str, args)], capture_output=True, timeout=15)

def hashes(path):
    return {p.relative_to(path).as_posix(): hashlib.sha256(p.read_bytes()).hexdigest()
            for p in sorted(path.rglob("*")) if p.is_file()}

def read(path):
    return json.loads(path.read_text(encoding="utf-8"))

def emit(payload, project, case):
    result = run(payload, project)
    check(result.returncode == 0 and not result.stderr, case + "/cli")
    data = read(payload / "item.json")
    namespace, item = data["id"].split(":")
    resources = project / "src/main/resources"
    assets = resources / "assets" / namespace
    reference = namespace + ":item/" + item
    check(read(assets / ("items/" + item + ".json")) == {"model": {"type": "minecraft:model", "model": reference}},
          case + "/item-definition")
    check(read(assets / ("models/item/" + item + ".json")) ==
          {"parent": "minecraft:item/generated", "textures": {"layer0": reference}}, case + "/model")
    texture = (assets / ("textures/item/" + item + ".png")).read_bytes()
    check(texture == (payload / "icon.png").read_bytes()
          and hashlib.sha256(texture).hexdigest() == data["sha256"], case + "/png-integrity")
    check(read(assets / "lang/en_us.json") == {"item." + namespace + "." + item.replace("/", "."): data["name"]},
          case + "/translation")
    meta = read(resources / "fabric.mod.json")
    check(meta["environment"] == "*" and meta["entrypoints"] == {"main": ["org.bedrock2java.probe.ProbeMod"]}
          and meta["id"] == "b2j_probe" and meta["version"] == "0.0.1", case + "/mod-metadata")
    source = (project / "src/main/java/org/bedrock2java/probe/ProbeMod.java").read_text()
    check("net.minecraft.client" not in source and "net.fabricmc.fabric.api.client" not in source
          and f'fromNamespaceAndPath("{namespace}", "{item}")' in source
          and f'stacksTo({data["maxStackSize"]})' in source
          and "Registry.register(BuiltInRegistries.ITEM, key, item)" in source, case + "/registration-source")
    check(read(project / "report.json")["evidence"] == "GENERATED", case + "/honest-evidence")
    check((project / "gradlew").is_file() and (os.name == "nt" or os.access(project / "gradlew", os.X_OK))
          and (project / "gradlew.bat").is_file() and (project / "gradle/wrapper/gradle-wrapper.jar").is_file(),
          case + "/editable-wrapper")

def main():
    ruby = CASES / "ruby/expected/payload"
    with tempfile.TemporaryDirectory(prefix="emitter-test-") as tmp:
        t = Path(tmp)
        for case in ("ruby", "azure"):
            payload = CASES / case / "expected/payload"
            p = t / case
            emit(payload, p, case)
            repeat = t / ("second-" + case)
            check(run(payload, repeat).returncode == 0 and hashes(p) == hashes(repeat),
                  case + "/all-project-bytes-repeat")
        altered = t / "altered"
        shutil.copytree(ruby, altered)
        baseline = read(altered / "item.json")
        mutation = dict(baseline, id="another_mod:family/nested_item", maxStackSize=5,
                        name='Jade "quoted" \\ stone ☀')
        (altered / "item.json").write_text(json.dumps(mutation), encoding="utf-8")
        emit(altered, t / "new-identity", "mutated")
        valid_json = (ruby / "item.json").read_bytes()
        out = t / "negative-output"
        def invalid(label, change):
            with tempfile.TemporaryDirectory(dir=t) as n:
                inp = Path(n) / "payload"
                shutil.copytree(ruby, inp)
                change(inp)
                result = run(inp, out)
                check(result.returncode != 0 and result.stderr.startswith(b"EMIT-INPUT:")
                      and not out.exists(), label + "/rejected-before-writing")
        def setkey(k, v):
            return lambda d: (d / "item.json").write_text(json.dumps(dict(baseline, **{k:v})), encoding="utf-8")
        def raw(value):
            return lambda d: (d / "item.json").write_bytes(value)
        for key, value, label in [
            ("schema", 2, "unknown-schema"), ("schema", True, "boolean-schema"),
            ("id", "sample:UPPER", "uppercase-id"), ("id", "sample:folder/../item", "relative-id"),
            ("id", "sample:/absolute", "absolute-id"), ("id", "con:aux", "nonportable-id"),
            ("icon", "subfolder/icon.png", "wrong-icon-path"), ("icon", "/icon.png", "absolute-icon"),
            ("maxStackSize", 5.0, "decimal-stack"), ("maxStackSize", 65, "high-stack"),
            ("maxStackSize", 0, "zero-stack"), ("maxStackSize", "16", "string-stack"),
            ("sha256", "0" * 64, "hash-mismatch"), ("sha256", baseline["sha256"].upper(), "uppercase-digest"),
            ("name", "", "empty-name"), ("unexpected", "note", "unexpected-key")]:
            invalid(label, setkey(key, value))
        invalid("duplicate-key", raw(valid_json.replace(b'"schema": 1', b'"schema": 1, "schema": 1')))
        invalid("malformed-json", raw(b"{"))
        invalid("trailing-json", raw(valid_json + b"{}"))
        invalid("non-utf8", raw(b"{\xff}"))
        invalid("too-big-json", raw(b" " * 8193))
        invalid("missing-field", raw(json.dumps({k:v for k,v in baseline.items() if k != "name"}).encode()))
        invalid("unexpected-entry", lambda d: (d / "notes.txt").write_text("unexpected"))
        def bad_image(d):
            (d / "icon.png").write_bytes(b"not PNG")
            setkey("sha256", hashlib.sha256(b"not PNG").hexdigest())(d)
        invalid("wrong-image-format-with-matching-hash", bad_image)
        if os.name == "posix":
            def linked(d):
                (d / "icon.png").unlink()
                (d / "icon.png").symlink_to(ruby / "icon.png")
            invalid("linked-input", linked)
            real_dir = t / "trusted-parent"
            real_dir.mkdir()
            (t / "link").symlink_to(real_dir, target_is_directory=True)
            check(run(ruby, t / "link/target").returncode != 0 and not (real_dir / "target").exists(),
                  "linked-output-parent")
        existing = t / "existing"
        existing.mkdir()
        (existing / "keep.txt").write_text("original")
        check(run(ruby, existing).returncode != 0 and list(existing.iterdir()) == [existing / "keep.txt"]
              and (existing / "keep.txt").read_text() == "original", "existing-output-preserved")
        check(run(altered, altered / "nested").returncode != 0 and not (altered / "nested").exists(), "no-input-overlap")
        check(run(CASES / "missing/expected/payload", out).returncode != 0 and not out.exists(),
              "missing-has-no-emittable-payload")
        check(run().returncode == 64, "usage-status")
        print(f"{len(CHECKS)} PASS; tests cover emission only, not a Fabric launch.")
if __name__ == "__main__":
    main()
