#!/usr/bin/env python3
"""Reconstruct the pinned three-tree composition without merging or committing it."""
import argparse
import hashlib
import os
from pathlib import Path
import subprocess
import tempfile

BASE = "341a36ad1bb246c83429bcca4e02ef14f1eb56ef"
PINS = {
    "a": ("f1f3bd81569df217b52a86488924b0d6a15c6ed9", "ff95ed50ae4de42898606fbffd7477c3de578fe8", 33),
    "b": ("fa116df7fdfb2ef325357de69bac20e0cb05573a", "b4460d68d32deb32614feb38082aa81268a19564", 42),
    "c": ("f4da03d517f14aa7b281793851d9c8a78de83f92", "e6d1620b58e339033357b3dff2a3aef518968363", 45),
}
SUBTREE = "aae5e5196819d1ad07f48adfdd61e82e2b96fb73"
FROZEN_SUM = "87c62275256cc298555b201bcface3a5ef96ab2c3ef1571da22e73cbaa3a1eea"


def require(truth, label):
    if not truth:
        raise ValueError(label)


def private_parent(path):
    require(path.is_absolute() and path.parent.resolve(strict=True) == path.parent, "absolute real parent required")
    st = path.parent.stat()
    require(st.st_uid == os.getuid() and not st.st_mode & 0o077, "parent must be private and owned")
    require(not path.exists() and not path.is_symlink(), "destination already exists")


def git(repo, *args, env=None, payload=None):
    return subprocess.run(["git", "-C", str(repo), *args], check=True, env=env, input=payload,
                          stdout=subprocess.PIPE).stdout


def assemble(repo, out):
    private_parent(out)
    require(repo.is_absolute() and repo == repo.resolve(strict=True), "repository must be an absolute real path")
    require(not out.is_relative_to(repo) and not repo.is_relative_to(out), "overlap")
    for section, (rev, tree, count) in PINS.items():
        root = f"experiments/tech-01/{section}"
        git(repo, "merge-base", "--is-ancestor", BASE, rev)
        require(git(repo, "rev-parse", f"{rev}:{root}").decode().strip() == tree, "wrong section tree")
        paths = git(repo, "diff", "--no-renames", "--name-status", "-z", BASE, rev).split(b"\0")[:-1]
        require(len(paths) == 2 * count and all(x == b"A" for x in paths[::2])
                and all(p.startswith((root + "/").encode()) for p in paths[1::2]), "section drift")
    git(repo, "worktree", "add", "-q", "--detach", str(out), BASE)
    frozen = out / "docs/research/TECH-01"
    require(hashlib.sha256((frozen / "SHA256SUMS").read_bytes()).hexdigest() == FROZEN_SUM, "frozen manifest")
    subprocess.run(["sha256sum", "-c", "--quiet", "SHA256SUMS"], cwd=frozen, check=True)
    with tempfile.TemporaryDirectory(dir=out.parent) as temp:
        env = {**os.environ, "GIT_INDEX_FILE": str(Path(temp) / "index")}
        git(out, "read-tree", BASE, env=env)
        for section, (_, tree, _) in PINS.items():
            git(out, "read-tree", f"--prefix=experiments/tech-01/{section}/", tree, env=env)
        full = git(out, "write-tree", env=env).decode().strip()
        require(git(out, "rev-parse", f"{full}:experiments/tech-01").decode().strip() == SUBTREE, "assembly drift")
        paths = git(out, "ls-files", "-z", "experiments/tech-01", env=env)
        require(len(paths.split(b"\0")[:-1]) == 120, "path count")
        git(out, "checkout-index", "--stdin", "-z", env=env, payload=paths)
        for line in git(out, "ls-files", "-s", "-z", "experiments/tech-01", env=env).split(b"\0")[:-1]:
            info, name = line.decode().split("\t")
            mode, oid, stage = info.split()
            p = out / name
            require(stage == "0" and mode in ("100644", "100755") and p.is_file() and not p.is_symlink(), "unsafe entry")
            require(bool(p.stat().st_mode & 0o111) == (mode == "100755"), "execute bits")
            require(git(out, "hash-object", "--path=" + name, name, env=env).decode().strip() == oid,
                    "checked-out byte identity after applying repository attributes")
    print("PASS 120 files; experiments/tech-01 tree", SUBTREE, "full tree", full)


if __name__ == "__main__":
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("repo", type=Path)
    ap.add_argument("out", type=Path)
    args = ap.parse_args()
    assemble(args.repo, args.out)
