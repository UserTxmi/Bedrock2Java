#!/usr/bin/env python3
"""Validate the build's JARs, bundled dependency and JUnit XML; print portable evidence."""
import argparse
from hashlib import sha256
import json
from pathlib import Path
from xml.etree import ElementTree
from zipfile import ZipFile

MODULES = (("descriptor", "SmokeDescriptor"), ("smoke-app", "SmokeMain"))
TESTS = {"exercisesBothModulesAndRuntimeJsonDependency", "rejectsMalformedSyntheticJson",
         "rejectsAnUnsupportedSchemaVersion"}


def require(condition, message):
    if not condition:
        raise SystemExit(message)


def fingerprint(path):
    return {"bytes": path.stat().st_size, "sha256": sha256(path.read_bytes()).hexdigest()}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("project", type=Path, help="A4 smoke project after gradlew clean build.")
    root = parser.parse_args().project
    tests = ElementTree.parse(root / "smoke-app/build/test-results/test/TEST-b2j.smoke.SmokeMainTest.xml").getroot()
    counts = {key: int(tests.attrib[key]) for key in ("tests", "failures", "errors", "skipped")}
    found = {case.attrib["name"].removesuffix("()") for case in tests.findall("testcase")}
    require(found == TESTS and counts == {"tests": len(TESTS), "failures": 0, "errors": 0, "skipped": 0},
            "Expected all three JUnit smoke tests to pass.")
    report = {"junit": counts, "class_major": 69, "artifacts": {}}
    distribution = root / "smoke-app/build/distributions/smoke-app-0.1.0.zip"
    with ZipFile(distribution) as archive:
        names = archive.namelist()
        bundled = {"jackson-annotations-2.23.jar", "jackson-core-2.23.1.jar", "jackson-databind-2.23.1.jar"}
        actual = {Path(name).name for name in names if "/lib/jackson-" in name}
        require(actual == bundled, "Missing the expected versioned Jackson JARs in the distribution.")
        report["bundled_dependencies"] = sorted(actual)
        for name, class_name in MODULES:
            jar = root / name / f"build/libs/{name}-0.1.0.jar"
            with ZipFile(jar) as jar_zip:
                code = jar_zip.read(f"b2j/smoke/{class_name}.class")
                require(code[:4] == b"\xca\xfe\xba\xbe" and int.from_bytes(code[6:8], "big") == 69,
                        f"{name} did not contain its expected Java 25 class.")
            report["artifacts"][jar.name] = fingerprint(jar)
            require(sha256(archive.read(f"smoke-app-0.1.0/lib/{jar.name}")).hexdigest()
                    == report["artifacts"][jar.name]["sha256"],
                    f"Distribution did not bundle the same {jar.name} bytes.")
    report["artifacts"][distribution.name] = fingerprint(distribution)
    print(json.dumps(report, indent=2, sort_keys=True))


if __name__ == "__main__":
    main()
