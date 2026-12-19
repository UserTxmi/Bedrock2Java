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
# Independent expectations for our test-only SPI. These are not a production dictionary:
# A transports safe provider prose, it does not recognize, translate or branch on these words.
EXACT = [(code, "INFO", LIMA, ITEM, pointer, "EXACT", "Valor de prueba.", "Conservado.",
          "Convertir.", "No hace falta corregir nada.") for code, pointer in
         (("EXACT-ID", ID), ("EXACT-NAME", NAME), ("EXACT-STACK", STACK), ("EXACT-ICON", ICON))]
MISSING = [("TEXTURE-001", "ERROR", "b2j_test:missing", "RP/textures/items/missing.png", ICON, "INVALID",
            "Falta el icono.", "No hay textura.", "Detener.", "Restaurá el PNG indicado por el atlas.")]
BAD_NAME = [("ITEM-001", "ERROR", LIMA, ITEM, NAME, "INVALID", "Nombre con formato.",
             "Elemento inválido.", "Detener.", "Usar texto sin formato.")]
STRICT_LOSS = [("LOSS-001", "ERROR", LIMA, ITEM, GLINT, "UNSUPPORTED", "Brillo presente.",
                "No se generará ningún objeto.", "Detener.", "Revisar el componente de brillo.")]
LOST_SHINE = "El objeto convertido no tendrá brillo."
PERMISSIVE = EXACT + [("LOSS-001", "WARNING", LIMA, ITEM, GLINT, "PARTIAL", "Brillo presente.",
                       LOST_SHINE, "Omitir brillo.", "Revisar el componente de brillo.")]


def cache(cause, remedy):
    # Failed provides cause and remedy. A supplies nonempty impact/action, checked for parity below.
    return EXACT + [("CACHE-001", "ERROR", LIMA, "", "", "INVALID", cause, None, None, remedy)]


CACHE = cache("Falta la caché verificada o no es válida.",
              "Comprobá la integridad de la caché privada y las versiones fijadas.")
OPAQUE_CACHE = cache("Synthetic cache detail.", "Verify the local fixture.")


def check_projections(raw, page, log, expected, status, mode, offline):
    model = json.loads(raw)
    tree = ET.fromstring(page.removeprefix("<!doctype html>\n"))
    assert model["status"] == status and model["mode"] == mode.upper(), (model["status"], model["mode"])
    assert ("--offline" in model["command"].split()) == offline
    assert all(status in s and mode.upper() in s for s in (page, log))
    found = model["findings"]
    assert len(found) == len(expected)
    for f, oracle in zip(sorted(found, key=lambda row: row["code"]), sorted(expected), strict=True):
        for key, value in zip(FIELDS, oracle, strict=True):
            if value is None:
                assert isinstance(f[key], str) and f[key].strip(), ("JSON", f["code"], key)
            else:
                assert f[key] == value, ("JSON", f["code"], key)
    # This sentence describes an achieved omission, not the outcome of strict rejection.
    occurrences = 1 if expected == PERMISSIVE else 0
    assert all(s.count(LOST_SHINE) == occurrences for s in (raw, page, log))
    sections = tree.findall(".//section")
    parts = ("\n" + log).split("\nCódigo: ")[1:]
    assert len(sections) == len(found) == len(parts)
    for f, section, part in zip(found, sections, parts, strict=True):
        assert set(f) == set(FIELDS) and section.findtext("h3") == f["code"]
        paragraphs = [p.text for p in section.findall("p")]
        lines = ("Código: " + part).splitlines()
        for key, label in zip(FIELDS, LABELS, strict=True):
            line = label + ": " + (f[key] or "No indicado.")
            for name, projection in (("HTML", paragraphs), ("log", lines)):
                matches = [v for v in projection if v.startswith(label + ": ")]
                assert matches == [line], (name, f["code"], key)
    # The literal is an input to the injected invalid-name case, not content to echo to the operator.
    assert all("§CLima" not in s for s in (raw, page, log))
    return model


