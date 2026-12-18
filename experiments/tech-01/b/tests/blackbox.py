"""Run the actual CLI on isolated input copies. Oracle reads happen only in this harness."""

import argparse
import hashlib
import json
import re
import secrets
import shutil
import struct
import tempfile
import time
import zlib
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timezone
from pathlib import Path
from types import SimpleNamespace

from isolate import IsolationUnavailable, preflight, run_child


def check(condition, message):
    if not condition:
        raise AssertionError(message)


def parse_json(raw):
    def reject_duplicates(pairs):
        result = {}
        for key, value in pairs:
            check(key not in result, "duplicate JSON key: " + key)
            result[key] = value
        return result
    return json.loads(raw, object_pairs_hook=reject_duplicates)


def same_json(left, right):
    return json.dumps(left, sort_keys=True) == json.dumps(right, sort_keys=True)


def digest(data):
    return hashlib.sha256(data).hexdigest()


def png(pixel, width=1):
    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data))
    hdr = struct.pack(">IIBBBBB", width, 1, 8, 2, 0, 0, 0)
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", hdr) + chunk(b"IDAT", zlib.compress(b"\0" + pixel * width)) + chunk(b"IEND", b"")


def snapshot(directory):
    return {str(p.relative_to(directory)): digest(p.read_bytes()) for p in sorted(directory.rglob("*")) if p.is_file()}


def fresh(ctx, name):
    place = Path(tempfile.mkdtemp(prefix="case-", dir=ctx.work))
    source = place / "input"
    dest = place / "out"
    shutil.copytree(ctx.cases / name / "input", source)
    dest.mkdir()
    return source, dest


def invoke(ctx, source, dest):
    label = secrets.token_hex(5)  # Even the paths visible inside the mount namespace vary.
    result = run_child(ctx.jar, ctx.jdk, source, dest, label)
    return result, dest / "payload"


def text(result):
    return (result.stderr or result.stdout).decode(errors="replace").strip()[-480:]


def read_payload(output):
    check(output.is_dir(), "no payload directory")
    check({p.name for p in output.iterdir()} == {"item.json", "icon.png"}, "unexpected payload inventory")
    check(all(p.is_file() and not p.is_symlink() for p in output.iterdir()), "payload not regular files")
    encoded = (output / "item.json").read_bytes()
    check(len(encoded) <= 8192, "oversized serialized item.json")
    data = parse_json(encoded.decode("utf-8", errors="strict"))
    image = (output / "icon.png").read_bytes()
    check(set(data) == {"schema", "id", "name", "maxStackSize", "icon", "sha256"}, "wrong keys")
    check(type(data["schema"]) is int and data["schema"] == 1, "bad schema")
    check(type(data["maxStackSize"]) is int and 1 <= data["maxStackSize"] <= 64, "bad stack")
    check(isinstance(data["id"], str) and re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_./-]+", data["id"]), "bad ID")
    check(isinstance(data["name"], str) and data["icon"] == "icon.png", "bad name/icon")
    check(data["sha256"] == digest(image), "image checksum mismatch")
    return data, image


def success(ctx, name, precreate=False):
    src, dst = fresh(ctx, name)
    if precreate:
        (dst / "payload").mkdir()
    result, out = invoke(ctx, src, dst)
    check(result.returncode == 0, "success expected: " + text(result))
    data, image = read_payload(out)
    # This is deliberately after converter exit. No expected/ paths are mounted.
    expected = ctx.cases / name / "expected" / "payload"
    check(same_json(data, parse_json((expected / "item.json").read_bytes())), "wrong golden JSON")
    check(image == (expected / "icon.png").read_bytes(), "wrong golden icon")
    return {"payload": snapshot(out), "exit": result.returncode}


def missing(ctx, existing):
    src, dst = fresh(ctx, "missing")
    if existing:
        (dst / "payload").mkdir()
        (dst / "payload" / "keep.txt").write_bytes(b"do-not-clobber")
    before = snapshot(dst)
    result, _ = invoke(ctx, src, dst)
    refusal(result, "TEXTURE-001", 2)
    actual = parse_json(result.stdout)
    expected = parse_json((ctx.cases / "missing/expected/failure.json").read_bytes())
    check(same_json(actual, expected), "wrong structured missing result")
    check(before == snapshot(dst), "modified output on rejected input")
    return {"exit": result.returncode, "code": actual["code"], "existing_preserved": existing}


