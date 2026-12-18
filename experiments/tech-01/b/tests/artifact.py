"""Inspect the actual distributable, not just the source tree. No third-party modules."""

import argparse
import hashlib
import json
from pathlib import Path
from zipfile import ZipFile


def inspect(jar):
    with ZipFile(jar) as archive:
        files = set(archive.namelist())
        manifest = archive.read("META-INF/MANIFEST.MF").decode("utf-8")
        main_prefixes = ("dev/bedrock2java/tech01b/", "org/bedrock2java/tech01/b/domain/")
        app = [n for n in files if n.startswith(main_prefixes) and n.endswith(".class")]
        literals = (b"b2j_test:ruby", b"b2j_test:azure", b"b2j_test:missing", b"/expected/payload",
                    b"expected/failure.json", b"5e2e3182c6a049dd4757e2ec6e5c7855",
                    b"93478d8f5eb117bdf25ddc0d132b6c6f")
        checks = {
            "container-crcs": archive.testzip() is None,
            "no-duplicate-members": len(files) == len(archive.namelist()),
            "executable-manifest": "Main-Class: dev.bedrock2java.tech01b.Converter" in manifest,
            "java25-entrypoint": int.from_bytes(archive.read("dev/bedrock2java/tech01b/Converter.class")[6:8], "big") == 69,
            "typed-domain-included": "org/bedrock2java/tech01/b/domain/ItemPipeline.class" in files,
            "runtime-parser-included": "com/fasterxml/jackson/databind/ObjectMapper.class" in files,
            "no-comparison-or-generation-libraries": not any(n.startswith(("com/google/gson/", "com/palantir/")) for n in files),
            "no-embedded-oracles-or-png": not any("/expected/" in ("/" + n) or n.lower().endswith(".png") for n in files),
            "no-fixture-literals-in-section-classes": bool(app) and not any(
                marker in archive.read(n) for n in app for marker in literals),
            "no-section-test-classes": not any("Test.class" in n or "DescriptorProbe" in n for n in app),
            "dependency-notices": all(any(n.startswith("META-INF/third-party/jackson-" + name) and "LICENSE" in n
                                          for n in files) for name in ("annotations", "core", "databind")),
            "project-license": any(n.startswith("META-INF/") and "third-party/" not in n
                                   and "LICENSE" in n and b"Apache License" in archive.read(n) for n in files),
        }
    return {"artifact": jar.name, "bytes": jar.stat().st_size, "sha256": hashlib.sha256(jar.read_bytes()).hexdigest(),
            "checks": [{"check": k, "status": "PASS" if v else "FAIL"} for k, v in checks.items()]}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("jar", type=Path)
    report = inspect(parser.parse_args().jar)
    print(json.dumps(report, indent=2))
    raise SystemExit(0 if all(row["status"] == "PASS" for row in report["checks"]) else 1)
