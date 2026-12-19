#!/usr/bin/env python3
"""Offline, detached, real SPI integration checks. No product build without separately verified prerequisites."""
import argparse
import collections
import datetime as dt
import json
import os
from pathlib import Path
import re
import resource
import subprocess
import sys
import tempfile
import time

from cases import CASES, PRODUCTS, digest, manifest, prepare, project_paths, sha
from verify import need, verify

HERE = Path(__file__).resolve().parent
def utc():
    return dt.datetime.now(dt.timezone.utc).isoformat(timespec="milliseconds").replace("+00:00","Z")

def line(**data):
    print(json.dumps({"utc":utc(), **data},ensure_ascii=False,sort_keys=True),flush=True)

def cmd(cfg, root, action, args, observer=None):
    opt = ["--observer",str(observer)] if observer else []
    return [sys.executable, "-B", str(cfg.launcher), "--install",str(cfg.install),"--jdk",str(cfg.jdk),
            "--case",str(root),*opt,"--", action,*args]

def compile_observer(cfg, root):
    target = root/"counter"
    target.mkdir(mode=0o700)
    subprocess.run([str(cfg.jdk/"bin/javac"),"-proc:none","--release","25","-encoding","UTF-8",
                    "-cp",str(cfg.install/"lib/*"),"-d",str(target),str(HERE/"BoundaryObserver.java")],
                   check=True,timeout=30)
    return target

def observation(raw, root, label, row, measured):
    spec=CASES[label]
    calls = re.findall(r"^D137-CALLS ([0-9]+)$",raw,re.M)
    need(calls == [str(spec.calls)],"entry counter missing or disagrees")
    row["backend_calls"]=int(calls[0])
    items=re.findall(r"^D137-GENERATED (\d+) ([a-f0-9]{64}) ([a-f0-9]{64}) (\d+) ([a-z0-9_:]+) ([0-9a-f]{64})$",raw,re.M)
    if not spec.calls:
        need(not items,"unexpected generation")
        return
    need(len(items)==1,"missing generation observation")
    count,aggregate,png_sha,stack,real_id,name_sha=items[0]
    icon,=(root/"incoming/RP/textures/items").glob("*.png")
    need((count,real_id,int(stack),name_sha,png_sha)==("14",spec.item_id,spec.stack,sha(spec.name.encode()),
         sha(icon.read_bytes())),"typed plan or generated icon differs")
    files=re.findall(r"^D137-PATH ([a-f0-9]{64}) (project/[a-zA-Z0-9/_.-]+)$",raw,re.M)
    hashes={p:s for s,p in files}
    expected, _=project_paths(root,spec)
    need(len(files)==14 and set(hashes)==expected and digest(hashes)==aggregate,"project inventory differs")
    row["project_manifest"]=aggregate
    row["icon"]=png_sha
    measured[label]=hashes

def run_case(cfg, label, owner, target, obs, measured, failures):
    spec=CASES[label]
    root=owner / label
    root.mkdir(mode=0o700)
    prepare(cfg.examples,root,label)
    original=manifest(root/"incoming")
    cli=["convert","--input","/case/incoming","--output","/case/out/result","--mode",spec.mode,"--offline"]
    action="observe" if obs else "launch"
    rw=cmd(cfg,root,action,["BoundaryObserver",*cli] if obs else cli,target if obs else None)
    start=time.monotonic()
    try:
        run=subprocess.run(rw,capture_output=True,encoding="utf-8",timeout=55)
    except subprocess.TimeoutExpired:
        line(check=label,path=action,d108="BLOCKED",reason="deadline, no completed observation")
        failures[(action,"timeout")] += 1
        if failures[(action,"timeout")] >= 2:
            raise RuntimeError("repeated equivalent timeouts: reassess before continuing")
        return False
    raw=run.stdout+"\n"+run.stderr
    try:
        row=verify(root,label,run.returncode,raw)
        need(manifest(root/"incoming")==original,"input mutated")
        if not obs:
            need("D137-CALLS" not in raw, "observer leaked into actual CLI")
        else:
            observation(raw,root,label,row,measured)
        line(check=label,path=action,d108="PASS",seconds=round(time.monotonic()-start,3),
             rc=run.returncode,input_manifest=digest(original),**row)
    except (ValueError,KeyError,IndexError,OSError) as err:
        # Never include provider text, whole paths, inputs, raw logs, or machine information in a public ledger.
        codes=sorted(set(re.findall(r"\b(?:TEXTURE|LOSS|CACHE|ITEM|OUTPUT|PATH|HOST|IO|JAR|ANALYSIS|PROVIDER|BUILD)-\d{3}\b",raw)))
        reason=str(err) if isinstance(err,(ValueError,KeyError)) and "/" not in str(err) else type(err).__name__
        line(check=label,path=action,d108="FAIL",rc=run.returncode,observed_codes=codes,reason=reason[:100])
        return False
    return True

