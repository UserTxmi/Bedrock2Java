#!/usr/bin/env python3
"""Black-box integration of the pinned B and C CLIs. No game or build is launched here."""
import argparse
from collections import Counter
import hashlib
import importlib.util
import json
import os
from pathlib import Path
import re
import secrets
import shutil
import subprocess
import sys
import tempfile
import time

from assemble import private_parent, require

B_SHA = "4ceef7db8b1444143247dd23e6bf96449fbc559a598a2fa6814285a953a9e0fb"
C_SHA = "a3a91872138e463ea3446aa488af08369ff60676a98b9b1a801e11e2926335a8"
CASES = (("ruby-1", "ruby", 16), ("ruby-2", "ruby", 16),
         ("azure-1", "azure", 8), ("azure-2", "azure", 8), ("ruby-stack5", "ruby", 5))


def sha(data):
    return hashlib.sha256(data).hexdigest()


def file_sha(path):
    return sha(path.read_bytes())


def strict(data):
    def unique(pairs):
        out = dict(pairs)
        require(len(out) == len(pairs), "duplicate fields")
        return out
    return json.loads(data.decode("utf-8") if isinstance(data, bytes) else data, object_pairs_hook=unique)


def freeze(root):
    """Include regular files, dirs and modes; never follow links in evidence trees."""
    entries = {}
    for p in sorted(root.rglob("*")):
        rel = p.relative_to(root).as_posix()
        require(not p.is_symlink(), "unexpected link")
        mode = p.stat().st_mode & 0o777
        if p.is_dir():
            entries[rel] = ["dir", mode]
        else:
            require(p.is_file(), "unexpected file type")
            entries[rel] = ["file", mode, p.stat().st_size, file_sha(p)]
    return entries


def digest(entries):
    return sha(json.dumps(entries, ensure_ascii=True, sort_keys=True, separators=(",", ":")).encode())


def log_counts(events):
    counts = Counter(e["stage"] for e in events)
    return {k: counts[k] for k in ("converter", "emitter", "gradle")}


def iso_module(root):
    path = root / "experiments/tech-01/b/tests/isolate.py"
    spec = importlib.util.spec_from_file_location("pinned_b_isolation", path)
    m = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(m)
    return m


def prepare_input(src, target, mutate):
    freeze(src)
    shutil.copytree(src, target)
    before = freeze(target)
    if not mutate:
        return
    item = target / "BP/items/probe.json"
    original = item.read_bytes()
    old = b'"minecraft:max_stack_size": 16'
    require(original.count(old) == 1, "mutation precondition")
    changed = original.replace(old, b'"minecraft:max_stack_size": 5', 1)
    item.write_bytes(changed)
    expected = strict(original)
    expected["minecraft:item"]["components"]["minecraft:max_stack_size"] = 5
    require(strict(changed) == expected, "mutation scope")
    after = freeze(target)
    require(before.keys() == after.keys() and {k for k in before if before[k] != after[k]}
            == {"BP/items/probe.json"}, "mutation changed multiple files")


def check_payload(inputs, payload, oracle_dir, case, stack):
    entries = freeze(payload)
    require(set(entries) == {"item.json", "icon.png"} and all(e[0] == "file" for e in entries.values()),
            "payload is not exactly two files")
    data = strict((payload / "item.json").read_bytes())
    oracle = strict((oracle_dir / "item.json").read_bytes())
    if case == "ruby" and stack == 5:
        require(oracle["maxStackSize"] == 16, "initial mutable property")
        oracle["maxStackSize"] = 5
    types = {"schema": int, "id": str, "name": str, "maxStackSize": int, "icon": str, "sha256": str}
    require(set(data) == set(types) and all(type(data[k]) is v for k, v in types.items()), "payload schema")
    texture = inputs / f"RP/textures/items/{case}.png"
    icon = payload / "icon.png"
    require(data == oracle and data["id"] == "b2j_test:" + case and data["name"] == "Test " + case.title()
            and data["schema"] == 1 and data["icon"] == "icon.png", "payload properties")
    require(icon.read_bytes() == texture.read_bytes() == (oracle_dir / "icon.png").read_bytes()
            and file_sha(icon) == data["sha256"] and re.fullmatch(r"[0-9a-f]{64}", data["sha256"]), "PNG chain")
    return data, entries


