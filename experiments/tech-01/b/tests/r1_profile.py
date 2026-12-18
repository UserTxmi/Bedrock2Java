"""R1 fixture-copy trials; do not pass or mount the oracle in the converter process."""
import argparse
import hashlib
import json
import shutil
import struct
import tempfile
import zlib
from datetime import datetime, timezone
from pathlib import Path
from types import SimpleNamespace

from blackbox import ITEM, check, fresh, invoke, parse_json
from isolate import IsolationUnavailable, preflight, run_child


def sha(data):
    return hashlib.sha256(data).hexdigest()


def png_chunk(tag, data):
    return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data))


def rgb_png(width, height):
    """Construct complete RGB scanlines; all chunks carry a CRC of type plus data."""
    pixels = (b"\x00" + bytes((23, 17, 79)) * width) * height
    hdr = struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0)
    return b"\x89PNG\r\n\x1a\n" + png_chunk(b"IHDR", hdr) + png_chunk(b"IDAT", zlib.compress(pixels)) + png_chunk(b"IEND", b"")


def png_variant(kind):
    if kind.startswith("read-size-"):
        # These are intentionally NOT valid PNGs: distinguish the exact input read ceiling from pixel validity.
        return bytes(int(kind.removeprefix("read-size-")))
    base = rgb_png(2, 2)
    if kind.startswith("chunks-"):
        # A complete initial IDAT followed by empty consecutive IDATs is legal. Count includes IHDR and IEND.
        count = int(kind.removeprefix("chunks-"))
        return base[:-12] + png_chunk(b"IDAT", b"") * (count - 3) + base[-12:]
    if kind == "full-indexed" or kind == "missing-palette":
        hdr = struct.pack(">IIBBBBB", 1, 1, 1, 3, 0, 0, 0)
        palette = png_chunk(b"PLTE", bytes((0, 0, 0, 255, 0, 0))) if kind == "full-indexed" else b""
        return (base[:8] + png_chunk(b"IHDR", hdr) + palette + png_chunk(b"IDAT", zlib.compress(b"\0\x80"))
                + png_chunk(b"IEND", b""))
    phys = png_chunk(b"pHYs", struct.pack(">IIB", 4000, 4000, 1))
    extras = {"valid-phys": phys, "duplicate-phys": phys + phys,
              "zero-gamma": png_chunk(b"gAMA", bytes(4)), "bad-intent": png_chunk(b"sRGB", bytes((4,))),
              "bad-phys-unit": png_chunk(b"pHYs", struct.pack(">IIB", 4000, 4000, 2))}
    return base[:33] + extras[kind] + base[33:]


def inventory(root):
    return {str(p.relative_to(root)): None if p.is_dir() else sha(p.read_bytes())
            for p in sorted(root.rglob("*"))}


def payload(out, wanted, image):
    check({p.name for p in out.iterdir()} == {"item.json", "icon.png"}, "wrong payload inventory")
    raw = (out / "item.json").read_bytes()
    check(len(raw) <= 8192, "serialized item.json exceeds byte budget")
    item = parse_json(raw.decode("utf-8", errors="strict"))
    check(type(item.get("schema")) is int and type(item.get("maxStackSize")) is int, "non-integer JSON numbers")
    check(item == wanted, "payload fields differ from unmodified input values")
    check((out / "icon.png").read_bytes() == image, "PNG bytes changed")
    return {"item_bytes": len(raw), "icon_bytes": len(image), "input_icon_sha256": sha(image)}


def wanted_item(item, image):
    parts = item["components"]
    return {"schema": 1, "id": item["description"]["identifier"],
            "name": parts["minecraft:display_name"]["value"], "maxStackSize": parts["minecraft:max_stack_size"],
            "icon": "icon.png", "sha256": sha(image)}


def generate(ctx, *, name=None, ident=None, size=None, dims=None, variant=None, case="ruby"):
    src, dst = fresh(ctx, case)
    path = src / ITEM
    doc = parse_json(path.read_bytes())
    item = doc["minecraft:item"]
    if name is not None:
        item["components"]["minecraft:display_name"]["value"] = name
    if ident is not None:
        item["description"]["identifier"] = ident
    if size is not None:
        item["components"]["minecraft:max_stack_size"] = size
    # ASCII JSON escaping also lets a lone surrogate reach the Java parser as JSON, not invalid UTF-8.
    path.write_bytes(json.dumps(doc, ensure_ascii=True).encode("ascii"))
    asset = src / "RP" / "textures" / "items" / (case + ".png")
    if dims is not None:
        asset.write_bytes(rgb_png(*dims))
    if variant is not None:
        asset.write_bytes(png_variant(variant))
    return src, dst, item, asset


