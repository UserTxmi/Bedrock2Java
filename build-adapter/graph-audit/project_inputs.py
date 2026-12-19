"""Audit-only, offline copier for an already populated private Workspace.cache; never used by the Backend."""
import hashlib
import os
from pathlib import Path
import stat
import sys
import tempfile
from urllib.parse import urlsplit

CATALOG = "94b20051f58813d27b046cc2dc566c53283a841c9c11777ee99fbbefdd1f6145"
LOCKS = ("official-v1.lock", "mojang-linux-v1.lock", "official-direct-v1.lock", "official-r2-v1.lock")
MAVEN = {"repo.maven.apache.org": "/maven2/", "maven.fabricmc.net": "/", "libraries.minecraft.net": "/"}
SPECIAL = {"gradle-dist", "mc-client", "mc-server", "mc-version"}


def inputs():
    trust = Path(__file__).resolve().parents[1] / "src/main/resources/org/bedrock2java/e01/adapter"
    rows = [line for lock in LOCKS for line in (trust / lock).read_text("ascii").splitlines()
            if line and not line.startswith("#")]
    rows.sort(key=lambda line: line.split(" ", 1)[0])
    if hashlib.sha256(("\n".join(rows) + "\n").encode("ascii")).hexdigest() != CATALOG:
        raise ValueError("Unreviewed bundled catalog; do not update this fingerprint to bypass the audit")
    return [row.split(" ") for row in rows]


def main():
    if len(sys.argv) != 3:
        raise SystemExit("Usage: python3 project_inputs.py PRIVATE_WORKSPACE_CACHE EXISTING_EMPTY_PRIVATE_DIR")
    os.umask(0o077)
    cache, parent = (Path(arg).absolute() for arg in sys.argv[1:])
    for p in (cache, parent):
        meta = p.lstat()
        if (not stat.S_ISDIR(meta.st_mode) or p.resolve(strict=True) != p or
                meta.st_uid != os.getuid() or meta.st_mode & 0o077):
            raise ValueError("Require owned private real directories")
    if any(parent.iterdir()):
        raise ValueError("Destination must be empty")
    snapshot = cache / ("e01-objects-" + CATALOG)
    if snapshot.resolve(strict=True) != snapshot or not snapshot.is_dir():
        raise ValueError("Missing real snapshot")
    rows = inputs()
    if set(p.name for p in snapshot.iterdir()) != {row[0] for row in rows}:
        raise ValueError("Unexpected or missing snapshot member")
    with tempfile.TemporaryDirectory(prefix=".stage-", dir=parent) as temporary:
        repo = Path(temporary) / "repository"
        repo.mkdir(mode=0o700)
        done = {}
        for name, size, expected, url in rows:
            origin = urlsplit(url)
            out = None
            if origin.hostname in MAVEN:
                prefix = MAVEN[origin.hostname]
                if not origin.path.startswith(prefix):
                    raise ValueError("Unrecognized official origin")
                rel = origin.path[len(prefix):]
                if not rel or any(part in (".", "..", "") for part in rel.split("/")):
                    raise ValueError("Unrecognized catalog path")
                if rel in done and done[rel] != (size, expected):
                    raise ValueError("Inconsistent duplicate Maven path")
                if rel not in done:
                    target = repo / rel
                    target.parent.mkdir(parents=True, exist_ok=True, mode=0o700)
                    out = target.open("xb")
                done[rel] = (size, expected)
            elif name not in SPECIAL:
                raise ValueError("Unrecognized non-Maven input")
            d, n = hashlib.sha256(), 0
            try:
                with os.fdopen(os.open(snapshot / name, os.O_RDONLY | os.O_NOFOLLOW), "rb") as source:
                    st = os.fstat(source.fileno())
                    if not stat.S_ISREG(st.st_mode) or st.st_nlink != 1 or st.st_size != int(size):
                        raise ValueError("Invalid source file: " + name)
                    while block := source.read(1 << 16):
                        n += len(block)
                        if n > int(size):
                            raise ValueError("Invalid length: " + name)
                        d.update(block)
                        if out:
                            out.write(block)
                if n != int(size) or d.hexdigest() != expected:
                    raise ValueError("Integrity mismatch: " + name)
            finally:
                if out:
                    out.close()
            if out:
                target.chmod(0o400)
        if len(done) != 264:
            raise ValueError("Wrong projected path count")
        for here, _, _ in os.walk(repo, topdown=False):
            if Path(here) != repo:
                Path(here).chmod(0o500)
        repo.rename(parent / "repository")
        (parent / "repository").chmod(0o500)
    print(f"PASS: independently verified {len(rows)} catalog objects; {len(done)} unique Maven files")


if __name__ == "__main__":
    main()