def project_check(csection, project, payload, spec):
    require(project.is_dir() and not project.is_symlink(), "unexpected project root")
    inventory = freeze(project)
    ns, item = spec["id"].split(":")
    resources = project / "src/main/resources"
    assets = resources / "assets" / ns
    ref = f"{ns}:item/{item}"
    checks = {
        assets / f"items/{item}.json": {"model": {"type": "minecraft:model", "model": ref}},
        assets / f"models/item/{item}.json": {"parent": "minecraft:item/generated", "textures": {"layer0": ref}},
        assets / "lang/en_us.json": {f"item.{ns}.{item}": spec["name"]},
    }
    for path, want in checks.items():
        require(strict(path.read_bytes()) == want, path.name)
    tex = assets / f"textures/item/{item}.png"
    require(tex.read_bytes() == (payload / "icon.png").read_bytes(), "emitted PNG mismatch")
    meta = strict((resources / "fabric.mod.json").read_bytes())
    require(meta["id"] == "b2j_probe" and meta["version"] == "0.0.1" and meta["schemaVersion"] == 1
            and meta["environment"] == "*" and meta["entrypoints"] == {"main": ["org.bedrock2java.probe.ProbeMod"]}
            and meta["depends"] == {"fabricloader": "=0.20.1", "minecraft": "=26.3", "java": ">=25",
                                     "fabric-api": "=0.169.0+26.3"}, "metadata")
    code = project / "src/main/java/org/bedrock2java/probe/ProbeMod.java"
    source = code.read_text()
    require(f'fromNamespaceAndPath("{ns}", "{item}")' in source and f'stacksTo({spec["maxStackSize"]})' in source
            and "Registry.register(BuiltInRegistries.ITEM, key, item)" in source
            and "net.minecraft.client" not in source and "net.fabricmc.fabric.api.client" not in source,
            "common registration and stack")
    want_report = {"evidence": "GENERATED", "id": spec["id"], "name": spec["name"],
                   "maxStackSize": spec["maxStackSize"], "iconSha256": spec["sha256"]}
    require(strict((project / "report.json").read_bytes()) == want_report, "C report is not GENERATED")
    template = {}
    for line in (csection / "emitter/template.sha256").read_text().splitlines():
        h, rel = line.split("  ", 1)
        require(file_sha(project / rel) == h == file_sha(csection / "control" / rel), "template mismatch")
        template[rel] = h
    require(len(template) == 9 and os.access(project / "gradlew", os.X_OK), "wrapper")
    paths = set(template) | {"README.md", "report.json", "report.html", "conversion.log"}
    expected_src = {str(x.relative_to(project)) for x in [*checks, tex, code, resources / "fabric.mod.json"]}
    all_files = {p for p, e in inventory.items() if e[0] == "file"}
    require(all_files == paths | expected_src, "unexpected or missing project entries")
    return {p: file_sha(project / p) for p in sorted(expected_src)}


def write_json(path, value):
    path.write_text(json.dumps(value, indent=2, sort_keys=True) + "\n", encoding="utf-8")


