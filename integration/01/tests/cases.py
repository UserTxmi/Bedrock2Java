"""Fresh test-only examples and independently specified projections; not an input-plan protocol."""
import hashlib
import json
from dataclasses import dataclass
from pathlib import Path
import shutil
import stat
from oracles import prose

COMP = "/minecraft:item/components/minecraft:"
PROPERTIES = {
    "EXACT-ID": "/minecraft:item/description/identifier",
    "EXACT-NAME": COMP + "display_name/value",
    "EXACT-STACK": COMP + "max_stack_size",
    "EXACT-ICON": COMP + "icon/textures/default",
}
REPORTS = {"report.json", "report.html", "conversion.log"}
VERSIONS = {"minecraft":"26.3", "java":"25", "gradle":"9.8.2", "loom":"1.19.6",
            "loader":"0.20.1", "fabricApi":"0.169.0+26.3"}
PRIOR = b"D137 previous result: untouched\n"

@dataclass(frozen=True)
class Case:
    example: str
    item_id: str
    name: str
    stack: int
    edit: str = ""
    mode: str = "strict"
    stop: str = "CACHE-001"
    calls: int = 1

def lima(**overrides):
    return Case(**(dict(example="lima", item_id="b2j_demo:lima", name="Test Lima", stack=12) | overrides))

CASES = {
    "lima-12": lima(),
    "missing-strict": Case("missing", "b2j_test:missing", "", 0, stop="TEXTURE-001", calls=0),
    "missing-permissive": Case("missing", "b2j_test:missing", "", 0, mode="permissive", stop="TEXTURE-001", calls=0),
    "glint-strict": lima(edit="glint", stop="LOSS-001", calls=0),
    "glint-permissive": lima(edit="glint", mode="permissive"),
    "formatted-strict": lima(edit="formatted", stop="ITEM-001", calls=0),
    "formatted-permissive": lima(edit="formatted", stop="ITEM-001", mode="permissive", calls=0),
    "unicode": lima(edit="name", name="Limón 🍋"),
    "ordinary-other-aux": lima(edit="id", item_id="other:aux"),
    "occupied": lima(edit="occupied", stop="OUTPUT-001", calls=0),
    "inert-extra-text": lima(edit="inert", stop="PATH-001", calls=0),
    "ruby-16": Case("ruby", "b2j_test:ruby", "Test Ruby", 16),
    "ruby-5": Case("ruby", "b2j_test:ruby", "Test Ruby", 5, edit="stack"),
    "azure-8": Case("azure", "b2j_test:azure", "Test Azure", 8),
    "lima-3": lima(edit="stack", stack=3),
    "novel-23": lima(edit="novel", item_id="citrus:verde", name="Hoja de otoño", stack=23),
}
PRODUCTS = [n for n, c in CASES.items() if c.stop == "CACHE-001"]

def sha(data):
    return hashlib.sha256(data).hexdigest()

def manifest(root, *, limit=64, max_bytes=4<<20):
    # Caller supplies an exclusive, trusted private root. Never follow a link or open a device.
    if root.is_symlink() or not root.is_dir():
        raise ValueError("unexpected manifest root")
    result = {}
    entries = 0
    for p in root.rglob("*"):
        entries += 1
        if entries > 160:
            raise ValueError("inventory exceeded")
        st = p.lstat()
        if stat.S_ISDIR(st.st_mode):
            continue
        if not stat.S_ISREG(st.st_mode) or st.st_nlink != 1 or st.st_size > max_bytes or len(result) >= limit:
            raise ValueError("unexpected inventory entry")
        result[p.relative_to(root).as_posix()] = sha(p.read_bytes())
    return result

FROZEN = {
    "ruby":"0b77c941869c995f8bfc6139fe53a0b6002b5416e0941a4b53414d005f53cf9f",
    "azure":"db4b43684efff9297d66bacbed45c88c899905b93dc119b67a3b51cb168716c1",
    "lima":"6c41ced07bd0d196a9a6bc044e28d3a85dfea67829131e2585db2f54a8c20dfa",
    "missing":"b0ef813b587a7d7dbbb4f1c4b35dcfb1fc6addd64a9befaf8eb00ac6e5e70de2",
}

