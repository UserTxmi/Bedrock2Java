#!/usr/bin/env python3
"""Build the Linux x86-64 research CLI in a private cache; no global changes."""
import argparse
import fcntl
import hashlib
import json
import os
from pathlib import Path
import platform
import shutil
import subprocess
import sys
import tarfile
import tempfile
from urllib.request import urlopen

HERE = Path(__file__).resolve().parent
LOCK = json.loads((HERE / "build-lock.json").read_text(encoding="utf-8"))


def checked(path, url, expected, offline):
    if path.exists():
        with path.open("rb") as stream:
            if hashlib.file_digest(stream, "sha256").hexdigest() != expected:
                raise SystemExit(f"checksum mismatch: {path.name}")
        return
    if offline:
        raise SystemExit(f"not in offline cache: {path.name}")
    path.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.NamedTemporaryFile(dir=path.parent, delete=False) as target:
        tmp = Path(target.name)
        try:
            h = hashlib.sha256()
            with urlopen(url, timeout=100) as source:
                for block in iter(lambda: source.read(1024 * 1024), b""):
                    target.write(block)
                    h.update(block)
            if h.hexdigest() != expected:
                raise SystemExit(f"checksum mismatch: {path.name}")
            target.close()
            tmp.replace(path)
        finally:
            tmp.unlink(missing_ok=True)


def install(cache, key, offline):
    spec = LOCK[key]
    archive = cache / spec["archive"]
    checked(archive, spec["url"], spec["sha256"], offline)
    home = cache / spec["directory"]
    if not home.exists():
        with tempfile.TemporaryDirectory(dir=cache) as staging:
            if key == "java":
                with tarfile.open(archive, "r:gz") as bundle:
                    bundle.extractall(staging, filter="data")
            else:
                subprocess.run(["unzip", "-q", str(archive), "-d", staging], check=True)
            (Path(staging) / spec["directory"]).rename(home)
    return home


def verify(jar, jdk, deps, env):
    """Run remaining suites. Require actual nonempty per-check evidence, not only exit 0."""
    poet = deps / Path(LOCK["descriptor"]["path"]).name
    with tempfile.TemporaryDirectory(prefix="b2j-descriptor-") as tmp:
        subprocess.run(["sh", "research/javapoet/run.sh", str(poet), str(Path(tmp) / "output")],
                       cwd=HERE, env=env, check=True)
    cases = HERE.parents[2] / "docs/research/TECH-01/shared/cases"
    suites = [
        ("artifact", [str(jar)], {"no-comparison-or-generation-libraries", "executable-manifest"}),
        ("blackbox", ["--jdk", str(jdk), "--jar", str(jar), "--cases", str(cases)],
         {"isolation-preflight", "ruby-golden", "azure-golden", "missing-clean", "two-writers-no-clobber"}),
    ]
    for suite, args, required in suites:
        result = subprocess.run([sys.executable, "-B", f"tests/{suite}.py", *args], cwd=HERE, env=env,
                                stdout=subprocess.PIPE, text=True, check=False)
        print(result.stdout, end="", flush=True)
        result.check_returncode()  # Includes fail-closed isolation preflight.
        rows = json.loads(result.stdout)["checks"]
        names = {r["check"] for r in rows}
        if len(rows) != len(names) or not required <= names or not all(r["status"] == "PASS" for r in rows):
            raise SystemExit(f"{suite}: incomplete, duplicate or unsuccessful verification")
        print(f"PASS: {suite}: {len(rows)} individual checks", flush=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--cache", required=True, type=Path, help="private B-only tool/cache directory")
    parser.add_argument("--offline", action="store_true", help="deny any dependency download by this bootstrap")
    parser.add_argument("--probe", action="store_true", help="also run Jackson/Gson comparison tests")
    parser.add_argument("--verify", action="store_true", help="execute the five B verification suites, not just compile")
    args = parser.parse_args()
    if platform.system() != "Linux" or platform.machine() != "x86_64":
        parser.error("bootstrap pinned for Linux x86_64; no Windows toolchain claimed")
    cache = args.cache.resolve()
    if cache == HERE or HERE in cache.parents:
        parser.error("keep the private cache outside the source directory")
    cache.mkdir(mode=0o700, parents=True, exist_ok=True)
    # Shared immutable installers are safe for two independent section worktrees.
    with (cache / "bootstrap.lock").open("a") as lock:
        fcntl.flock(lock, fcntl.LOCK_EX)
        jdk = install(cache, "java", args.offline)
        gradle = install(cache, "gradle", args.offline)
        deps = cache / "deps"
        specs = list(LOCK["json"])
        if args.probe or args.verify:
            specs.append(LOCK["comparison"])
        if args.verify:
            specs.append(LOCK["descriptor"])
        for spec in specs:
            name = spec["path"].split("/")[-1]
            checked(deps / name, LOCK["maven"] + spec["path"], spec["sha256"], args.offline)
    # Never run build logic from an input pack. This Gradle project has no network repositories.
    env = {**os.environ, "JAVA_HOME": str(jdk), "GRADLE_USER_HOME": str(cache / "gradle-home")}
    env["PATH"] = str(jdk / "bin") + os.pathsep + env.get("PATH", "")
    project_cache = hashlib.sha256(str(HERE).encode()).hexdigest()[:16]
    command = [str(gradle / "bin/gradle"), "--offline", "--no-daemon", "--console=plain", "--max-workers=2",
               "--project-cache-dir", str(cache / ("project-" + project_cache)), "-Pb2jDeps=" + str(deps)]
    if args.verify:
        command.append("--rerun-tasks")
    command.extend(["compileTestJava", "check", "build"] if args.verify else ["jar"])
    if args.probe and not args.verify:
        command.append("jsonProbe")
    subprocess.run(command, cwd=HERE, env=env, check=True)
    jar = HERE / "build/libs/converter.jar"
    if args.verify:
        verify(jar, jdk, deps, env)
    print(jar)


if __name__ == "__main__":
    main()