def change_json(path, change):
    obj = parse_json(path.read_bytes())
    change(obj)
    path.write_text(json.dumps(obj, ensure_ascii=False), encoding="utf-8")


ITEM = "BP/items/probe.json"
ATLAS = "RP/textures/item_texture.json"


def stack(n):
    return lambda p: change_json(p / ITEM, lambda x: x["minecraft:item"]["components"].update({"minecraft:max_stack_size": n}))


def atlas(value):
    return lambda p: change_json(p / ATLAS, lambda x: x["texture_data"]["icon_ruby"].update(textures=value))


def refusal(result, code, exit_code=3):
    """Contract failures must have the expected class, status and stream, not just some error."""
    check(result.returncode == exit_code, f"expected exit {exit_code}, got {result.returncode}: {text(result)}")
    if exit_code != 2:
        check(result.stdout == b"", "non-missing refusal unexpectedly wrote stdout")
    detail = parse_json(result.stderr)
    check(isinstance(detail, dict) and detail.get("code") == code,
          f"expected stderr code {code}, got {detail}")
    return detail


def negative(ctx, code, mutator):
    src, prior = fresh(ctx, "ruby")
    seed, existing = invoke(ctx, src, prior)
    check(seed.returncode == 0, "could not create prior valid payload: " + text(seed))
    read_payload(existing)
    before = snapshot(prior)
    mutator(src)
    empty = prior.parent / "new-out"
    empty.mkdir()
    for dst in (empty, prior):
        result, _ = invoke(ctx, src, dst)
        detail = refusal(result, code)
        if dst == empty:
            check(not list(dst.iterdir()), "rejection created an output or left staging debris")
        else:
            check(snapshot(prior) == before and {p.name for p in prior.iterdir()} == {"payload"},
                  "rejection changed a previously valid payload or left staging debris")
    return {"exit": result.returncode, "diagnostic": detail, "absent_and_prior_valid_preserved": True}


def change_manifest(field, value):
    return lambda src: change_json(src / "BP/manifest.json", lambda doc: doc["dependencies"][0].update({field: value}))


def duplicate(src):
    f = src / ITEM
    raw = f.read_text(encoding="utf-8")
    token = '"minecraft:max_stack_size": 16'
    check(raw.count(token) == 1, "fixture drift")
    f.write_text(raw.replace(token, '"minecraft:max_stack_size": 1, ' + token), encoding="utf-8")


def link_texture(src):
    original = src / "RP/textures/items/ruby.png"
    target = src / "BP/alternate.png"
    original.rename(target)
    original.symlink_to("../../../BP/alternate.png")


def occupied(ctx):
    src, dst = fresh(ctx, "ruby")
    out = dst / "payload"
    out.mkdir()
    (out / "item.json").write_text("existing payload", encoding="utf-8")
    (out / "icon.png").write_bytes(b"existing data")
    before = snapshot(dst)
    result, _ = invoke(ctx, src, dst)
    refusal(result, "OUTPUT-001")
    check(snapshot(dst) == before, "overwrote existing output")
    return {"exit": result.returncode, "files_preserved": len(before)}