def reject_divergence(raw, page, log, expected, status, mode, offline):
    # Alter ONE field in a copy in memory, not the actual output or original input.
    line = "Remedio: No hace falta corregir nada."
    assert line in log.splitlines()
    changed = log.replace(line, "Remedio: Texto de control divergente.", 1)
    assert changed != log
    try:
        check_projections(raw, page, changed, expected, status, mode, offline)
    except AssertionError as rejected:
        assert rejected.args == (("log", "EXACT-ID", "remedy"),), rejected.args
    else:
        raise AssertionError("Divergent log remedy was not rejected")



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
        analysis_marker = root / "analysis-calls"
        input_manifest = manifest(inputs)

        def count(marker):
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
            ("CACHE-opaque-safe-prose", "lima", "strict", "cache-opaque", True, 1, "FAILED", 1, OPAQUE_CACHE),
            ("CACHE-no-offline-flag", "lima", "strict", "cache-failure", False, 1, "FAILED", 1, CACHE),
        ]
        for name, pack, mode, scenario, offline, exit_code, status, expected_calls, findings in jobs:
            before, analyzed = count(marker), count(analysis_marker)
            reports = set(work.glob(".b2j-failure-*"))
            # Only synthetic trusted tests read these markers. No actual dependency resolution.
            env = dict(os.environ, E01_CONTROL_CASE=scenario, E01_CONTROL_MARKER=str(marker),
                       E01_ANALYZER_MARKER=str(analysis_marker))
            args = [str(home / "bin/bedrock2java"), "convert", "--input", "inputs/" + pack,
                    "--output", name, "--mode", mode] + (["--offline"] if offline else [])
            run = subprocess.run(args, cwd=work, env=env, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                                 encoding="utf-8", timeout=40, check=False)
            try:
                calls = count(marker) - before
                assert count(analysis_marker) - analyzed == 1
                assert (run.returncode, calls) == (exit_code, expected_calls), (run.returncode, calls)
                dest = work / name
                assert dest.exists() == (exit_code == 0)
                extra = set(work.glob(".b2j-failure-*")) - reports
                assert len(extra) == (1 if exit_code else 0)
                report_dir = extra.pop() if exit_code else dest
                raw, html, log = ((report_dir / file).read_text(encoding="utf-8") for file in
                                  ("report.json", "report.html", "conversion.log"))
                model = check_projections(raw, html, log, findings, status, mode, offline)
                if name == "BA-01-lima":
                    reject_divergence(raw, html, log, findings, status, mode, offline)
                    print(stamp(), "PASS ES-1 single divergent log remedy rejected", flush=True)
                if exit_code:
                    diag = ("ANALYSIS-001" if scenario == "swapped-pointers" else
                            "CACHE-001" if scenario in ("cache-failure", "cache-opaque") else findings[0][0])
                    assert model["code"] == diag and all(diag in text for text in (run.stdout, html, log))
                    assert model["jar"] is None and "COMPILED" not in model["evidence"]
                else:
                    assert (dest / model["jar"]).is_file() and model["evidence"] == ["ANALYZED", "GENERATED", "COMPILED"]
                if scenario in ("cache-failure", "cache-opaque"):
                    assert model["evidence"] == ["ANALYZED", "GENERATED"]
                    assert not model["hashes"] and not model["versions"] and model["jar"] is None
                    guide = model.get("guidance", "")
                    assert model.get("offline") is offline and model["phase"] == "BUILD"
                    assert guide and guide in run.stdout
                    for label in ("Próximo paso", "Orientación"):
                        assert "<p>" + label + ": " + guide + "</p>" in html
                        assert label + ": " + guide in log.splitlines()
                    assert "caché privada" in guide and "verific" in guide
                    assert ("Con --offline" if offline else "Sin --offline") in guide
                    if offline:
                        assert "reconect" not in (run.stdout + raw + html + log).casefold()
                    if offline in connection_guides:
                        assert connection_guides[offline] == guide  # mode, not the provider text
                    connection_guides[offline] = guide
                if previous is None and exit_code == 0:
                    previous = dest, manifest(dest)
                if previous:
                    assert manifest(previous[0]) == previous[1]
                assert manifest(inputs) == input_manifest
                assert all(str(root) not in text for text in (raw, html, log, run.stdout))
                print(stamp(), "PASS", name, "exit", exit_code, "analyzer", 1, "backend", calls,
                      "findings", len(findings), flush=True)
            except AssertionError as error:
                print(stamp(), "FAIL", name, str(error), flush=True)
                failures += 1
        if connection_guides:
            assert len(set(connection_guides.values())) == 2
        assert original == manifest(install)
        return 1 if failures else 0


if __name__ == "__main__":
    if not __debug__:
        raise SystemExit("This assertion-based test must not run with -O.")
    if len(sys.argv) != 4 or sys.platform != "linux":
        raise SystemExit(__doc__)
    raise SystemExit(exercise(*(Path(arg).resolve(strict=True) for arg in sys.argv[1:])))