def criterion(ctx, label, params, error, prior):
    src, dst, item, asset = generate(ctx, **params)
    image = asset.read_bytes()
    if error is None:
        result, output = invoke(ctx, src, dst)
        check(result.returncode == 0 and not result.stdout and not result.stderr, "expected silent exit 0")
        return payload(output, wanted_item(item, image), image)
    observations = {}
    for state in ("absent", "valid"):
        if state == "valid":
            shutil.copytree(prior, dst / "payload")
        before = inventory(dst)
        result, _ = invoke(ctx, src, dst)
        actual = parse_json(result.stderr)["code"] if result.stderr else None
        check(result.returncode == 3 and actual == error and not result.stdout,
              f"{state}: expected exit 3/{error}/empty stdout; got {result.returncode}/{actual}")
        check(inventory(dst) == before, state + ": changed output or left stage")
        observations[state] = {"exit": result.returncode, "code": actual, "output_unchanged": True}
    return observations


def missing(ctx, prior):
    src, dst = fresh(ctx, "missing")
    observations = {}
    for state in ("absent", "valid"):
        if state == "valid":
            shutil.copytree(prior, dst / "payload")
        before = inventory(dst)
        result, _ = invoke(ctx, src, dst)
        # Compare the complete, duplicate-free contract object; booleans are never integer schema.
        actual = parse_json(result.stdout.decode("utf-8", errors="strict"))
        expected = parse_json((ctx.cases / "missing/expected/failure.json").read_bytes())
        check(type(actual.get("schema")) is int and actual == expected, "unexpected missing stdout JSON")
        historical = (json.dumps(expected, sort_keys=True, separators=(",", ":")) + "\n").encode("utf-8")
        check(result.stdout == historical, "missing stdout differs from historical compact one-line encoding")
        check(result.returncode == 2 and parse_json(result.stderr)["code"] == "TEXTURE-001", "wrong missing status")
        check(inventory(dst) == before, "missing modified existing content or left residue")
        observations[state] = {"exit": 2, "stdout": actual, "stderr_code": "TEXTURE-001", "output_unchanged": True}
    return observations


VECTORS = [
    ("ruby-16", {}, None), ("azure-8", {"case": "azure"}, None),
    ("stack-5", {"size": 5}, None), ("stack-1", {"size": 1}, None), ("stack-64", {"size": 64}, None),
    ("stack-0", {"size": 0}, "ITEM-003"), ("stack-65", {"size": 65}, "ITEM-003"),
    ("name-256", {"name": "n" * 256}, None), ("name-256-supplementary", {"name": "n" * 255 + "🚀"}, None),
    ("name-257", {"name": "n" * 257}, "ITEM-002"), ("name-format-zwj", {"name": "a\u200db"}, "ITEM-002"),
    ("name-blank", {"name": "\u2003 "}, "ITEM-002"), ("name-iso-control", {"name": "a\u0085b"}, "ITEM-002"),
    ("name-lone-surrogate", {"name": "a\ud800b"}, "ITEM-002"),
    ("id-160", {"ident": "a" * 59 + ":" + "b" * 100}, None),
    ("id-161", {"ident": "a" * 60 + ":" + "b" * 100}, "ITEM-001"),
    ("segment-101", {"ident": "x:" + "b" * 101}, "ITEM-001"),
    ("namespace-100", {"ident": "a" * 100 + ":z"}, None),
    ("namespace-101", {"ident": "a" * 101 + ":z"}, "ITEM-001"),
    ("reserved-namespace-and-path", {"ident": "con:aux"}, "ITEM-001"),
    ("reserved-namespace-only", {"ident": "con:ok"}, "ITEM-001"),
    ("reserved-with-extension", {"ident": "x:aux.txt"}, "ITEM-001"),
    ("reserved-nested", {"ident": "x:folder/com9.ext"}, "ITEM-001"),
    ("not-reserved", {"ident": "auxiliary:folder/com10.txt"}, None),
    ("trailing-dot", {"ident": "x:fin."}, "ITEM-001"), ("empty-segment", {"ident": "x:a//b"}, "ITEM-001"),
    ("png-256x256", {"dims": (256, 256)}, None), ("png-257x256", {"dims": (257, 256)}, "TEXTURE-002"),
    ("png-256x257", {"dims": (256, 257)}, "TEXTURE-002"),
    ("png-read-1048576-invalid-signature", {"variant": "read-size-1048576"}, "TEXTURE-002"),
    ("png-read-1048577", {"variant": "read-size-1048577"}, "LIMIT-001"),
    ("png-256-chunks", {"variant": "chunks-256"}, None),
    ("png-257-chunks", {"variant": "chunks-257"}, "TEXTURE-002"),
    ("png-phys-valid", {"variant": "valid-phys"}, None),
    ("png-phys-duplicate", {"variant": "duplicate-phys"}, "TEXTURE-002"),
    ("png-phys-bad-unit", {"variant": "bad-phys-unit"}, "TEXTURE-002"),
    ("png-zero-gamma", {"variant": "zero-gamma"}, "TEXTURE-002"),
    ("png-invalid-srgb-intent", {"variant": "bad-intent"}, "TEXTURE-002"),
    ("png-valid-indexed", {"variant": "full-indexed"}, None),
    ("png-indexed-no-palette", {"variant": "missing-palette"}, "TEXTURE-002"),
]