def dynamic(ctx, compound):
    src, dst = fresh(ctx, "ruby")
    stack(5)(src)
    ruby = src / "RP/textures/items/ruby.png"
    image = ruby.read_bytes()
    ns, name, identifier = "b2j_test", "Test Ruby", "ruby"
    if compound:
        salt = ctx.nonce
        ns, identifier, name = "p" + salt, "item_" + salt, 'Probe "' + salt + '" \\ café'
        icon = "brand_" + salt
        def set_item(doc):
            item = doc["minecraft:item"]
            item["description"]["identifier"] = ns + ":" + identifier
            item["components"]["minecraft:display_name"]["value"] = name
            item["components"]["minecraft:icon"]["textures"]["default"] = icon
        change_json(src / ITEM, set_item)
        (src / ITEM).rename(src / "BP/items" / (salt + ".json"))
        def set_atlas(doc):
            doc["texture_data"] = {icon: {"textures": "textures/items/" + identifier}}
        change_json(src / ATLAS, set_atlas)
        image = png(bytes.fromhex(salt[:6]))
        ruby.unlink()
        (ruby.parent / (identifier + ".png")).write_bytes(image)
    result, out = invoke(ctx, src, dst)
    check(result.returncode == 0, "edit rejected: " + text(result))
    actual, result_image = read_payload(out)
    wanted = {"id": ns + ":" + identifier, "name": name, "schema": 1, "maxStackSize": 5,
              "icon": "icon.png", "sha256": digest(image)}
    check(same_json(actual, wanted) and image == result_image, "dynamic property did not propagate")
    return {"id": actual["id"], "name": actual["name"], "stack": actual["maxStackSize"], "sha256": actual["sha256"]}


def missing_edit(ctx):
    src, dst = fresh(ctx, "missing")
    ident = "x" + ctx.nonce + ":p"
    ref = "textures/items/icon_" + ctx.nonce
    change_json(src / ITEM, lambda d: d["minecraft:item"]["description"].update(identifier=ident))
    change_json(src / ATLAS, lambda d: d["texture_data"]["icon_missing"].update(textures=ref))
    result, _ = invoke(ctx, src, dst)
    wanted = {"schema": 1, "status": "REJECTED", "code": "TEXTURE-001", "id": ident, "source": "RP/" + ref + ".png"}
    refusal(result, "TEXTURE-001", 2)
    check(same_json(parse_json(result.stdout), wanted),
          "missing result did not reflect independently edited source")
    check(not snapshot(dst), "generated files for missing texture")
    return {"exit": result.returncode, "result": wanted}


def concurrent_valid_publish(ctx):
    left, dest = fresh(ctx, "ruby")
    right, _ = fresh(ctx, "azure")
    with ThreadPoolExecutor(max_workers=2) as pool:
        futures = [pool.submit(invoke, ctx, source, dest) for source in (left, right)]
        results = [f.result()[0] for f in futures]
    statuses = [res.returncode for res in results]
    check(sorted(statuses) == [0, 3], "expected one winner and one occupied refusal: " + str(statuses))
    refusal(results[statuses.index(3)], "OUTPUT-001")
    expected = ctx.cases / ("ruby" if statuses[0] == 0 else "azure") / "expected/payload"
    actual, image = read_payload(dest / "payload")
    check(same_json(actual, parse_json((expected / "item.json").read_bytes()))
          and image == (expected / "icon.png").read_bytes(), "mixed or incomplete winning payload")
    check({p.name for p in dest.iterdir()} == {"payload"}, "unexpected staging residue")
    return {"exits": statuses, "pair_from": actual["id"]}


def stable(ctx):
    first = success(ctx, "azure")
    second = success(ctx, "azure")
    check(first["payload"] == second["payload"], "path-sensitive or nondeterministic payload")
    return first


