#!/usr/bin/env python3
"""Linux section controls, not a real analyzer or build.
Usage: python3 -B app/tests/installed_findings.py PRIVATE_INSTALL TEST_PROVIDER_JAR FROZEN_EXAMPLES
Only the disposable copy gets the injected SPI. The checkout, inputs and private installation are not modified.
"""
import json
import os
import shutil
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET
from pathlib import Path

from installed_cli import manifest, stamp


ID = "/minecraft:item/description/identifier"
COMP = "/minecraft:item/components/minecraft:"
NAME, STACK, ICON, GLINT = [COMP + part for part in
        ("display_name/value", "max_stack_size", "icon/textures/default", "glint")]
LIMA = "b2j_demo:lima"
ITEM = "BP/items/lima.json"
FIELDS = ("code", "severity", "item", "source", "property", "fidelity", "cause", "impact", "action", "remedy")
LABELS = ("Código", "Gravedad", "Identificador", "Origen", "Propiedad", "Fidelidad", "Causa", "Impacto", "Acción", "Remedio")
EXACT = [(code, "INFO", LIMA, ITEM, pointer, "EXACT") for code, pointer in
         (("EXACT-ID", ID), ("EXACT-NAME", NAME), ("EXACT-STACK", STACK), ("EXACT-ICON", ICON))]
MISSING = [("TEXTURE-001", "ERROR", "b2j_test:missing", "RP/textures/items/missing.png", ICON, "INVALID")]
BAD_NAME = [("ITEM-001", "ERROR", LIMA, ITEM, NAME, "INVALID")]
STRICT_LOSS = [("LOSS-001", "ERROR", LIMA, ITEM, GLINT, "UNSUPPORTED")]
PERMISSIVE = EXACT + [("LOSS-001", "WARNING", LIMA, ITEM, GLINT, "PARTIAL")]
CACHE = EXACT + [("CACHE-001", "ERROR", LIMA, "", "", "INVALID")]


def three_reports(report_dir, expected, status, mode, offline):
    raw = (report_dir / "report.json").read_text(encoding="utf-8")
    model = json.loads(raw)
    page = (report_dir / "report.html").read_text(encoding="utf-8")
    tree = ET.fromstring(page.removeprefix("<!doctype html>\n"))
    log = (report_dir / "conversion.log").read_text(encoding="utf-8")
    assert model["status"] == status and model["mode"] == mode.upper(), (model["status"], model["mode"])
    assert ("--offline" in model["command"].split()) == offline
    assert all(status in s and mode.upper() in s for s in (page, log))
    found = model["findings"]
    observed = [tuple(f[k] for k in FIELDS[:6]) for f in found]
    assert sorted(observed) == sorted(expected), (observed, expected)
    sections = tree.findall(".//section")
    parts = ("\n" + log).split("\nCódigo: ")[1:]
    assert len(sections) == len(found) == len(parts)
    for f, section, part in zip(found, sections, parts, strict=True):
        assert set(f) == set(FIELDS) and section.findtext("h3") == f["code"]
        paragraphs = [p.text for p in section.findall("p")]
        lines = ("Código: " + part).splitlines()
        for key, label in zip(FIELDS, LABELS, strict=True):
            line = label + ": " + (f[key] or "No indicado.")
            assert line in paragraphs and line in lines, (f["code"], key)
    # The literal is an input to the injected invalid-name case, not content to echo to the operator.
    assert all("§CLima" not in s for s in (raw, page, log))
    return model, page, log