def encoded_budget(ctx):
    # Test the adapter in the same child policy. No expected/, project, other sections or real user input is mounted.
    scratch = Path(tempfile.mkdtemp(dir=ctx.work))
    src, dst = scratch / "source", scratch / "output"
    src.mkdir()
    dst.mkdir()
    (dst / "classes").mkdir()
    (dst / "trial").mkdir()
    shutil.copyfile(Path(__file__).with_name("R1EncodingProbe.java"), src / "R1EncodingProbe.java")
    root = "/run-enc/out"
    compile_cmd = ["/jdk/bin/javac", "--release", "25", "-cp", "/app/converter.jar", "-d", root + "/classes",
                   "/run-enc/input/R1EncodingProbe.java"]
    compiled = run_child(ctx.jar, ctx.jdk, src, dst, "enc", compile_cmd)
    check(compiled.returncode == 0, "encoding probe compile failed: " + compiled.stderr.decode(errors="replace")[-300:])
    java = ["/jdk/bin/java", "-XX:-UsePerfData", "-cp", root + "/classes:/app/converter.jar",
            "dev.bedrock2java.tech01b.R1EncodingProbe", root + "/trial"]
    result = run_child(ctx.jar, ctx.jdk, src, dst, "enc", java)
    check(result.returncode == 0, "encoding probe failed: " + result.stderr.decode(errors="replace")[-420:])
    return {"scope": "direct publication adapter with synthetic Plans", "observation": result.stdout.decode().strip()}


def run(ctx):
    src, dst = fresh(ctx, "ruby")
    oracles = sorted((ctx.cases).glob("*/expected/**/*"))
    oracles = [p for p in oracles if p.is_file()]
    check(len(oracles) == 5, "fixture drift: expected exactly five reference files")
    preflight(ctx.jar, ctx.jdk, src, dst, oracles)
    result, prior = invoke(ctx, src, dst)
    check(result.returncode == 0, "cannot produce valid prior output")
    image = (src / "RP/textures/items/ruby.png").read_bytes()
    payload(prior, wanted_item(parse_json((src / ITEM).read_bytes())["minecraft:item"], image), image)
    tests = [(n, lambda n=n, p=p, e=e: criterion(ctx, n, p, e, prior)) for n, p, e in VECTORS]
    tests.append(("missing-clean-and-prior-valid", lambda: missing(ctx, prior)))
    tests.append(("adapter-serialized-8192-vs-8193", lambda: encoded_budget(ctx)))
    rows = []
    for label, test in tests:
        when = datetime.now(timezone.utc).isoformat(timespec="seconds")
        try:
            actual, result = test(), "PASS"
        except (AssertionError, ValueError, OSError, KeyError) as exc:
            actual, result = str(exc), "FAIL"
        rows.append({"check": label, "utc": when, "status": result, "observation": actual})
    return rows


def main():
    p = argparse.ArgumentParser(description=__doc__)
    for flag in ("jar", "jdk", "cases"):
        p.add_argument("--" + flag, type=Path, required=True)
    args = p.parse_args()
    with tempfile.TemporaryDirectory(prefix="b2j-r1-profile-") as work:
        ctx = SimpleNamespace(jar=args.jar.resolve(strict=True), jdk=args.jdk.resolve(strict=True),
                              cases=args.cases.resolve(strict=True), work=Path(work))
        try:
            rows = run(ctx)
        except IsolationUnavailable as exc:
            rows = [{"check": "r1-isolation", "status": "BLOCKED", "observation": str(exc)}]
    print(json.dumps({"schema": 1, "jar_sha256": sha(ctx.jar.read_bytes()), "checks": rows}, indent=2))
    return 0 if rows and all(row["status"] == "PASS" for row in rows) else 1


if __name__ == "__main__":
    raise SystemExit(main())
