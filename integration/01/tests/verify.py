"""Independent observations from a frozen example, the CLI exit, and output bytes, not provider diagnostics as an oracle."""
import json
import re
import subprocess
import xml.etree.ElementTree as ET
import zipfile
from oracles import GUIDANCE, LOSS_LINE
from cases import CASES, PRIOR, REPORTS, VERSIONS, digest, manifest, project_paths, projection, sha

FIELDS = ("code","severity","item","source","property","fidelity","cause","impact","action","remedy")
LABELS = ("Código","Gravedad","Identificador","Origen","Propiedad","Fidelidad","Causa","Impacto","Acción","Remedio")

def need(value, label):
    if not value:
        raise ValueError(label)

def unique_members(pairs):
    obj = {}
    for key, value in pairs:
        need(key not in obj, "json: duplicate member")
        obj[key] = value
    return obj

def report_model(directory):
    return json.loads((directory/"report.json").read_bytes(), object_pairs_hook=unique_members)

def compare_projection(actual, expected, channel="json"):
    """Compare each decoded surface against the predeclared test rows, never against another surface."""
    need(isinstance(actual, list), channel + ": invalid finding array")
    oracle = {r[0]: r for r in expected}
    need(len(oracle) == len(expected) and all(len(r) == len(FIELDS) for r in expected), "invalid oracle")
    seen = set()
    for row in actual:
        need(isinstance(row, dict) and set(row) == set(FIELDS), channel + ": finding schema")
        code = row["code"]
        need(isinstance(code, str) and code in oracle, channel + ": unexpected finding")
        need(code not in seen, channel + ": duplicate finding " + code)
        seen.add(code)
        for key, value in zip(FIELDS, oracle[code], strict=True):
            need(row[key] == value, f"{channel}: {code}.{key} mismatch")
    need(seen == oracle.keys(), channel + ": missing finding")

def human_row(lines, channel):
    row = {}
    for line in lines:
        label, sep, value = line.partition(": ")
        if not sep or label not in LABELS:
            continue
        key = FIELDS[LABELS.index(label)]
        need(key not in row, f"{channel}: duplicate field {key}")
        row[key] = "" if value == "No indicado." else value
    if "code" in row and "severity" in row:
        orientations = [s.partition(": ")[2] for s in lines if s.startswith("Orientación:")]
        wanted = [GUIDANCE.get(row["code"])] if row["severity"] in {"ERROR","WARNING","FATAL"} else []
        need(orientations == wanted, channel + ": finding guidance")
    return row

def loss_expected(expected):
    return [r[0] for r in expected if r[0] == "LOSS-001" and r[5] == "PARTIAL"]

def check_html(html, expected):
    page = ET.fromstring(html.removeprefix("<!doctype html>\n"))
    need(page.tag == "html" and page.attrib == {"lang":"es"}, "html: language")
    # Closed passive tag set for this pinned A renderer; reject nested markup in data-bearing tags.
    allowed = {"html","head","body","meta","title","h1","h2","h3","p","section"}
    for node in page.iter():
        need(node.tag in allowed, "html: unexpected element")
        if node.tag not in {"html","meta"}:
            need(not node.attrib, "html: unexpected attribute")
        if node.tag in {"p","h1","h2","h3","title"}:
            need(len(node) == 0, "html: markup in text")
    need(page.findall(".//meta") == page.findall("head/meta"), "html: unexpected outside-head meta")
    metas = [n.attrib for n in page.findall("head/meta")]
    need(metas == [{"charset":"utf-8"}, {"http-equiv":"Content-Security-Policy",
          "content":"default-src 'none'; base-uri 'none'; form-action 'none'"}], "html: missing offline CSP")
    sections = page.findall(".//section")
    rows, losses = [], []
    for sec in sections:
        lines = [p.text or "" for p in sec.findall("p")]
        row = human_row(lines, "html")
        need([n.text for n in sec.findall("h3")] == [row.get("code")], "html: finding heading")
        for s in lines:
            if s.startswith("Pérdida:"):
                need(s == LOSS_LINE, "html: loss label differs")
                losses.append(row.get("code"))
        rows.append(row)
    compare_projection(rows, expected, "html")
    body_lines = [n.text or "" for n in page.findall("./body/p")]
    need(not any(s.partition(": ")[0] in LABELS for s in body_lines), "html: finding field outside section")
    all_loss = [s for s in page.itertext() if s.startswith("Pérdida:")]
    need(len(all_loss) == len(losses) and losses == loss_expected(expected), "html: loss label vs fidelity")
    return [n.text or "" for n in page.findall("./body/p")]

