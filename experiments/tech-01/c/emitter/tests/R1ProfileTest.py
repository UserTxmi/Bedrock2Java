#!/usr/bin/env python3
"""R1 black-box contract checks. Run with FULL_JDK on Linux; writes only under a fresh temporary root."""
import argparse
import binascii
from dataclasses import dataclass
import hashlib
import json
import os
from pathlib import Path
import stat
import struct
import subprocess
import tempfile
import zlib


def require(condition, description):
    if not condition:
        raise AssertionError(description)


def sha(data):
    return hashlib.sha256(data).hexdigest()


def snapshot(root):
    """Compare types, modes and file bytes, including empty directories; never follow links."""
    return {p.relative_to(root).as_posix(): (
        p.lstat().st_mode,
        sha(p.read_bytes()) if stat.S_ISREG(p.lstat().st_mode) else None,
    ) for p in [root, *root.rglob("*")]}


def chunk(kind, data):
    return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", binascii.crc32(kind + data))


def static_png(w, h, nbytes=None):
    """Original, single-frame grayscale image. Optional valid ancillary text sizes the complete file."""
    header = chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 0, 0, 0, 0))
    end = chunk(b"IDAT", zlib.compress(bytes((w + 1) * h))) + chunk(b"IEND", b"")
    front = b"\x89PNG\r\n\x1a\n" + header
    if nbytes:
        prefix = b"Comment\0"
        n = nbytes - len(front) - len(end) - 12 - len(prefix)
        require(n >= 0, "insufficient PNG padding")
        front += chunk(b"tEXt", prefix + b"R" * n)
    result = front + end
    require(nbytes is None or len(result) == nbytes, "wrong synthetic PNG size")
    return result


@dataclass(frozen=True)
class Payload:
    item: bytes
    icon: bytes

    @classmethod
    def fixture(cls, cases, case):
        src = cases / case / "expected" / "payload"
        return cls((src / "item.json").read_bytes(), (src / "icon.png").read_bytes())

    def altered(self, *, icon=None, json_size=None, **fields):
        data = json.loads(self.item)
        data.update(fields)
        if icon is not None:
            data["sha256"] = sha(icon)
        body = json.dumps(data, ensure_ascii=True, separators=(",", ":")).encode("utf-8")
        if json_size:
            require(json_size >= len(body), "insufficient JSON padding")
            body += b" " * (json_size - len(body))
            require(len(body) == json_size and json.loads(body) == data, "not the requested valid JSON size")
        return Payload(body, self.icon if icon is None else icon)

    def copy_to(self, parent):
        src = parent / "payload"
        src.mkdir()
        (src / "item.json").write_bytes(self.item)
        (src / "icon.png").write_bytes(self.icon)
        return src


def vectors(ruby, azure):
    alter = ruby.altered
    return [
        ("ruby-16", True, ruby),
        ("azure-8", True, azure),
        ("mutation-5", True, alter(maxStackSize=5)),
        ("stack-1", True, alter(maxStackSize=1)),
        ("stack-64", True, alter(maxStackSize=64)),
        ("stack-0", False, alter(maxStackSize=0)),
        ("stack-65", False, alter(maxStackSize=65)),
        ("name-256-letters", True, alter(name="a" * 256)),
        ("name-256-including-supplementary", True, alter(name="a" * 255 + "🌱")),
        ("name-257", False, alter(name="a" * 257)),
        ("name-embedded-format", False, alter(name="one\u200dtwo")),
        ("name-no-silent-normalization", True, alter(name="  e\u0301  ")),
        ("name-blank", False, alter(name=" \u2003 ")),
        ("name-iso-control", False, alter(name="a\u0085b")),
        ("name-lone-high-surrogate", False, alter(name="a\ud83db")),
        ("name-lone-low-surrogate", False, alter(name="a\udc00b")),
        ("id-160", True, alter(id="n" * 59 + ":" + "a" * 100)),
        ("id-161", False, alter(id="n" * 60 + ":" + "a" * 100)),
        ("id-101-segment", False, alter(id="x:" + "a" * 101)),
        ("id-100-namespace", True, alter(id="n" * 100 + ":p")),
        ("id-101-namespace", False, alter(id="n" * 101 + ":p")),
        ("id-con-aux", False, alter(id="con:aux")),
        ("id-reserved-extension", False, alter(id="x:aux.txt")),
        ("id-trailing-dot", False, alter(id="x:fin.")),
        ("id-empty-segment", False, alter(id="x:a//b")),
        ("id-dot-segment", False, alter(id="x:a/./b")),
        ("id-parent-segment", False, alter(id="x:a/../b")),
        ("id-nested-reserved", False, alter(id="x:parts/lpt9.cfg")),
        ("id-nested-valid", True, alter(id="conifer:herb/tea.leaf")),
        ("png-256x256", True, alter(icon=static_png(256, 256))),
        ("png-257x256", False, alter(icon=static_png(257, 256))),
        ("png-256x257", False, alter(icon=static_png(256, 257))),
        ("png-one-mib", True, alter(icon=static_png(1, 1, 1048576))),
        ("png-over-one-mib", False, alter(icon=static_png(1, 1, 1048577))),
        ("json-8192-valid", True, alter(json_size=8192)),
        ("json-8193-valid", False, alter(json_size=8193)),
    ]


