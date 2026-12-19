"""Linux evidence probe: no production fixture classpaths, repository mount, expected bytes or original host input roots."""
import base64
import hashlib
import json
import os
from pathlib import Path
import shutil
import struct
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[3]
HERE = Path(__file__).resolve().parent


def word(s):
    b = s.encode("ascii")
    return struct.pack(">H", len(b)) + b


def main():
    if not __debug__:
        raise SystemExit("BLOCKED: optimization disables Python assertions")
    java = Path(os.environ["JAVA_HOME"]).resolve()
    cache = Path(os.environ["GRADLE_USER_HOME"]).resolve()
    jars = []
    for name in ("contracts", "bedrock", "analysis"):
        found = list((ROOT / name / "build/libs").glob("*.jar"))
        if len(found) != 1:
            raise SystemExit("BLOCKED: expected exactly one built JAR for " + name)
        jars.extend(found)
    jars += sorted((cache / "b2j").glob("jackson-*.jar"))
    if len(jars) != 6 or shutil.which("bwrap") is None:
        raise SystemExit("BLOCKED: prepare the three section jars, three Jackson locks and bubblewrap")
    with tempfile.TemporaryDirectory(prefix="e01-snapshot-probe-") as tmp:
        out = Path(tmp) / "caller"
        out.mkdir()
        subprocess.run([str(java/"bin/javac"), "--release", "25", "-cp", str(jars[0]), "-d", str(out),
                        str(HERE/"SnapshotProbe.java")], check=True)
        # Only the runtime, libraries, compiled caller and six classpath files are mounted.
        cmd = ["bwrap", "--die-with-parent", "--new-session", "--unshare-pid", "--clearenv", "--ro-bind", str(java), "/jdk",
               "--ro-bind", "/usr/lib", "/lib", "--ro-bind", "/usr/lib64", "/lib64", "--dev", "/dev",
               "--proc", "/proc", "--tmpfs", "/tmp", "--dir", "/cp", "--ro-bind", str(out), "/caller",
               "--setenv", "HOME", "/tmp", "--setenv", "LANG", "C.UTF-8"]
        mounted = []
        for j in jars:
            target = "/cp/" + j.name
            cmd += ["--ro-bind", str(j), target]
            mounted.append(target)
        cmd += ["/jdk/bin/java", "-XX:-UsePerfData", "-cp", ":".join(["/caller", *mounted]), "SnapshotProbe"]
        for case in ("ruby", "azure", "lima", "missing"):
            input_dir, oracle_dir = ROOT/"examples"/case, ROOT/"vectors"/case
            # Assert these paths exist on the runner first, then actually attempt opens inside the sandbox.
            outside = [next(input_dir.rglob("manifest.json")), *sorted(oracle_dir.iterdir())]
            assert all(p.is_file() for p in outside)
            supplied = {str(p.relative_to(input_dir)): p.read_bytes() for p in sorted(input_dir.rglob("*")) if p.is_file()}
            for mode in ("STRICT", "PERMISSIVE"):
                wire = word(mode) + struct.pack(">i",len(supplied))
                for path, value in supplied.items():
                    wire += word(path) + struct.pack(">i",len(value)) + value
                run = subprocess.run([*cmd, *map(str,outside)], input=wire, stdout=subprocess.PIPE, check=True, timeout=30)
                fields = run.stdout.decode("utf-8").strip().split("\t")
                if case == "missing":
                    golden = json.loads((oracle_dir/"failure.json").read_text())
                    assert fields == ["NO",golden["code"],golden["id"],golden["source"]], fields
                else:
                    golden = json.loads((oracle_dir/"plan.json").read_text())
                    assert fields[:5] == ["OK",str(golden["schema"]),golden["pack"],golden["modId"],golden["id"]]
                    assert base64.b64decode(fields[5]).decode("utf-8") == golden["name"]
                    assert fields[6:11] == [str(golden["stack"]),golden["itemSource"],golden["iconSource"],
                                           golden["textureKey"],golden["pngSha256"]]
                    png = base64.b64decode(fields[11])
                    assert png == (oracle_dir/"icon.png").read_bytes() and hashlib.sha256(png).hexdigest() == fields[10]
                print("PASS",case,mode,"snapshot only; host inputs/oracles absent; no Vectors class")


if __name__ == "__main__":
    main()