def run(ctx):
    src, dst = fresh(ctx, "ruby")
    oracles = [ctx.cases / name / "expected/payload" / file
               for name in ("ruby", "azure") for file in ("item.json", "icon.png")]
    oracles.append(ctx.cases / "missing/expected/failure.json")
    check(all(path.exists() for path in oracles), "host oracle does not exist; denial cannot be tested")
    details = preflight(ctx.jar, ctx.jdk, src, dst, oracles)
    checks = [
        ("isolation-preflight", lambda: details),
        ("ruby-golden", lambda: success(ctx, "ruby")), ("azure-golden", lambda: success(ctx, "azure")),
        ("existing-empty-dir", lambda: success(ctx, "azure", True)),
        ("missing-clean", lambda: missing(ctx, False)), ("missing-preserves", lambda: missing(ctx, True)),
        ("wrong-rp-uuid", lambda: negative(ctx, "MANIFEST-001", change_manifest("uuid", "0a8bcbe4-d83e-4d84-96de-719284a547e5"))),
        ("wrong-rp-version", lambda: negative(ctx, "MANIFEST-001", change_manifest("version", [2, 0, 0]))),
        ("traversal", lambda: negative(ctx, "PATH-001", atlas("../not-an-asset"))),
        ("absolute-path", lambda: negative(ctx, "PATH-001", atlas("/not-an-asset"))),
        ("escaping-link", lambda: negative(ctx, "PATH-001", link_texture)),
        ("stack-zero", lambda: negative(ctx, "ITEM-003", stack(0))), ("stack-65", lambda: negative(ctx, "ITEM-003", stack(65))),
        ("stack-text", lambda: negative(ctx, "ITEM-003", stack("16"))), ("stack-float", lambda: negative(ctx, "ITEM-003", stack(16.0))),
        ("stack-bool", lambda: negative(ctx, "ITEM-003", stack(True))), ("duplicate-key", lambda: negative(ctx, "JSON-001", duplicate)),
        ("invalid-png", lambda: negative(ctx, "TEXTURE-002", lambda p: (p / "RP/textures/items/ruby.png").write_bytes(b"not a PNG"))),
        ("oversized-png-dimensions", lambda: negative(ctx, "TEXTURE-002", lambda p:
            (p / "RP/textures/items/ruby.png").write_bytes(png(bytes((0, 0, 0)), width=513)))),
        ("oversized-json-input", lambda: negative(ctx, "LIMIT-001", lambda p:
            (p / ITEM).write_bytes((p / ITEM).read_bytes() + b" " * 262_145))),
        ("unknown-atlas-key", lambda: negative(ctx, "ATLAS-001", lambda p: change_json(p / ITEM, lambda v:
            v["minecraft:item"]["components"]["minecraft:icon"]["textures"].update(default="absent_key")))),
        ("ambiguous-item-files", lambda: negative(ctx, "INPUT-002", lambda p:
            shutil.copyfile(p / ITEM, p / "BP/items/other.json"))),
        ("edited-missing-diagnostic", lambda: missing_edit(ctx)),
        ("two-writers-no-clobber", lambda: concurrent_valid_publish(ctx)),
        ("occupied-output", lambda: occupied(ctx)), ("unseen-stack", lambda: dynamic(ctx, False)),
        ("unseen-compound", lambda: dynamic(ctx, True)), ("clean-path-repeat", lambda: stable(ctx)),
    ]
    rows = []
    for name, test in checks:
        when = datetime.now(timezone.utc).isoformat(timespec="seconds")
        began = time.monotonic()
        try:
            observation = test()
            state = "PASS"
        except Exception as error:
            state = "BLOCKED" if isinstance(error, IsolationUnavailable) else "FAIL"
            observation = str(error)
        rows.append({"check": name, "status": state, "utc": when, "ms": round((time.monotonic()-began)*1000),
                     "observation": observation})
    return rows


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--jar", type=Path, required=True)
    parser.add_argument("--jdk", type=Path, required=True, help="JDK home with bin/java, mounted read-only")
    parser.add_argument("--cases", type=Path, required=True, help="frozen shared/cases, read by harness only")
    parser.add_argument("--nonce", help="replay nonce; default is freshly generated after jar build")
    args = parser.parse_args()
    nonce = args.nonce or secrets.token_hex(6)
    if not re.fullmatch("[a-f0-9]{12}", nonce):
        parser.error("nonce must be twelve lowercase hex digits")
    if not (args.jdk / "bin/java").is_file() or not args.jar.is_file():
        parser.error("missing JDK or converter JAR")
    with tempfile.TemporaryDirectory(prefix="b2j-blackbox-") as work:
        ctx = SimpleNamespace(cases=args.cases.resolve(strict=True), jar=args.jar.resolve(strict=True),
                              jdk=args.jdk.resolve(strict=True), work=Path(work), nonce=nonce)
        try:
            rows = run(ctx)
        except IsolationUnavailable as error:
            rows = [{"check": "isolation-preflight", "status": "BLOCKED", "observation": str(error)}]
    print(json.dumps({"schema": 1, "nonce": nonce, "checks": rows}, indent=2, ensure_ascii=False))
    return 0 if all(r["status"] == "PASS" for r in rows) else 1


if __name__ == "__main__":
    raise SystemExit(main())
