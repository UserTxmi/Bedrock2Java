#!/usr/bin/env python3
"""Build a standalone, deterministic experiment JAR outside the source tree. Only pinned inputs enter it."""
import hashlib
import io
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import urllib.request
import zipfile

HERE = Path(__file__).resolve().parent
REPO = "https://repo.maven.apache.org/maven2/"
ARTIFACTS = [
    ("com/fasterxml/jackson/core/jackson-core/2.23.1/jackson-core-2.23.1.jar",
     "1c12e69c46a89eef0d503b7e34bf9c9571e7e1d1b01e700b64bfea6f09c9b0c2", "jackson-core"),
    ("com/palantir/javapoet/javapoet/0.24.0/javapoet-0.24.0.jar",
     "5c3e67c253150147ddd553f5ec36c5bd2febbf6d49141f7dd5871df97c73eb21", "javapoet"),
]

def verified(data, digest):
    if hashlib.sha256(data).hexdigest() != digest:
        raise SystemExit("Pinned SHA-256 mismatch; no artifact produced.")
    return data

def dependency(rel, digest):
    cache = os.environ.get("EMITTER_DEP_CACHE")
    file = Path(cache) / Path(rel).name if cache else None
    if file and file.is_file():
        return verified(file.read_bytes(), digest)
    with urllib.request.urlopen(REPO + rel, timeout=45) as response:
        data = verified(response.read(8 << 20), digest)
    if file:
        file.parent.mkdir(parents=True, exist_ok=True)
        with file.open("xb") as writer:
            writer.write(data)
    return data

def build(control, dest):
    if dest.exists() or dest.is_symlink() or not dest.parent.is_dir():
        raise SystemExit("Choose a new JAR path in an existing directory.")
    contents = {"META-INF/MANIFEST.MF": b"Manifest-Version: 1.0\r\nMain-Class: dev.bedrock2java.emitter.Main\r\n\r\n"}
    for line in (HERE / "template.sha256").read_text(encoding="ascii").splitlines():
        digest, rel = line.split("  ", 1)
        contents["template/" + rel] = verified((control / rel).read_bytes(), digest)
    contents["META-INF/licenses/javapoet/LICENSE"] = contents["template/LICENSE.txt"]
    contents["META-INF/licenses/THIRD-PARTY.txt"] = (HERE / "THIRD-PARTY.txt").read_bytes()
    with tempfile.TemporaryDirectory() as tmp:
        work = Path(tmp)
        classes = work / "classes"
        classes.mkdir()
        jars = []
        for rel, digest, name in ARTIFACTS:
            binary = dependency(rel, digest)
            jar = work / Path(rel).name
            jar.write_bytes(binary)
            jars.append(str(jar))
            with zipfile.ZipFile(io.BytesIO(binary)) as z:
                for path in z.namelist():
                    if path.startswith("com/") and path.endswith(".class"):
                        if path in contents:
                            raise SystemExit("Duplicated library class.")
                        contents[path] = z.read(path)
                    elif "LICENSE" in path or "NOTICE" in path:
                        contents[f"META-INF/licenses/{name}/{Path(path).name}"] = z.read(path)
        javac = str(Path(os.environ["JAVA_HOME"]) / "bin" / "javac") if "JAVA_HOME" in os.environ else "javac"
        subprocess.run([javac, "--release", "25", "-proc:none", "-encoding", "UTF-8",
                        "-cp", os.pathsep.join(jars), "-d", str(classes),
                        *sorted(str(p) for p in (HERE / "src").rglob("*.java"))], check=True)
        for f in classes.rglob("*.class"):
            contents[f.relative_to(classes).as_posix()] = f.read_bytes()
        out = work / "emitter.jar"
        with zipfile.ZipFile(out, "w") as z:
            for path in sorted(contents, key=lambda p: (p != "META-INF/MANIFEST.MF", p)):
                entry = zipfile.ZipInfo(path, (2000, 1, 1, 0, 0, 0))
                entry.create_system = 3
                entry.external_attr = 0o100644 << 16
                entry.compress_type = zipfile.ZIP_DEFLATED
                z.writestr(entry, contents[path])
        with dest.open("xb") as target, out.open("rb") as source:
            shutil.copyfileobj(source, target)
    print(f"{hashlib.sha256(dest.read_bytes()).hexdigest()}  {dest.name}")

if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit("usage: build.py TRUSTED_CONTROL NEW_EMITTER_JAR")
    build(Path(sys.argv[1]), Path(sys.argv[2]))
