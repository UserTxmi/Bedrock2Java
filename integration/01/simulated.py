"""Targeted boundary controls only. Never give test providers to the real CLI installation.
Usage: python3 simulated.py COMPOSED JDK PRODUCTION TEST_PROVIDER_JAR"""
from pathlib import Path
import hashlib
import json
import os
import shutil
import signal
import subprocess as sp
import sys
import tempfile
import time
import zipfile

def need(ok,msg):
    if not ok: raise SystemExit('Control failed: '+msg)

def manifest(p): return {str(f.relative_to(p)):hashlib.sha256(f.read_bytes()).hexdigest() for f in sorted(p.rglob('*')) if f.is_file()}

def inside():
    os.umask(0o077)
    signal.signal(signal.SIGINT,signal.SIG_DFL)
    need(not Path('/workspace').exists() and Path('/tmp').is_dir(),'checkout visible')
    root=Path('/case'); old=root/'winner'; marker=root/'count'
    def start(name,scenario=''):
        return sp.Popen(['/opt/b2j/bin/bedrock2java','convert','--input','/case/ordinary','--output',str(root/name),'--mode','strict','--offline'],
            cwd='/tmp',stdout=sp.PIPE,stderr=sp.STDOUT,text=True,env=dict(os.environ,
                E01_CONTROL_CASE=scenario,E01_CONTROL_MARKER=str(marker)))
    def finish(p,rc,code=''):
        text=p.communicate(timeout=45)[0];need(p.returncode==rc and code in text,(code or 'status')+' rc='+str(p.returncode))
        need('/case/' not in text and '/opt/' not in text,'private paths in CLI');return text
    def failure(name,scenario,code):
        prev=set(root.glob('.b2j-failure-*'))
        finish(start(name,scenario),1,code)
        new=set(root.glob('.b2j-failure-*'))-prev;need(len(new)==1 and not (root/name).exists(),'publication or missing separate report')
        report=json.loads((new.pop()/'report.json').read_text())
        need(report['code']==code and report['status']=='FAILED' and report['jar'] is None,'safe failure report')
        return report
    def calls():return len(marker.read_text().splitlines()) if marker.exists() else 0
    finish(start('winner'),0,'SUCCESS'); before=manifest(old)
    need(calls()==1,'baseline count')
    failure('omission','without-daemon','JAR-001');need(calls()==2 and manifest(old)==before,'incomplete receipt preservation')
    print('PASS simulated coherent rehashed omission JAR-001/1 no publication; previous manifest intact')
    j=failure('late','late','BUILD-001');need(j['evidence']==['ANALYZED','GENERATED'] and manifest(old)==before,'late failure')
    print('PASS simulated late BUILD-001/1 analyzed/generated without mod, previous manifest intact')
    n=calls();p=start('interrupted','wait')
    for _ in range(250):
        if calls()>n:break
        time.sleep(.04)
    need(calls()==n+1,'waiting backend entered');p.send_signal(signal.SIGINT);finish(p,130)
    need(not (root/'interrupted').exists() and manifest(old)==before,'cancel preservation')
    print('PASS simulated waiting Backend, actual SIGINT/130 and preservation')
    p1,p2=start('race'),start('race')
    texts=[p.communicate(timeout=35)[0] for p in (p1,p2)]
    need(sorted([p1.returncode,p2.returncode])==[0,1] and any('OUTPUT-001' in t for t in texts),'writer arbitration')
    need(manifest(root/'race')==before and manifest(old)==before,'race output and old result')
    print('PASS two real launcher processes / injected providers; one complete winner, one OUTPUT-001; old result intact')
def main():
    if sys.argv[1:]==['--inside']: inside();return
    if len(sys.argv)!=5:raise SystemExit(__doc__)
    src,jdk,prod,fixture=[Path(a).resolve(strict=True) for a in sys.argv[1:]]
    with tempfile.TemporaryDirectory(prefix='d137-control-',dir='/tmp') as tmp:
        base=Path(tmp); case=base/'case';case.mkdir(mode=0o700); copy=base/'test-install'
        shutil.copytree(prod,copy,ignore=shutil.ignore_patterns('analysis.jar','build-adapter.jar'))
        shutil.copy2(fixture,copy/'lib'/'injected-only.jar')
        shutil.copytree(src/'examples/lima',case/'ordinary')
        before=manifest(prod)
        cmd=['/usr/bin/unshare','-Urn','--','/usr/bin/bwrap','--unshare-user','--unshare-pid','--unshare-ipc',
             '--die-with-parent','--new-session','--clearenv','--cap-drop','ALL','--ro-bind','/usr','/usr',
             '--symlink','usr/lib','/lib','--symlink','usr/bin','/bin','--symlink','usr/lib64','/lib64','--proc','/proc','--dev','/dev',
             '--tmpfs','/tmp','--ro-bind',str(jdk),'/opt/jdk','--ro-bind',str(copy),'/opt/b2j','--bind',str(case),'/case',
             '--ro-bind',str(Path(__file__).resolve()),'/control.py','--setenv','JAVA_HOME','/opt/jdk',
             '--setenv','PATH','/opt/jdk/bin:/usr/bin:/bin','--setenv','TZ','UTC','--setenv','LANG','C.UTF-8',
             '--setenv','HOME','/tmp','--chdir','/tmp','--','/usr/bin/python3','/control.py','--inside']
        sp.run(cmd,check=True);need(before==manifest(prod),'pristine production distribution')
if __name__=='__main__':main()