class Trial:
    def __init__(self, args):
        self.repo, self.jdk, self.converter, self.emitter, self.work = (
            args.composition, args.java_home, args.converter, args.emitter, args.out)
        for p in (self.repo, self.jdk, self.converter, self.emitter):
            require(p.is_absolute() and p.resolve(strict=True) == p, "supply absolute, non-linked inputs")
        private_parent(self.work)
        for p in (self.repo, self.jdk, self.converter, self.emitter):
            require(not self.work.is_relative_to(p) and not p.is_relative_to(self.work), "work/input overlap")
        require((file_sha(self.converter), file_sha(self.emitter)) == (B_SHA, C_SHA), "unexpected tool hash")
        self.c = self.repo / "experiments/tech-01/c"
        self.fixtures = self.repo / "docs/research/TECH-01/shared/cases"
        self.hidden = [self.repo, self.repo / "AGENTS.md", *(p for p in self.fixtures.rglob("*")
                       if "expected" in p.relative_to(self.fixtures).parts and p.is_file())]
        require(len(self.hidden) == 7 and self.hidden[0].is_dir() and all(p.is_file() for p in self.hidden[1:]), "missing oracle sentinels")
        self.iso = iso_module(self.repo)
        self.work.mkdir(mode=0o700)
        self.records, self.admissions, self.prior = {}, [], None

    def run(self, label, case, stack=None, prior=None):
        events = []
        root = Path(tempfile.mkdtemp(dir=self.work))
        src = root / "input"
        prepare_input(self.fixtures / case / "input", src, label == "ruby-stack5")
        before_input = freeze(src)
        if prior is None:
            b_out, c_out = root / "output", root / "next"
            b_out.mkdir(mode=0o700)
            c_out.mkdir(mode=0o700)
        else:
            b_out, c_out = prior
        payload, project = b_out / "payload", c_out / "project"
        before = {"converter_output": freeze(b_out), "emitter_output": freeze(c_out)}
        proof = self.iso.preflight(self.converter, self.jdk, src, b_out, self.hidden)
        start = time.monotonic()
        proc = self.iso.run_child(self.converter, self.jdk, src, b_out, secrets.token_hex(8))
        events.append({"stage": "converter", "exit": proc.returncode, "elapsed_s": round(time.monotonic()-start,3)})
        rec = {"events": events, "isolation_preflight": proof, "input_manifest_sha256": digest(before_input)}
        self.records[label] = rec
        require(before_input == freeze(src), "input changed on conversion")
        if proc.returncode != 0:
            # NO payload read as a success, emission or build admission on this branch.
            require(case == "missing" and proc.returncode == 2, f"unexpected B exit for {label}: {proc.returncode}")
            stdout = strict(proc.stdout)
            want = strict((self.fixtures / case / "expected/failure.json").read_bytes())
            stderr = strict(proc.stderr)
            require(stdout == want and type(stdout["schema"]) is int and stdout["code"] == "TEXTURE-001"
                    and stderr["code"] == "TEXTURE-001", "Missing diagnostics")
            after = {"converter_output": freeze(b_out), "emitter_output": freeze(c_out)}
            require(before == after, "failed conversion modified existing outputs")
            if prior is None:
                require(not payload.exists() and not project.exists(), "Missing created output")
            else:
                require(payload.is_dir() and project.is_dir(), "stale-output control absent")
            rec.update(failure_object=stdout, stderr_code=stderr["code"], output_before_sha256=digest(before),
                       output_after_sha256=digest(after), prior_payload=payload.is_dir(), prior_project=project.is_dir(),
                       prior_real_mod_jars=sum(1 for k in before["emitter_output"] if k.startswith("project/build/libs/")
                                               and k.endswith(".jar")),
                       build_admitted=False, invocation_counts=log_counts(events))
            return
        require(case != "missing" and not project.exists(), "unexpected successful conversion")
        spec, payload_before = check_payload(src, payload, self.fixtures / case / "expected/payload", case, stack)
        start = time.monotonic()
        emit = subprocess.run([str(self.jdk / "bin/java"), "-jar", str(self.emitter), str(payload), str(project)],
                              stdin=subprocess.DEVNULL, capture_output=True, timeout=45)
        events.append({"stage": "emitter", "exit": emit.returncode, "elapsed_s": round(time.monotonic()-start,3)})
        require(emit.returncode == 0 and emit.stdout.decode().strip() == "GENERATED " + spec["id"]
                and not emit.stderr, f"emission failed: {emit.returncode}")
        require(freeze(payload) == payload_before, "original payload changed before/after C")
        manifest = project_check(self.c, project, payload, spec)
        rec.update(payload=spec, item_json_sha256=file_sha(payload / "item.json"),
                   input_png_sha256=file_sha(src / f"RP/textures/items/{case}.png"),
                   payload_manifest_sha256=digest(payload_before), source_resource_manifest=manifest,
                   source_resource_manifest_sha256=digest(manifest), c_report="GENERATED",
                   c_report_sha256=file_sha(project / "report.json"),
                   invocation_counts=log_counts(events), build_admitted=True)
        fingerprint = digest({p: row[3] for p, row in freeze(project).items() if row[0] == "file"})
        rec["project_files_sha256"] = fingerprint
        self.admissions.append(dict(label=label, project=str(project), payload=str(payload), b_exit=0, c_exit=0,
                                    id=spec["id"], stack=spec["maxStackSize"], item_json_sha256=file_sha(payload / "item.json"),
                                    icon_sha256=file_sha(payload / "icon.png"), project_files_sha256=fingerprint))
        if label == "ruby-1":
            self.prior = (b_out, c_out)

    def execute(self):
        for label, case, stack in CASES:
            self.run(label, case, stack)
        require(self.prior is not None, "no actual prior output")
        self.run("missing-empty", "missing")
        self.run("missing-prior", "missing", prior=self.prior)
        def result(k):
            return self.records[k]["source_resource_manifest"]
        for case in ("ruby", "azure"):
            require(result(case+"-1") == result(case+"-2"), "non-reproducible output")
        require(result("ruby-1") != result("azure-1"), "different source cases indistinguishable")
        require({k for k in result("ruby-1") if result("ruby-1")[k] != result("ruby-stack5")[k]}
                == {"src/main/java/org/bedrock2java/probe/ProbeMod.java"}, "unexpected mutation effects")
        require(len(self.admissions) == 5, "incorrect Gradle admission count")
        write_json(self.work / "generation.json", self.records)
        # Local only: explicit success receipts; no scanning for old projects.
        write_json(self.work / "admissions.json", self.admissions)


if __name__ == "__main__":
    os.umask(0o077)
    sys.dont_write_bytecode = True
    parser = argparse.ArgumentParser(description=__doc__)
    for arg in ("composition", "java-home", "converter", "emitter", "out"):
        parser.add_argument("--"+arg, type=Path, required=True)
    trial = Trial(parser.parse_args())
    trial.execute()
    print("PASS: five verified real-payload projects; two Missing rejections; no rejected build admitted.")