def exercise(install, spi, examples):
    original = manifest(install)
    with tempfile.TemporaryDirectory(prefix="b2j-findings-") as tmp:
        root = Path(tmp)
        home = shutil.copytree(install, root / "test-install")
        shutil.copy2(spi, home / "lib" / "injected-test-providers.jar")
        work = root / "work"
        work.mkdir()
        inputs = shutil.copytree(examples, work / "inputs")
        for name, key, value in (("glint", "minecraft:glint", True),
                                  ("formatted", "minecraft:display_name", {"value": "§CLima"})):
            variant = shutil.copytree(inputs / "lima", inputs / name)
            item = variant / ITEM
            data = json.loads(item.read_text(encoding="utf-8"))
            data["minecraft:item"]["components"][key] = value
            item.write_text(json.dumps(data, ensure_ascii=False), encoding="utf-8")
        marker = root / "calls"

        def count():
            return len(marker.read_text().splitlines()) if marker.exists() else 0

        previous = None
        failures = 0
        connection_guides = {}
        jobs = [
            ("BA-01-lima", "lima", "strict", "", True, 0, "SUCCESS", 1, EXACT),
            ("BA-01-lima-permissive", "lima", "permissive", "", True, 0, "SUCCESS", 1, EXACT),
            ("AB-01-strict", "missing", "strict", "", True, 2, "REJECTED", 0, MISSING),
            ("AB-01-permissive", "missing", "permissive", "", True, 2, "REJECTED", 0, MISSING),
            ("BA-02-strict", "glint", "strict", "loss", True, 2, "REJECTED", 0, STRICT_LOSS),
            ("BA-02-permissive", "glint", "permissive", "loss", True, 0, "PARTIAL", 1, PERMISSIVE),
            ("BC-01-strict", "formatted", "strict", "formatted-name", True, 2, "REJECTED", 0, BAD_NAME),
            ("BC-01-permissive", "formatted", "permissive", "formatted-name", True, 2, "REJECTED", 0, BAD_NAME),
            ("swapped-ID-NAME", "lima", "strict", "swapped-pointers", True, 1, "FAILED", 0, []),
            ("CACHE-explicit-offline", "lima", "strict", "cache-failure", True, 1, "FAILED", 1, CACHE),
            ("CACHE-no-offline-flag", "lima", "strict", "cache-failure", False, 1, "FAILED", 1, CACHE),
        ]
        for name, pack, mode, scenario, offline, exit_code, status, expected_calls, findings in jobs:
            before, reports = count(), set(work.glob(".b2j-failure-*"))
            # Only synthetic trusted tests read these markers. No actual dependency resolution.
            env = dict(os.environ, E01_CONTROL_CASE=scenario, E01_CONTROL_MARKER=str(marker))
            args = [str(home / "bin/bedrock2java"), "convert", "--input", "inputs/" + pack,
                    "--output", name, "--mode", mode] + (["--offline"] if offline else [])
            run = subprocess.run(args, cwd=work, env=env, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                                 encoding="utf-8", timeout=40, check=False)
            try:
                calls = count() - before
                assert (run.returncode, calls) == (exit_code, expected_calls), (run.returncode, calls)
                dest = work / name
                assert dest.exists() == (exit_code == 0)
                extra = set(work.glob(".b2j-failure-*")) - reports
                assert len(extra) == (1 if exit_code else 0)
                report_dir = extra.pop() if exit_code else dest
                model, html, log = three_reports(report_dir, findings, status, mode, offline)
                if exit_code:
                    diag = ("ANALYSIS-001" if scenario == "swapped-pointers" else
                            "CACHE-001" if scenario == "cache-failure" else findings[0][0])
                    assert model["code"] == diag and all(diag in text for text in (run.stdout, html, log))
                    assert model["jar"] is None and "COMPILED" not in model["evidence"]
                else:
                    assert (dest / model["jar"]).is_file() and model["evidence"] == ["ANALYZED", "GENERATED", "COMPILED"]
                if scenario == "cache-failure":
                    guide = model.get("guidance", "")
                    assert model.get("offline") is offline and model["phase"] == "BUILD"
                    assert guide and guide in run.stdout
                    for label in ("Próximo paso", "Orientación"):
                        assert "<p>" + label + ": " + guide + "</p>" in html
                        assert label + ": " + guide in log.splitlines()
                    assert "caché privada" in guide and "verific" in guide
                    assert ("Con --offline" if offline else "Sin --offline") in guide
                    connection_guides[offline] = guide
                if previous is None and exit_code == 0:
                    previous = dest, manifest(dest)
                if previous:
                    assert manifest(previous[0]) == previous[1]
                assert str(root) not in run.stdout
                print(stamp(), "PASS", name, "exit", exit_code, "backend", calls, "findings", len(findings), flush=True)
            except AssertionError as error:
                print(stamp(), "FAIL", name, str(error), flush=True)
                failures += 1
        if connection_guides:
            assert len(set(connection_guides.values())) == 2
        assert original == manifest(install)
        return 1 if failures else 0


if __name__ == "__main__":
    if len(sys.argv) != 4 or sys.platform != "linux":
        raise SystemExit(__doc__)
    raise SystemExit(exercise(*(Path(arg).resolve(strict=True) for arg in sys.argv[1:])))
