#!/usr/bin/env python3
"""D124 Linux I4. Build only admitted B -> C outputs. No control build, CI, alternative JAR or game launch."""
import argparse
import hashlib
import json
import os
import re
import shutil
import stat
import subprocess
import sys
from datetime import datetime, timezone
from pathlib import Path
from zipfile import BadZipFile, ZipFile

LABELS = ("ruby-1", "azure-1", "ruby-stack5", "ruby-2", "azure-2")
PHASES = ("cold", "warm", "offline")
TEMPLATE = "6710f7c20db02d7b650407a27f0ebee1b38ac1451c72c40b1bbf5c75e73bcf92"
MEASURE = "cd3a3c023b580c087a558e966534facc6c9aa66bf850a8ae4ef96aa99039dc66"
PROXY = "9a3b799b5cee42828b5e6fe8a68b5bf82eb33b9d442353d1a47feec4f3d27b7d"
INSPECT = "12785e113e546dcc122815b251fdf63e76e56d82811df0b76843e880010d0641"
DIST = "21bd5da2de49b642904077f38c0efdc7778e92b3ed0889392dca61b97e389607"
PRODUCTION = "b2j_probe-0.0.1.jar"
JAVA_FILE = "src/main/java/org/bedrock2java/probe/ProbeMod.java"


def need(ok, reason):
    if not ok:
        raise ValueError(reason)


def sha(p):
    with p.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def absolute(value):
    p = Path(value)
    need(p.is_absolute() and p.resolve() == p, "expected a canonical absolute path without links")
    return p


def private_parent(p):
    """Require an effective private boundary; refuse writable intermediates inside it."""
    for parent in p.parents:
        s = parent.stat()
        need(s.st_uid == os.getuid() and not s.st_mode & 0o022, "unsafe private parent")
        if not s.st_mode & 0o077:
            return
    raise ValueError("private boundary not found")


def disjoint(roots):
    for i, a in enumerate(roots):
        for b in roots[i+1:]:
            need(a != b and a not in b.parents and b not in a.parents, "roots must be disjoint")


def regular(p):
    need(stat.S_ISREG(p.lstat().st_mode) and not p.is_symlink(), "expected regular file")
    return p


def entries(project, pristine, allowed):
    found = {}
    parents = {q.as_posix() for name in allowed for q in Path(name).parents}
    for base, dirs, files in os.walk(project, followlinks=False):
        for name in dirs:
            d = Path(base) / name
            need(stat.S_ISDIR(d.lstat().st_mode), "unexpected linked/special directory")
        if not pristine and Path(base) == project:
            dirs[:] = [n for n in dirs if n not in {"build", ".gradle"}]
        for name in dirs:
            need((Path(base) / name).relative_to(project).as_posix() in parents, "unexpected source directory")
        for name in files:
            f = regular(Path(base) / name)
            found[f.relative_to(project).as_posix()] = sha(f)
    return found


def guard(project, payload, section, pristine, row):
    manifest = regular(section / "c/emitter/template.sha256")
    need(sha(manifest) == TEMPLATE, "unrecognized control manifest")
    pins = dict((name, h) for h, name in (line.split("  ") for line in manifest.read_text().splitlines()))
    need(len(pins) == 9, "wrong number of trusted files")
    for name, digest in pins.items():
        need(sha(regular(section / "c/control" / name)) == digest == sha(regular(project / name)),
             "control or project template mismatch")
    props = (project / "gradle/wrapper/gradle-wrapper.properties").read_text().splitlines()
    need(r"distributionUrl=https\://services.gradle.org/distributions/gradle-9.8.2-bin.zip" in props
         and "distributionSha256Sum=" + DIST in props and os.access(project / "gradlew", os.X_OK),
         "unverified distribution, URL or launcher")
    need({p.name for p in payload.iterdir()} == {"item.json", "icon.png"}, "wrong payload contents")
    item = json.loads(regular(payload / "item.json").read_bytes())
    expected_id = "b2j_test:azure" if row["label"].startswith("azure-") else "b2j_test:ruby"
    expected_stack = 5 if row["label"] == "ruby-stack5" else (8 if "azure" in row["label"] else 16)
    need(type(item.get("schema")) is int and item["schema"] == 1 and type(item.get("maxStackSize")) is int
         and item["id"] == row["id"] == expected_id and item["maxStackSize"] == row["stack"] == expected_stack
         and item["name"] == ("Test Azure" if expected_stack == 8 else "Test Ruby")
         and item["icon"] == "icon.png", "admission identity or stack differs")
    need(sha(regular(payload / "item.json")) == row["item_json_sha256"]
         and item["sha256"] == row["icon_sha256"] == sha(regular(payload / "icon.png")),
         "payload differs from I3 receipt")
    ns, leaf = item["id"].split(":")
    assets = f"src/main/resources/assets/{ns}"
    generated = {"README.md", "report.json", "report.html", "conversion.log", JAVA_FILE, "src/main/resources/fabric.mod.json",
                 f"{assets}/items/{leaf}.json", f"{assets}/models/item/{leaf}.json",
                 f"{assets}/textures/item/{leaf}.png", f"{assets}/lang/en_us.json"}
    content = entries(project, pristine, set(pins) | generated)
    need(set(content) == set(pins) | generated, "unrecognized generated-project file set")
    need(not any((project / p).exists() for p in ("buildSrc", "build-logic", "init.d")),
         "unexpected build-logic directory")
    need(not pristine or not any((project / n).exists() for n in ("build", ".gradle")), "prior output")
    seen = hashlib.sha256(json.dumps(content, sort_keys=True, separators=(",", ":")).encode()).hexdigest()
    need(seen == row["project_files_sha256"], "project differs from I3 admission receipt")
    return seen


