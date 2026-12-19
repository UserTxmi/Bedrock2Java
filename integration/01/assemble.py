"""Reuse the stock A installer; supplement only the frozen B/C production JAR closure.
Arguments: composed-worktree, absolute-new-destination. Set JAVA_HOME and GRADLE_USER_HOME privately."""
from pathlib import Path
import argparse
import hashlib
import os
import shutil
import stat
import subprocess as sp
import sys
import zipfile
from compose import TREE, git, must

MODULES=('app','host','contracts','analysis','bedrock','build-adapter','fabric')
SERVICES={'Application':'org.bedrock2java.e01.app.E01Application',
          'Analyzer':'org.bedrock2java.e01.analysis.SectionAnalyzer','Backend':'org.bedrock2java.e01.adapter.FabricBackend'}
def sha(data): return hashlib.sha256(data).hexdigest()
def production_payload(src,module):
    """Allow only fresh main classes/resources, plus Gradle's standard manifest."""
    files = {}
    for root in (src/module/'build/classes/java/main',src/module/'build/resources/main'):
        if root.is_dir():
            for entry in root.rglob('*'):
                if entry.is_file():
                    name=entry.relative_to(root).as_posix()
                    must(name not in files,'ambiguous main payload')
                    files[name]=entry
    return files

def validate(src,dest,dev):
    expected={f'{m}.jar' for m in MODULES}
    locks={p.split()[-1].split('/')[-1]:p.split()[0] for p in (src/'gradle/e01.lock').read_text().splitlines() if p and not p.startswith('#')}
    deps={n for n in locks if n.startswith(('jackson-','javapoet-'))}
    expected |= deps
    actual={p.name for p in (dest/'lib').iterdir()}
    must(expected==actual,'installed production JAR set')
    must({p.name for p in dest.iterdir()}=={'bin','lib'} and {p.name for p in (dest/'bin').iterdir()}=={'bedrock2java','bedrock2java.ps1'},'installed structure')
    must((dest.stat().st_mode&0o777)==0o700 and os.access(dest/'bin/bedrock2java',os.X_OK),'installed mode')
    for n in ('bedrock2java','bedrock2java.ps1'):
        must((dest/'bin'/n).read_bytes()==(src/'app/src/launchers'/n).read_bytes(),'launcher bytes')
    classes=set(); services={k:[] for k in SERVICES}; total=0; catalog=set()
    f_resources={}; raw_locks={}
    for n in sorted(expected):
        jar=dest/'lib'/n
        must(jar.is_file() and not jar.is_symlink(),'regular JAR')
        if n in deps:must(sha(jar.read_bytes())==locks[n],'locked dependency')
        else:must(jar.read_bytes()==(src/n[:-4]/'build/libs'/n).read_bytes(),'fresh module JAR')
        with zipfile.ZipFile(jar) as z:
            items=z.namelist(); must(len(items)==len(set(items)),'duplicate jar entries')
            if n not in deps:
                module=n[:-4]; main=production_payload(src,module)
                entries={entry for entry in items if not entry.endswith('/')}
                must(entries==set(main)|{'META-INF/MANIFEST.MF'},'module payload outside main outputs')
                must(all(z.read(rel)==f.read_bytes() for rel,f in main.items()),'main output bytes')
                for folder in ('src/test/resources','build/classes/java/test'):
                    test=src/module/folder
                    if test.exists():
                        must(not any(f.relative_to(test).as_posix() in entries for f in test.rglob('*') if f.is_file()),
                             'test-only class or oracle included')
            for path in items:
                if path.endswith('/'): continue
                total+=1
                must(not (path.startswith(('vectors/','examples/','org/junit/','org/bedrock2java/e01/app/testing/','e01-control/')) or path.endswith(('Test.class','Tests.class')) and path.startswith('org/bedrock2java/')), 'test payload')
                if path.endswith('.class') and not path.endswith('module-info.class'):
                    must(path not in classes,'duplicate class');classes.add(path)
                for spi in services:
                    if path=='META-INF/services/org.bedrock2java.e01.Ports$'+spi:
                        services[spi]+=list(filter(None,(line.split('#',1)[0].strip() for line in z.read(path).decode().splitlines())))
                if path.startswith('org/bedrock2java/fabric/launcher/'): f_resources[path.rsplit('/',1)[1]]=z.read(path)
                if path.startswith('org/bedrock2java/e01/adapter/') and path.endswith('.lock'):raw_locks[path]=z.read(path)
    must(all(services[k]==[v] for k,v in SERVICES.items()),'SPI declarations')
    must(set(f_resources)=={'gradlew','gradlew.bat','gradle-wrapper.properties','gradle-wrapper.jar'},'four launcher resources')
    for name,data in f_resources.items():
        original=(src/name if name.startswith('gradlew') else src/'gradle/wrapper'/name)
        must(data==original.read_bytes(),'embedded wrapper bytes')
    must(sha(f_resources['gradle-wrapper.jar'])==locks['gradle-wrapper.jar'],'wrapper JAR digest')
    must(len(raw_locks)==4,'four bundled catalog locks')
    for k,raw in raw_locks.items():
        must(raw==(src/'build-adapter/src/main/resources'/k).read_bytes(),'embedded lock')
        for r in raw.decode('ascii').splitlines():
            if not r or r.startswith('#'):continue
            ident,size,digest,url=r.split();must(ident not in catalog and int(size)>0 and len(digest)==64 and url.startswith('https://'),'catalog row');catalog.add(ident)
    must(len(catalog)==269,'269 original pins')
    manifest=''.join(f'{sha(f.read_bytes())}  {f.relative_to(dest).as_posix()}\n' for f in sorted(dest.rglob('*')) if f.is_file())
    print(manifest,end='');print('installed-manifest-sha256',sha(manifest.encode()))
    print('modules',len(MODULES),'third-party',len(deps),'distinct-class-paths',len(classes),'jar-entries',total,'catalog',len(catalog),'source-trees-verified')
def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('composed',type=Path);p.add_argument('destination',type=Path)
    a=p.parse_args();src=a.composed.resolve(strict=True);dest=a.destination.absolute();dev=Path(os.environ['GRADLE_USER_HOME']).resolve(strict=True)
    must(not dest.exists() and not dest.is_symlink() and dest.parent.is_dir() and not dest.resolve().is_relative_to(src),'new outside destination')
    must(git(src,'write-tree').decode().strip()==TREE and not git(src,'diff','--name-only') and not git(src,'ls-files','--others','--exclude-standard'),'unexpected tree or untracked sources')
    h=Path(__file__).resolve().parent
    sp.run([sys.executable,str(h/'netbuild.py'),'./gradlew','--offline','--no-daemon','-Pdelivery=true',
            '-PinstallDir='+str(dest),':app:installPrivate',':analysis:jar',':bedrock:jar',':build-adapter:jar',':fabric:jar'],cwd=src,check=True)
    # Frozen module dependency graph: analysis -> bedrock, build-adapter -> fabric -> JavaPoet.
    # A has already installed contracts, host and all three locked Jackson artifacts.
    for f in [*(src/m/'build/libs'/(m+'.jar') for m in ('analysis','bedrock','build-adapter','fabric')),
              dev/'b2j/javapoet-0.24.0.jar']:
        target=dest/'lib'/f.name
        with target.open('xb') as out, f.open('rb') as inp:shutil.copyfileobj(inp,out)
    validate(src,dest,dev)
if __name__=='__main__':main()