def check_log(log, expected):
    lines = log.splitlines()
    starts = [i for i,l in enumerate(lines) if l.startswith("Código:")]
    ends = starts[1:] + [len(lines)]
    rows = [human_row(lines[i:j], "log") for i,j in zip(starts, ends)]
    compare_projection(rows, expected, "log")
    before = lines[:starts[0]] if starts else lines
    need(not any(s.partition(": ")[0] in LABELS for s in before), "log: orphan finding field")
    losses = []
    for i, line in enumerate(lines):
        if line.startswith("Pérdida:"):
            need(line == LOSS_LINE and i+1 < len(lines) and lines[i+1] == "Código: LOSS-001",
                 "log: malformed or misplaced loss label")
            losses.append("LOSS-001")
    need(losses == loss_expected(expected), "log: loss label vs fidelity")
    return lines

def compare_renderings(model, directory, console, expected, stop):
    html = (directory/"report.html").read_text(encoding="utf-8")
    log = (directory/"conversion.log").read_text(encoding="utf-8")
    # Independent errors identify precisely which surface(s) rejected a common or divergent mutation.
    errs = []
    try: compare_projection(model["findings"], expected)
    except ValueError as e: errs.append(str(e))
    try: html_summary = check_html(html, expected)
    except (ValueError, ET.ParseError) as e: errs.append(str(e))
    try: log_lines = check_log(log, expected)
    except ValueError as e: errs.append(str(e))
    need(not errs, "; ".join(errs))
    bundle = "\n".join((json.dumps(model,ensure_ascii=False),html,log,console))
    markers = ["/case/incoming", "/case/out", "§CLima"]
    if stop == "PATH-001":
        markers += ["plain.txt", "Inert test note"]
    need(not any(marker in bundle for marker in markers), "private marker in report or console")
    # verify() has checked status/mode/evidence against the case. Tie the projections
    # to the exact labeled lines, not a substring that could occur in another field.
    states = {"FAILED":"Fallo operativo. No se publicó el resultado.",
              "REJECTED":"Entrada rechazada. No se llamó al generador.",
              "SUCCESS":"Conversión completada.", "PARTIAL":"Conversión parcial con pérdidas."}
    state = model["status"]
    command = "bedrock2java convert --input DIR_ENTRADA --output DESTINO_NUEVO --mode "+model["mode"].lower()+" --offline"
    need(model["command"] == command, "json: command mismatch")
    summaries = {"Estado":state+" · "+states[state], "Modo":model["mode"],
                 "Evidencia alcanzada":", ".join(model["evidence"]) or "Ninguna.",
                 "JAR":model["jar"] or "No disponible.", "Comando con rutas de ejemplo":command}
    if stop:
        summaries["Diagnóstico"] = stop
    for name,rows in (("html",html_summary),("log",log_lines)):
        for key, value in summaries.items():
            need([s for s in rows if s.startswith(key+":")] == [key+": "+value],
                 f"{name}: {key} summary mismatch")
    if stop:
        advice = GUIDANCE[stop]
        need(model.get("guidance") == advice, "json: guidance mismatch")
        for name,rows in (("html",html_summary),("log",log_lines)):
            need([s for s in rows if s.startswith("Próximo paso:")] == ["Próximo paso: "+advice],
                 name + ": guidance mismatch")
        check_console(console, stop)
    for k in ("versions","hashes"):
        for name, value in model[k].items():
            line = f"{name}: {value}"
            need(line in html and line in log, "receipt parity differs")

def check_console(console, stop):
    expected = f"Bedrock2Java: {stop}. {GUIDANCE[stop]}"
    diagnostics = [s for s in console.splitlines() if s.startswith("Bedrock2Java:")]
    need(diagnostics == [expected], "console: diagnostic or guidance mismatch")