def digest(man):
    return sha("".join(f"{v}  {k}\n" for k,v in sorted(man.items())).encode())

def prepare(examples, root, label):
    spec = CASES[label]
    # Only freshly copied frozen example bytes. The child gets no oracle, worktree, scripts, or original path.
    src = examples / spec.example
    if digest(manifest(src,limit=5,max_bytes=65536)) != FROZEN[spec.example]:
        raise ValueError("example is not the frozen input")
    incoming = shutil.copytree(src, root / "incoming", symlinks=True)
    if digest(manifest(incoming,limit=5,max_bytes=65536)) != FROZEN[spec.example]:
        raise ValueError("example copy changed")
    outputs = root / "out"
    outputs.mkdir(mode=0o700)
    item, = (incoming / "BP/items").glob("*.json")
    edits = {"glint", "formatted", "name", "stack", "id", "novel"}
    if spec.edit in edits:
        doc = json.loads(item.read_text(encoding="utf-8"))
        obj = doc["minecraft:item"]
        components = obj["components"]
        if spec.edit == "glint":
            components["minecraft:glint"] = True
        if spec.edit in {"name", "formatted", "novel"}:
            components["minecraft:display_name"]["value"] = "§CLima" if spec.edit == "formatted" else spec.name
        if spec.edit in {"id", "novel"}:
            obj["description"]["identifier"] = spec.item_id
        if spec.edit in {"stack", "novel"}:
            components["minecraft:max_stack_size"] = spec.stack
        item.write_text(json.dumps(doc, ensure_ascii=False) + "\n", encoding="utf-8")
    if spec.edit == "occupied":
        dest = outputs / "result"
        dest.mkdir(mode=0o700)
        (dest / "prior.txt").write_bytes(PRIOR)
    if spec.edit == "inert":
        (incoming / "plain.txt").write_bytes(b"Inert test note; no executable content.\n")

def identities(spec, item, stop):
    exact = [(k,"INFO",spec.item_id,item,p,"EXACT") for k,p in PROPERTIES.items()]
    if spec.stop == "TEXTURE-001":
        return [(spec.stop,"ERROR",spec.item_id,"RP/textures/items/missing.png",PROPERTIES["EXACT-ICON"],"INVALID")]
    if spec.stop == "ITEM-001":
        return [(spec.stop,"ERROR",spec.item_id,item,PROPERTIES["EXACT-NAME"],"INVALID")]
    if spec.stop == "LOSS-001":
        return [(spec.stop,"ERROR",spec.item_id,item,COMP+"glint","UNSUPPORTED")]
    if spec.stop == "PATH-001":
        return []
    if spec.edit == "glint":
        exact.append(("LOSS-001","WARNING",spec.item_id,item,COMP+"glint","PARTIAL"))
    if stop == "CACHE-001":
        exact.append((stop,"ERROR",spec.item_id,"","","INVALID"))
    return exact

def projection(spec, item, stop):
    return [(*row, *prose(row[0], row[5])) for row in identities(spec, item, stop)]

def project_paths(root, spec):
    pack = json.loads((root/"incoming/BP/manifest.json").read_text(encoding="utf-8"))["header"]["uuid"]
    mod_id = "b2j_" + pack.replace("-","")
    ns, item = spec.item_id.split(":")
    asset = f"project/src/main/resources/assets/{ns}/"
    fixed = {"project/" + p for p in ("README.md", "gradlew", "gradlew.bat", "gradle.properties",
             "build.gradle", "settings.gradle", "gradle/wrapper/gradle-wrapper.jar",
             "gradle/wrapper/gradle-wrapper.properties", "src/main/resources/fabric.mod.json")}
    fixed |= {f"project/src/main/java/org/bedrock2java/generated/{mod_id}/ConvertedMod.java",
              asset+"lang/en_us.json", asset+f"textures/item/{item}.png", asset+f"items/{item}.json",
              asset+f"models/item/{item}.json"}
    return fixed, mod_id
