"""Section-only N1/N2 installed tests; run inside the private detached launcher capsule in VERIFY.md.

pack reads only the named test classes from :app:testClasses; run uses a separate copy of the
installation. By default run passes only complete cases (safe for comparison with the previous
revision). --corrected additionally executes the rejection controls against the corrected build.
"""
import argparse
import hashlib
import os
from pathlib import Path
import resource
import shutil
import subprocess
import sys
import tempfile
import time
import zipfile


APP = "org/bedrock2java/e02/app/"
TEST = "org/bedrock2java/inspect/"
PORTS = "org.bedrock2java.e02.app.R3NamePorts"
SERVICES = "META-INF/services/org.bedrock2java.inspect.Inspection$"


def pack(classes, dest):
    files = {}
    for prefix in (APP+"R3NamePorts", APP+"R3NameSamples", APP+"R2RoleSamples", TEST+"GoldenTools", TEST+"Samples"):
        path = classes / (prefix + ".class")
        if not path.is_file():
            raise ValueError("Missing a compiled test class")
        for p in [path, *path.parent.glob(path.stem + "$*.class")]:
            files[p.relative_to(classes).as_posix()] = p.read_bytes()
    files.update({SERVICES+role: (PORTS+"$Source"+role+"\n").encode() for role in ("Reader", "Reporter")})
    with zipfile.ZipFile(dest, "x") as archive:
        for name, contents in sorted(files.items()):
            entry = zipfile.ZipInfo(name, (2020, 1, 1, 0, 0, 0))
            entry.compress_type = zipfile.ZIP_DEFLATED
            archive.writestr(entry, contents)


def snapshot(root):
    return {p.relative_to(root).as_posix(): ("dir" if p.is_dir() else hashlib.sha256(p.read_bytes()).hexdigest())
            for p in root.rglob("*")}


def digest(index):
    return hashlib.sha256("".join(k+"\t"+v+"\n" for k, v in sorted(index.items())).encode()).hexdigest()


def run(dist, controls, corrected):
    if os.getuid() == 0:
        raise SystemExit("The qualified storage/UID setup from VERIFY.md is required")
    dist, controls = dist.resolve(strict=True), controls.resolve(strict=True)
    start = time.monotonic()
    original = snapshot(dist)
    cases = [("N1", "INTACT"), ("N2", "INTACT")]
    if corrected:
        cases += [("N1", "OMIT_MATCH_ROW"), ("N1", "OMIT_NAMED_ROW"), ("N2", "OMIT_NAMED_RESULT")]
    problems = 0
    with tempfile.TemporaryDirectory(prefix="r3names-") as temp:
        base = Path(temp)
        tool = base / "tool"
        shutil.copytree(dist, tool)
        shutil.copyfile(controls, tool / "lib" / "r3-private-control.jar")
        java = str(Path(os.environ["JAVA_HOME"]) / "bin" / "java")
        for serial, (v, change) in enumerate(cases):
            root = base / ("case-" + str(serial))
            root.mkdir(mode=0o700)
            subprocess.run([java, "-Xmx256m", "-cp", str(tool / "lib" / "*"), PORTS, v, str(root)],
                           cwd=root, check=True, timeout=15, stdout=subprocess.DEVNULL)
            previous = root / "previous"
            previous.mkdir()
            (previous / "keep").write_bytes(b"previous synthetic result\n")
            before = snapshot(root)
            dest = root / "result"
            env = dict(os.environ, R3_TEST_VECTOR=v, R3_TEST_CHANGE=change)
            call = subprocess.run([str(tool / "bin" / "bedrock2java"), "inspect", "--input", str(root/"input"),
                                   "--output", str(dest)], env=env, cwd=root, capture_output=True,
                                  text=True, timeout=40)
            lines = call.stderr.splitlines()
            counts = tuple(lines.count("TEST-PORT:"+role) for role in ("Reader", "Reporter"))
            after = snapshot(root)
            expected = snapshot(root/"expected")
            exact = (call.returncode == 0 and dest.is_dir() and snapshot(dest) == expected
                     and set(expected) == {"report.html", "inspection.log", "report.json"})
            clean = (call.returncode == 1 and not dest.exists() and
                     any(line.startswith("Bedrock2Java: CONTRACT-001.") for line in lines))
            if exact:
                after = {k: val for k, val in after.items() if k != "result" and not k.startswith("result/")}
            preserved = before == after and original == snapshot(dist)
            passed = counts == (1, 1) and preserved and (exact if change == "INTACT" else clean)
            problems += int(not passed)
            print(v, change, "PASS" if passed else "FAIL", "exit", call.returncode,
                  "exact", exact, "contractReject", clean, "calls", counts, "preserved", preserved,
                  "expectedSHA256", digest(expected), flush=True)
    print("Cases:", len(cases), "failures:", problems, "seconds:", round(time.monotonic()-start, 3),
          "largest-waited-child-KiB:", resource.getrusage(resource.RUSAGE_CHILDREN).ru_maxrss)
    return int(bool(problems))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    cmd = parser.add_subparsers(dest="command", required=True)
    build = cmd.add_parser("pack")
    build.add_argument("classes", type=Path)
    build.add_argument("dest", type=Path)
    use = cmd.add_parser("run")
    use.add_argument("dist", type=Path)
    use.add_argument("controls", type=Path)
    use.add_argument("--corrected", action="store_true")
    args = parser.parse_args()
    if args.command == "pack":
        pack(args.classes, args.dest)
    else:
        sys.exit(run(args.dist, args.controls, args.corrected))
