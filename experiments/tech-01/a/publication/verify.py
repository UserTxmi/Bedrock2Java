#!/usr/bin/env python3
"""Verify the A2 public experiment, read-only, against a local clone."""
import argparse
import hashlib
import json
from pathlib import Path
import struct
import subprocess
import zlib

PREFIX = "experiments/tech-01/a/transport-copy"


def git(repo, *args):
    return subprocess.check_output(["git", "-C", str(repo), *args])


def require(condition, message):
    if not condition:
        raise SystemExit(f"FAIL: {message}")


def expected(repo, base, color):
    """Reuse the frozen synthetic icon; insert a valid non-executable PNG comment."""
    src = f"docs/research/TECH-01/shared/cases/{color}/expected/payload/icon.png"
    original = git(repo, "show", f"{base}:{src}")
    require(original[:8] == b"\x89PNG\r\n\x1a\n" and original[-8:-4] == b"IEND",
            "unexpected source PNG")
    data = b"Comment\0TECH-01 A2 original transport copy: " + color.encode("ascii")
    part = b"tEXt" + data
    chunk = struct.pack(">I", len(data)) + part + struct.pack(">I", zlib.crc32(part))
    return {
        "pixel.png": original[:-12] + chunk + original[-12:],
        "note.txt": f"TECH-01 A2 · synthetic {color}\n".encode("utf-8"),
    }


def check_row(repo, row, base, parent, checkout):
    oid = row["commit"]
    require(git(repo, "show", "-s", "--format=%P", oid).decode().strip() == parent
            == row["parent"], f"wrong parent: {oid}")
    tree = git(repo, "rev-parse", f"{oid}^{{tree}}").decode().strip()
    require(tree == row["tree"], f"wrong full tree: {oid}")
    phase = row["phase"]
    want = {} if phase == "remove" else expected(repo, base, {"add": "ruby", "update": "azure"}[phase])
    require(set(row["files"]) == set(want), f"wrong manifest files: {phase}")
    paths = [f"{PREFIX}/{name}" for name in ["note.txt", "pixel.png"]]
    changes = git(repo, "diff", "--name-only", parent, oid).decode().splitlines()
    require(sorted(changes) == sorted(paths), f"unexpected diff paths: {oid}")
    entries = git(repo, "ls-tree", "-r", oid, "--", PREFIX).decode().splitlines()
    require(len(entries) == len(want), f"unexpected file count: {oid}")
    for name in ("note.txt", "pixel.png"):
        path = f"{PREFIX}/{name}"
        if name not in want:
            if checkout:
                require(not (repo / path).exists(), f"not deleted: {name}")
            continue
        info, data = row["files"][name], want[name]
        raw = git(repo, "show", f"{oid}:{path}")
        require(f"100644 blob {info['blob']}\t{path}" in entries, f"wrong Git entry: {path}")
        require(raw == data, f"raw blob differs: {path}")
        require(len(raw) == info["bytes"], f"size differs: {path}")
        require(hashlib.sha256(raw).hexdigest() == info["sha256"], f"digest differs: {path}")
        if checkout:
            require((repo / path).read_bytes() == data, f"worktree bytes differ: {path}")
    return oid


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("checkout", type=Path, help="clean clone containing the auxiliary branch's history")
    parser.add_argument("--worktree", choices=["add", "update", "remove"],
                        help="also require HEAD and checkout bytes to match this phase")
    args = parser.parse_args()
    repo = args.checkout.resolve()
    with Path(__file__).with_name("objects.json").open(encoding="utf-8") as stream:
        m = json.load(stream)
    parent = m["base"]
    require(git(repo, "rev-parse", f"{parent}^{{tree}}").decode().strip() == m["base_tree"], "base tree")
    require([r["phase"] for r in m["observations"]] == ["add", "update", "remove"], "phase sequence")
    require(m["observations"][-1]["tree"] == m["base_tree"], "disposable copy not removed")
    for row in m["observations"]:
        use_checkout = row["phase"] == args.worktree
        if use_checkout:
            require(git(repo, "rev-parse", "HEAD").decode().strip() == row["commit"], "wrong checkout")
        parent = check_row(repo, row, m["base"], parent, use_checkout)
    print(f"PASS: three one-parent transitions, trees and all raw blobs; checkout={args.worktree or 'not requested'}")


if __name__ == "__main__":
    main()
