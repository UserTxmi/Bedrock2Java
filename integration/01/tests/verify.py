"""Independent observations from a frozen example, the CLI exit, and output bytes, not provider diagnostics as an oracle."""
import json
import re
import subprocess
import xml.etree.ElementTree as ET
import zipfile
from cases import CASES, PRIOR, REPORTS, VERSIONS, digest, manifest, project_paths, projection, sha

FIELDS = ("code","severity","item","source","property","fidelity","cause","impact","action","remedy")
LABELS = ("Código","Gravedad","Identificador","Origen","Propiedad","Fidelidad","Causa","Impacto","Acción","Remedio")

def need(value, label):
    if not value:
        raise ValueError(label)

def compare_projection(actual, expected):
    seen = [tuple(f[k] for k in FIELDS[:6]) for f in actual]
    need(sorted(seen) == sorted(expected), "finding projection mismatch")

def compare_renderings(model, directory, console):
    html = (directory/"report.html").read_text(encoding="utf-8")
    log = (directory/"conversion.log").read_text(encoding="utf-8")
    page = ET.fromstring(html.removeprefix("<!doctype html>\n"))
    need(page.attrib.get("lang")=="es" and page.find(".//script") is None, "nonstatic or non-Spanish page")
    need("default-src 'none'" in html, "missing offline CSP")
    need(all(x not in html+log+console for x in ("/case/incoming","§CLima")), "privacy marker")
    for key in ("status","mode","command"):
        need(all(model[key] in s for s in (html,log)), "inconsistent summary")
    sections = page.findall(".//section")
    groups = ("\n"+log).split("\nCódigo: ")[1:]
    need(len(sections)==len(model["findings"])==len(groups), "finding count differs")
    for f, section, group in zip(model["findings"],sections,groups,strict=True):
        need(set(f)==set(FIELDS) and section.findtext("h3")==f["code"],"finding schema differs")
        paragraphs = [p.text for p in section.findall("p")]
        lines = ("Código: "+group).splitlines()
        for k,label in zip(FIELDS,LABELS,strict=True):
            entry = f"{label}: {f[k] or 'No indicado.'}"
            need(entry in paragraphs and entry in lines, "finding detail differs")
        if f["code"] == "LOSS-001":
            need("Pérdida: El brillo del objeto no se conserva." in paragraphs and
                 "\nPérdida: El brillo del objeto no se conserva.\nCódigo: LOSS-001\n" in "\n"+log, "loss not visible")
    for k in ("versions","hashes"):
        for name, value in model[k].items():
            line = f"{name}: {value}"
            need(line in html and line in log, "receipt parity differs")
    if "code" in model:
        for text in (console, html, log):
            need(model["code"] in text and model["guidance"] in text,"diagnostic guidance differs")
        if model["code"]=="CACHE-001":
            need("Con --offline" in model["guidance"] and "caché privada" in model["guidance"],"offline guidance")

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
        need("OUTPUT-001" in console and manifest(dest)=={"prior.txt":sha(PRIOR)} and not reports,"occupied preservation")
        return {"status":"OCCUPIED","reports":0}
    if rc:
        need(not dest.exists() and len(reports)==1,"failure published or report missing")
        directory=reports[0]
        need(set(manifest(directory))==REPORTS,"unexpected failure contents")
    else:
        need(dest.is_dir() and not reports,"success publication")
        directory=dest
    model=json.loads((directory/"report.json").read_bytes())
    status = ("REJECTED" if rc==2 else "FAILED") if rc else ("PARTIAL" if spec.edit=="glint" else "SUCCESS")
    evidence = ["ANALYZED"] if rc==2 else [] if stop=="PATH-001" else ["ANALYZED","GENERATED"]
    if not rc:
        evidence.append("COMPILED")
    need((model["schema"],model["status"],model["mode"],model["evidence"],model["offline"])==
         (1,status,spec.mode.upper(),evidence,True),"status/mode/evidence mismatch")
    item, = (root/"incoming/BP/items").glob("*.json")
    compare_projection(model["findings"],projection(spec,item.relative_to(root/"incoming").as_posix(),stop))
    compare_renderings(model,directory,console)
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