def environment(args, work, home, section):
    jdk = absolute(args.jdk)
    env = {"JAVA_HOME": str(jdk), "PATH": str(jdk / "bin") + os.pathsep + os.defpath,
           "GRADLE_USER_HOME": str(home), "HOME": str(work / "home"), "TMPDIR": str(work / "tmp"),
           "LANG": "C.UTF-8", "PYTHONDONTWRITEBYTECODE": "1"}
    for key in ("HOME", "TMPDIR"):
        Path(env[key]).mkdir(mode=0o700)
    opts = ""
    if args.cloud_proxy:
        proxy = regular(section / "a/scripts/cloud-proxy-options.py")
        need(sha(proxy) == PROXY, "unrecognized process-local proxy helper")
        opts = subprocess.check_output([sys.executable, "-I", str(proxy)],
                                       env={"HTTPS_PROXY": os.environ.get("HTTPS_PROXY", "")},
                                       text=True).strip()
    # Keep diagnostics in private files; never publish JVM options, network endpoints or paths.
    env["GRADLE_OPTS"] = (opts + " -Dorg.gradle.logging.stacktrace=all").strip()
    return env


def cause(log):
    t = log.read_bytes()
    unix = b"CurrentPlatform.isUnixDomainSocketsSupported" in t
    if unix and re.search(rb"SocketException.{0,80}Operation not permitted", t):
        return "BLOCKED", "Loom CurrentPlatform.isUnixDomainSocketsSupported: SocketException: Operation not permitted"
    for token, label in ((b"UnknownHostException", "DNS resolution failed"),
                         (b"SSLHandshakeException", "TLS handshake failed"),
                         (b"ConnectException", "network connection failed"),
                         (b"SocketTimeoutException", "network request timed out"),
                         (b"No cached version", "required cached dependency unavailable"),
                         (b"No space left on device", "private storage exhausted")):
        if token in t:
            return "BLOCKED", label
    return "FAIL", "Gradle returned nonzero; inspect private diagnostics before retry"


def inspect_artifact(project, payload, section, work, phase, env):
    jar = project / "build/libs" / PRODUCTION
    if not jar.is_file() or jar.is_symlink():
        return {"status": "FAIL", "reason": "production JAR absent despite successful build"}
    regular(jar)
    keep = work / (phase + "-" + PRODUCTION)
    with jar.open("rb") as src, keep.open("xb") as dst:
        shutil.copyfileobj(src, dst)
    outputs = [p.name for p in jar.parent.iterdir() if p.name != PRODUCTION]
    if outputs:
        return {"status":"FAIL","reason":"unexpected additional output in production JAR directory",
                "jar_bytes":keep.stat().st_size,"jar_sha256":sha(keep),"additional_output_count":len(outputs)}
    digest = sha(jar)
    need(sha(keep) == digest, "retained artifact mismatch")
    inspector = regular(section / "c/tests/InspectModJar.py")
    need(sha(inspector) == INSPECT, "unrecognized static inspector")
    # Force a full CRC read, not just the entries used for assertions by the original inspector.
    try:
        with ZipFile(keep) as z:
            crc = z.testzip() is None
    except (BadZipFile, OSError):
        crc = False
    with (work / (phase + "-inspection.log")).open("xb") as log:
        result = subprocess.run([sys.executable, "-I", str(inspector), str(keep), str(payload)],
                                env=env, stdout=log, stderr=subprocess.STDOUT)
    return {"status": "PASS" if crc and result.returncode == 0 else "FAIL", "exit": result.returncode,
            "jar_bytes": keep.stat().st_size, "jar_sha256": digest, "complete_crc_ok": crc,
            "command": "python3 -I c/tests/InspectModJar.py PRODUCTION_JAR REAL_PAYLOAD"}


