#!/usr/bin/env python3
"""Exercise real capture on Linux; the two SPIs are injected only in a disposable installation copy."""
import json
import os
import shutil
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET
from pathlib import Path

from installed_cli import manifest, sha, stamp

NOTE = b"Inert test note; no executable content.\n"


def aggregate(entries):
    return sha("".join(digest + "  " + name + "\n" for name, digest in sorted(entries.items())).encode())


def exercise(install, spi, examples):
    original = manifest(install)
    with tempfile.TemporaryDirectory(prefix="b2j-guidance-") as tmp:
        root = Path(tmp)
        home = shutil.copytree(install, root / "copy")
        shutil.copy2(spi, home / "lib" / "test-only.jar")
        work = root / "working"
        work.mkdir()
        src = shutil.copytree(examples / "lima", work / "private-input-37")
        analyzer = root / "analysis.calls"
        backend = root / "backend.calls"
        env = dict(os.environ, E01_ANALYZER_MARKER=str(analyzer), E01_CONTROL_MARKER=str(backend),
                   E01_CONTROL_CASE="")

        def run(output):
            return subprocess.run([str(home / "bin/bedrock2java"), "convert", "--input", src.name,
                                   "--output", output, "--mode", "strict", "--offline"], cwd=work,
                                  env=env, capture_output=True, encoding="utf-8", timeout=45, check=False)

        def calls():
            return tuple(p.read_text(encoding="ascii").splitlines() if p.exists() else []
                         for p in (analyzer, backend))

        # Positive control for both markers; keep its entire output as the previous result.
        frozen = manifest(src)
        prior = work / "private-previous-37"
        good = run(prior.name)
        assert good.returncode == 0 and "SUCCESS" in good.stderr
        assert calls() == (["analysis"], ["backend"])
        success = json.loads((prior / "report.json").read_text(encoding="utf-8"))
        previous = manifest(prior)
        assert success["status"] == "SUCCESS" and previous[success["jar"]] == success["hashes"][success["jar"]]
        assert {f["code"] for f in success["findings"]} == {"EXACT-ID", "EXACT-NAME", "EXACT-STACK", "EXACT-ICON"}
        assert manifest(src) == frozen
        print(stamp(), "PASS Lima: exit=0, calls=1/1, previous-manifest=" + aggregate(previous))

        (src / "plain.txt").write_bytes(NOTE)
        input_before = manifest(src)
        assert input_before == dict(frozen, **{"plain.txt": sha(NOTE)})
        before_calls = calls()
        dest = work / "private-next-37"
        bad = run(dest.name)
        assert bad.returncode == 1 and not dest.exists()
        assert calls() == before_calls
        assert manifest(prior) == previous and manifest(src) == input_before and manifest(install) == original
        reports = list(work.glob(".b2j-failure-*"))
        assert len(reports) == 1 and reports[0].is_dir()
        private = reports[0]
        recorded = manifest(private)
        assert set(recorded) == {"report.json", "report.html", "conversion.log"}
        machine = (private / "report.json").read_text(encoding="utf-8")
        model = json.loads(machine)
        assert (model["status"], model["code"], model["evidence"], model["findings"], model["jar"]) == (
            "FAILED", "PATH-001", [], [], None)
        assert model["hashes"] == {} and model["versions"] == {}
        page = (private / "report.html").read_text(encoding="utf-8")
        log = (private / "conversion.log").read_text(encoding="utf-8")
        advice = model["guidance"]
        paragraphs = [p.text for p in ET.fromstring(page.removeprefix("<!doctype html>\n")).findall(".//p")]
        assert "Próximo paso: " + advice in paragraphs and "Próximo paso: " + advice in log.splitlines()
        assert "Bedrock2Java: PATH-001. " + advice in bad.stderr.splitlines()
        for projection in (bad.stdout + bad.stderr, machine, page, log):
            assert all(s not in projection for s in (str(root), src.name, dest.name, prior.name,
                                                      "plain.txt", NOTE.decode("ascii").strip()))
        print(stamp(), "PASS extra file: exit=1/PATH-001, calls=0/0, FAILED, no evidence or JAR, four matching projections")
        print("input-manifest=" + aggregate(input_before), "note-sha256=" + sha(NOTE),
              "failure-reports=" + aggregate(recorded), "guidance-sha256=" + sha(advice.encode()))
        print("PATH-001:", advice, flush=True)  # Validated, static, non-identifying guidance only.
        assert all(s in advice.lower() for s in ("nombre", ".json", ".png", "inesperad", "enlace",
                                                 "entrada", "salida", "separad")), "PATH-001: incomplete guidance"
        print(stamp(), "PASS PATH-001 guidance covers alternatives without exposing operator data")


if __name__ == "__main__":
    if not __debug__:
        raise SystemExit("This assertion-based test must not run with -O.")
    if sys.platform != "linux" or len(sys.argv) != 4:
        raise SystemExit("Linux: installed_capture_guidance.py PRIVATE_INSTALL TEST_PROVIDER_JAR EXAMPLES")
    exercise(*(Path(arg).resolve(strict=True) for arg in sys.argv[1:]))