def published(root, model, spec, jdk):
    dest = root/"out/result"
    need(not any(p.is_symlink() for p in dest.rglob("*")), "link in result")
    data = manifest(dest)
    hashes = {k:v for k,v in data.items() if k not in REPORTS}
    project, mod_id = project_paths(root,spec)
    jar = f"mod/{mod_id}-0.1.0.jar"
    need(model["versions"] == VERSIONS and model["jar"] == jar, "pin or jar mismatch")
    need(project | {jar} == set(hashes) and len(hashes)==15 and model["hashes"]==hashes,"receipt/hash inventory")
    need(set(data)==set(hashes)|REPORTS,"unaccounted files")
    ns, name = spec.item_id.split(":")
    base = f"assets/{ns}/"
    project_res = dest/"project/src/main/resources"
    png, = (root/"incoming/RP/textures/items").glob("*.png")
    for key, expected in {
        base+f"items/{name}.json":{"model":{"type":"minecraft:model","model":f"{ns}:item/{name}"}},
        base+f"models/item/{name}.json":{"parent":"minecraft:item/generated","textures":{"layer0":f"{ns}:item/{name}"}},
        base+"lang/en_us.json":{f"item.{ns}.{name}":spec.name}
    }.items():
        need(json.loads((project_res/key).read_bytes())==expected,"resource semantics")
    need((project_res/(base+f"textures/item/{name}.png")).read_bytes()==png.read_bytes(),"original icon differs")
    meta = json.loads((project_res/"fabric.mod.json").read_bytes())
    class_name = f"org.bedrock2java.generated.{mod_id}.ConvertedMod"
    need(meta["id"]==mod_id and meta["entrypoints"]=={"main":[class_name]},"entrypoint")
    with zipfile.ZipFile(dest/jar) as z:
        info = z.infolist()
        need(len(info)<=96 and sum(f.file_size for f in info)<=6<<20 and
             all(f.file_size<=2<<20 for f in info),"archive budgets")
        names = [f.filename for f in info if not f.is_dir()]
        need(len(names)==len(set(names))==7,"unexpected jar inventory")
        for rel in [p.relative_to(project_res) for p in project_res.rglob("*") if p.is_file()]:
            need(z.read(str(rel))==(project_res/rel).read_bytes(),"jar resource differs")
        need(z.read(class_name.replace(".","/")+".class")[:8]==bytes.fromhex("cafebabe00000045"),"class version")
    # javap is a static disassembler. Do not load/link/run the generated entrypoint.
    dis = subprocess.run([str(jdk/"bin/javap"),"-classpath",str(dest/jar),"-c","-p",class_name],
                         capture_output=True,check=True,encoding="utf-8",timeout=10).stdout
    ops = [x.strip() for x in dis.splitlines() if re.match(r"\s*\d+:\s", x)]
    need(any("fromNamespaceAndPath" in op and i>=2 and ops[i-2].endswith("String "+ns)
             and ops[i-1].endswith("String "+name) for i,op in enumerate(ops)),"compiled ID operands")
    expect = f"iconst_{spec.stack}" if spec.stack<=5 else f"(?:bi|si)push\\s+{spec.stack}"
    need(any("stacksTo:" in op and i>=1 and re.search(expect+r"$",ops[i-1]) for i,op in enumerate(ops)),
         "compiled stack operand")
    return digest(hashes)

def verify(root, label, rc, console, qualified=False, jdk=None):
    spec = CASES[label]
    stop = "" if qualified and spec.stop=="CACHE-001" else spec.stop
    expected_rc = 0 if not stop else 2 if stop in {"TEXTURE-001","LOSS-001","ITEM-001"} else 1
    need(rc==expected_rc,"unexpected exit "+str(rc)+"; expected "+str(expected_rc))
    parent, dest = root/"out",root/"out/result"
    reports = list(parent.glob(".b2j-failure-*"))
    need(not list(parent.glob(".b2j-run-*")),"abandoned run")
    if stop=="OUTPUT-001":
        check_console(console, stop)
        need(manifest(dest)=={"prior.txt":sha(PRIOR)} and not reports,"occupied preservation")
        return {"status":"OCCUPIED","reports":0}
    if rc:
        need(not dest.exists() and len(reports)==1,"failure published or report missing")
        directory=reports[0]
        need(set(manifest(directory))==REPORTS,"unexpected failure contents")
    else:
        need(dest.is_dir() and not reports,"success publication")
        directory=dest
    model=report_model(directory)
    status = ("REJECTED" if rc==2 else "FAILED") if rc else ("PARTIAL" if spec.edit=="glint" else "SUCCESS")
    evidence = ["ANALYZED"] if rc==2 else [] if stop=="PATH-001" else ["ANALYZED","GENERATED"]
    if not rc:
        evidence.append("COMPILED")
    need((model["schema"],model["status"],model["mode"],model["evidence"],model["offline"])==
         (1,status,spec.mode.upper(),evidence,True),"status/mode/evidence mismatch")
    item, = (root/"incoming/BP/items").glob("*.json")
    want=projection(spec,item.relative_to(root/"incoming").as_posix(),stop)
    compare_renderings(model,directory,console,want,stop)
    row={"status":status,"reports":3,"findings":len(model["findings"]),
         "report_manifest":digest({k:sha((directory/k).read_bytes()) for k in REPORTS})}
    if rc:
        need(model["code"]==stop and model["jar"] is None and not model["hashes"] and not model["versions"],"false receipt")
        if stop=="CACHE-001":
            cache=parent/".b2j-cache-v1"
            need(cache.is_dir() and not any(cache.iterdir()),"cold offline cache unexpectedly populated")
    else:
        row["output_manifest"]=published(root,model,spec,jdk)
    return row
