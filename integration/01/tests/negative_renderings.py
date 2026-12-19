"""Mutate report copies only, never providers, original reports, game inputs, or installed files."""
from pathlib import Path
import json
import shutil
import tempfile
from cases import CASES, digest, manifest, projection
from oracles import LOSS_LINE
from verify import compare_renderings, need, report_model

# Each expected failure is a specific channel + distinction, not simply "anything failed".
MISSING = "Restaurá el PNG indicado por el atlas."
ALTERED = "Revisá el archivo indicado."
ENGLISH = "Restore the PNG referenced by the atlas."
MUTATIONS = {
    "missing-strict": [
        ("same English remedy in three surfaces",
         "json: TEXTURE-001.remedy mismatch; html: TEXTURE-001.remedy mismatch; log: TEXTURE-001.remedy mismatch"),
        ("different remedy only in log", "log: TEXTURE-001.remedy mismatch"),
        ("duplicate finding in JSON", "json: duplicate finding TEXTURE-001"),
        ("duplicate JSON member", "json: duplicate member"),
        ("duplicate individual HTML field", "html: duplicate field remedy"),
        ("duplicate individual log field", "log: duplicate field remedy"),
        ("inline markup in HTML text", "html: markup in text"),
    ],
    "glint-strict": [("strict consumed loss added", "html: loss label vs fidelity; log: loss label vs fidelity")],
    "glint-permissive": [("permissive loss omitted", "html: loss label vs fidelity; log: loss label vs fidelity")],
}
def once(path, old, new):
    data = path.read_text(encoding="utf-8")
    need(data.count(old) == 1, "mutation precondition")
    path.write_text(data.replace(old,new,1),encoding="utf-8")

def mutate(directory, kind):
    doc, html, log = [directory/n for n in ("report.json","report.html","conversion.log")]
    if kind == "same English remedy in three surfaces":
        for path in (doc,html,log):
            once(path,MISSING,ENGLISH)
    elif kind == "different remedy only in log":
        once(log,MISSING,ALTERED)
    elif kind == "duplicate finding in JSON":
        model=report_model(directory)
        model["findings"].append(dict(model["findings"][0]))
        doc.write_text(json.dumps(model,ensure_ascii=False),encoding="utf-8")
    elif kind == "duplicate JSON member":
        # Compact serialization just for an unambiguous single targeted duplicate.
        doc.write_text(json.dumps(report_model(directory),ensure_ascii=False,separators=(",",":")),encoding="utf-8")
        old='"remedy":'+json.dumps(MISSING,ensure_ascii=False)
        once(doc,old,old+","+old)
    elif kind == "duplicate individual HTML field":
        unit="<p>Remedio: "+MISSING+"</p>"
        once(html,unit,unit+unit)
    elif kind == "duplicate individual log field":
        unit="Remedio: "+MISSING+"\n"
        once(log,unit,unit+unit)
    elif kind == "inline markup in HTML text":
        # Inert formatting tag, not active content or a browser execution.
        once(html,MISSING,"<em>"+MISSING+"</em>")
    elif kind == "strict consumed loss added":
        once(html,"<h3>LOSS-001</h3>","<h3>LOSS-001</h3><p>"+LOSS_LINE+"</p>")
        once(log,"Código: LOSS-001\n",LOSS_LINE+"\nCódigo: LOSS-001\n")
    elif kind == "permissive loss omitted":
        once(html,"<p>"+LOSS_LINE+"</p>","")
        once(log,LOSS_LINE+"\n","")
    else:
        raise ValueError("unknown mutation")

def controls(root,label,console):
    if label not in MUTATIONS:
        return []
    directory,=list((root/"out").glob(".b2j-failure-*"))
    item,=(root/"incoming/BP/items").glob("*.json")
    spec=CASES[label]
    want=projection(spec,item.relative_to(root/"incoming").as_posix(),spec.stop)
    original=digest(manifest(directory))
    compare_renderings(report_model(directory),directory,console,want,spec.stop)
    result=[(label+" original intact","ten fields and applicable loss label match the independent oracle")]
    for kind,expected in MUTATIONS[label]:
        with tempfile.TemporaryDirectory(prefix="projection-",dir=root.parent.parent) as tmp:
            copy=Path(tmp)/"reports"
            shutil.copytree(directory,copy)
            mutate(copy,kind)
            try:
                compare_renderings(report_model(copy),copy,console,want,spec.stop)
            except ValueError as error:
                need(str(error)==expected,"unexpected rejection for "+kind+": "+str(error))
                result.append((kind,expected))
            else:
                raise ValueError("accepted copy: "+kind)
    need(digest(manifest(directory))==original,"mutation changed original reports")
    return result