def one(args, row, section, history):
    label, project, payload = row["label"], absolute(row["project"]), absolute(row["payload"])
    work, home = args.work / label, args.cache / label
    for path in (project, payload, home, work):
        private_parent(path)
    work.mkdir(mode=0o700); home.mkdir(mode=0o700)
    receipt = {"case": label, "template": "PASS", "gradle_home": "private fresh cache/" + label, "phases": {}}
    fingerprint = guard(project, payload, section, True, row)
    receipt["project_manifest_sha256"] = fingerprint
    env = environment(args, work, home, section)
    measure = regular(section / "a/scripts/measure_linux.py")
    need(sha(measure) == MEASURE, "unrecognized Linux measurement helper")
    repeated = [why for why,n in history.items() if n >= 2]
    stop = ("repeated host-level blocker: " + repeated[0]) if repeated else None
    for phase in PHASES:
        steps = receipt["phases"]
        if stop:
            steps[phase] = {"status":"UNTESTED","reason":stop,"inspection":{"status":"UNTESTED"}}
            continue
        need(guard(project, payload, section, phase == "cold", row) == fingerprint, "project content drifted")
        flags = (["--offline"] if phase == "offline" else []) + ["--no-daemon", "--console=plain", "clean", "build"]
        cmd = ["./gradlew", *flags]
        metrics = work / (phase + "-measure.json")
        log = work / (phase + "-raw.log")
        with log.open("xb") as out:
            result = subprocess.run([sys.executable, "-I", str(measure), "--label", phase,
                                     "--record", str(metrics), "--", *cmd], cwd=project,
                                    stdout=out, stderr=subprocess.STDOUT, env=env)
        data = json.loads(metrics.read_bytes())
        need(data["exit"] == result.returncode, "measurement exit differs")
        build = {"command": " ".join(cmd), "measurement": data, "private_log_sha256": sha(log),
                 "inspection":{"status":"UNTESTED"}}
        steps[phase] = build
        if result.returncode:
            status, why = cause(log)
            build.update(status=status, reason=why)
            if status == "BLOCKED" and why != "required cached dependency unavailable":
                history[why] = history.get(why, 0) + 1
            stop = "no successful preceding build or established complete cache"
        else:
            build["status"] = "PASS"
            build["inspection"] = inspect_artifact(project, payload, section, work, phase, env)
            if build["inspection"]["status"] != "PASS":
                stop = "production inspection failed; keep evidence before another clean"
    return receipt


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    for key in ("composition","admissions","jdk","cache","work","evidence"):
        ap.add_argument("--" + key, required=True, type=absolute)
    ap.add_argument("--case", choices=LABELS, help="replay only this admitted project with a new work/cache root")
    ap.add_argument("--cloud-proxy", action="store_true", help="use the pinned process-local A helper")
    a = ap.parse_args()
    os.umask(0o077)
    rows = json.loads(regular(a.admissions).read_bytes())
    need(isinstance(rows, list), "expected a list of successful admissions, not a filesystem search")
    cases = {}
    for r in rows:
        need(r["label"] in LABELS and r["label"] not in cases and type(r["b_exit"]) is int
             and type(r["c_exit"]) is int and r["b_exit"] == r["c_exit"] == 0, "unrecognized admission")
        cases[r["label"]] = r
    need(not a.case or a.case in cases, "selected case was not admitted")
    private_parent(a.admissions); private_parent(a.evidence)
    disjoint([a.work, a.cache, a.composition, a.jdk, a.evidence, a.admissions,
              *[absolute(r[k]) for r in rows for k in ("project","payload")]])
    for new in (a.work,a.cache):
        private_parent(new); new.mkdir(mode=0o700)
    section = a.composition / "experiments/tech-01"
    result = {"cases":[], "scope":"Gradle offline is not physical disconnection; inspection is not gameplay.",
              "timestamp_utc":datetime.now(timezone.utc).isoformat(), "rss":"A's sampled process-tree RSS in KiB"}
    history = {}
    with a.evidence.open("x") as out:
        for label in LABELS:
            if label not in cases or (a.case and a.case != label):
                continue
            result["cases"].append(one(a, cases[label], section, history))
            out.seek(0); json.dump(result,out,sort_keys=True,indent=2); out.write("\n"); out.truncate(); out.flush()
        if not result["cases"]:
            json.dump(result,out,sort_keys=True,indent=2); out.write("\n")
    print("I4 evidence written. See each phase and its separate inspection; harness exit is not a build result.")


if __name__ == "__main__":
    main()