def json_file(path):
    return json.loads(path.read_text(encoding="utf-8"))


def validate_output(project, p):
    data = json.loads(p.item)
    n, item = data["id"].split(":")
    assets = project / "src/main/resources/assets" / n
    ref = n + ":item/" + item
    require(json_file(assets / f"items/{item}.json") ==
            {"model": {"type": "minecraft:model", "model": ref}}, "item model reference")
    require(json_file(assets / f"models/item/{item}.json") ==
            {"parent": "minecraft:item/generated", "textures": {"layer0": ref}}, "texture reference")
    require((assets / f"textures/item/{item}.png").read_bytes() == p.icon, "original PNG bytes")
    require(json_file(assets / "lang/en_us.json") ==
            {"item." + n + "." + item.replace("/", "."): data["name"]}, "verbatim translation")
    require(json_file(project / "report.json") == {
        "evidence": "GENERATED", "id": data["id"], "name": data["name"],
        "maxStackSize": data["maxStackSize"], "iconSha256": sha(p.icon),
    }, "report facts and only GENERATED evidence")
    src = (project / "src/main/java/org/bedrock2java/probe/ProbeMod.java").read_text(encoding="utf-8")
    require(f'fromNamespaceAndPath("{n}", "{item}")' in src and
            f'stacksTo({data["maxStackSize"]})' in src, "exact generated ID and stack")


def trial(invoke, p, valid, parent):
    src = p.copy_to(parent)
    dst = parent / "project"
    before = snapshot(src)
    result = invoke(src, dst)
    require(snapshot(src) == before, "changed input")
    if not valid:
        require(result.returncode != 0 and result.stderr.startswith(b"EMIT-INPUT:"), "invalid status or diagnostic")
        require(set(parent.iterdir()) == {src}, "project or residue after rejection")
        return None
    require(result.returncode == 0 and not result.stderr, "positive input did not emit")
    require(dst.is_dir() and set(parent.iterdir()) == {src, dst}, "expected isolated new project")
    validate_output(dst, p)
    return snapshot(dst)


def preserved(invoke, p, parent, kind):
    src = p.copy_to(parent)
    dst = parent / "existing"
    if kind == "file":
        dst.write_bytes(b"original standalone file")
    else:
        dst.mkdir()
        if kind == "directory":
            (dst / "inner").mkdir()
            (dst / "inner/original").write_bytes(b"original nested bytes")
    before = snapshot(parent)
    result = invoke(src, dst)
    require(result.returncode != 0 and result.stderr.startswith(b"EMIT-OUTPUT:"), "destination not rejected")
    require(snapshot(parent) == before, "existing output or input changed")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("jar", type=Path)
    parser.add_argument("cases", type=Path)
    args = parser.parse_args()
    exe = str(Path(os.environ["JAVA_HOME"]) / "bin/java") if "JAVA_HOME" in os.environ else "java"
    def invoke(src, dst):
        return subprocess.run([exe, "-jar", str(args.jar.resolve()), str(src), str(dst)],
                              capture_output=True, timeout=30)

    cases = args.cases.resolve()
    ruby, azure = (Payload.fixture(cases, name) for name in ("ruby", "azure"))
    for label, valid, p in vectors(ruby, azure):
        with tempfile.TemporaryDirectory(prefix="r1-first-") as first:
            a = trial(invoke, p, valid, Path(first))
            if valid:
                with tempfile.TemporaryDirectory(prefix="r1-second-") as second:
                    b = trial(invoke, p, valid, Path(second))
                    require(a == b, "project files, directories, modes or bytes differ")
        print("PASS", label, flush=True)
    for kind in ("file", "empty-directory", "directory"):
        with tempfile.TemporaryDirectory(prefix="r1-preserve-") as parent:
            preserved(invoke, ruby, Path(parent), kind)
        print("PASS preserve-existing-" + kind, flush=True)
    with tempfile.TemporaryDirectory(prefix="r1-missing-") as scratch:
        missing = cases / "missing/expected/payload"
        require(not os.path.lexists(missing), "Missing unexpectedly has a payload")
        result = invoke(missing, Path(scratch) / "never-created")
        require(result.returncode != 0 and result.stderr.startswith(b"EMIT-INPUT:") and
                b"TEXTURE-001" not in result.stderr + result.stdout and not list(Path(scratch).iterdir()),
                "Missing: generator must reject absent input, not emit or diagnose texture conversion")
    print("PASS missing-no-payload")
    print("R1 checks complete; no build, registration or game launch is part of this suite.")


if __name__ == "__main__":
    main()