def compare_generations(measured):
    for a,b,allowed in [
            ("lima-12","glint-permissive",set()),
            ("lima-12","lima-3",{"java"}),
            ("ruby-16","ruby-5",{"java"}),
            ("lima-12","unicode",{"lang"}),
            ("lima-12","ordinary-other-aux",{"java","assets"}),
            ("lima-12","novel-23",{"java","assets"})]:
        if a not in measured or b not in measured:
            line(check=a+" vs "+b,path="generated",d108="UNTESTED")
            continue
        x,y=measured[a],measured[b]
        changes=[p for p in x.keys()|y.keys() if x.get(p)!=y.get(p)]
        kinds={"java" if p.endswith(".java") else "lang" if allowed=={"lang"} and "/lang/" in p
               else "assets" if "/assets/" in p else "other" for p in changes}
        need(kinds == allowed,"generation comparison "+a+" "+b)
        line(check=a+" vs "+b,path="generated",d108="PASS",changed=len(changes),categories=sorted(kinds))

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("operation",choices=("matrix","prepare","verify-product"))
    parser.add_argument("--examples",required=True,type=Path)
    parser.add_argument("--launcher",type=Path)
    parser.add_argument("--install",type=Path)
    parser.add_argument("--jdk",type=Path)
    parser.add_argument("--case",choices=CASES.keys(),default="lima-12")
    parser.add_argument("--root",type=Path)
    args=parser.parse_args()
    if args.operation=="prepare":
        need(args.root is not None and not args.root.exists(),"new root required")
        args.root.mkdir(mode=0o700)
        prepare(args.examples,args.root,args.case)
        line(check=args.case,d108="PASS",phase="prepare-only",input_manifest=digest(manifest(args.root/"incoming")))
        return 0
    if args.operation=="verify-product":
        need(args.case in PRODUCTS and args.root is not None and args.jdk is not None,"positive case/root/JDK required")
        # Only for a separately qualified real CLI command that completed successfully and left the requested NEW result.
        row=verify(args.root,args.case,0,"",qualified=True,jdk=args.jdk)
        line(check=args.case,d108="PASS",phase="published-bytes-only",**row)
        return 0
    need(os.name=="posix" and not sys.flags.optimize and args.launcher and args.install and args.jdk,"Linux/JDK/install/launcher required")
    os.umask(0o077)
    started=time.monotonic()
    all_ok=True
    failures=collections.Counter()
    measured={}
    with tempfile.TemporaryDirectory(prefix="d137-matrix-",dir="/tmp") as tmp:
        work=Path(tmp)
        classes=compile_observer(args,work)
        for obs in (False,True):
            owner=work/("counted" if obs else "untouched")
            owner.mkdir(mode=0o700)
            for label in CASES:
                all_ok=run_case(args,label,owner,classes,obs,measured,failures) and all_ok
        # Change just one expected item pointer against an already observed real report; the oracle must reject it.
        from cases import projection
        from verify import compare_projection
        refs=list((work/"untouched/missing-strict/out").glob(".b2j-failure-*/report.json"))
        found=json.loads(refs[0].read_bytes())["findings"] if len(refs)==1 else None
        wrong=projection(CASES["missing-strict"],"BP/items/probe.json","TEXTURE-001")
        wrong[0]=(*wrong[0][:4],"/minecraft:item/description/identifier",wrong[0][-1])
        if found is None:
            line(check="altered oracle rejects",d108="BLOCKED",reason="no single actual Missing report")
            all_ok=False
        else:
            try:
                compare_projection(found,wrong)
            except ValueError:
                line(check="altered oracle rejects",d108="PASS")
            else:
                line(check="altered oracle rejects",d108="FAIL")
                all_ok=False
        # A valid original yields the real typed Plan; one invalid display name is sent directly to C with no Workspace.
        boundary=work/"direct-plan"
        boundary.mkdir(mode=0o700)
        prepare(args.examples,boundary,"lima-12")
        run=subprocess.run(cmd(args,boundary,"observe",["BoundaryObserver","invalid-plan"],classes),capture_output=True,
                           encoding="utf-8",timeout=30)
        good=run.returncode==0 and "D137-BOUNDARY PLAN-001 generated=false null-workspace" in run.stdout and not any((boundary/"out").iterdir())
        line(check="invalid Plan direct only",d108="PASS" if good else "FAIL",rc=run.returncode)
        all_ok=all_ok and good
    compare_generations(measured)
    rs=resource.getrusage(resource.RUSAGE_CHILDREN)
    line(check="measurement",scope="whole matrix including compiler; largest child, not concurrent total",
         wall_seconds=round(time.monotonic()-started,3),max_child_rss_kib=rs.ru_maxrss,
         child_user_seconds=round(rs.ru_utime,3),child_system_seconds=round(rs.ru_stime,3))
    return int(not all_ok)

if __name__=="__main__":
    raise SystemExit(main())
