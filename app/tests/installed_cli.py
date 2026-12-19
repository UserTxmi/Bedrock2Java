#!/usr/bin/env python3
"""Linux-only section control. Use a new private installation + separate private working directory.
This harness adds injected providers ONLY to a disposable copy; it never modifies the installation."""
from pathlib import Path
import datetime, hashlib, json, os, re, shutil, signal, subprocess, sys, tempfile, time, zipfile

def sha(blob): return hashlib.sha256(blob).hexdigest()
def manifest(root):
    return {p.relative_to(root).as_posix(): sha(p.read_bytes()) for p in sorted(root.rglob('*')) if p.is_file()}
def stamp(): return datetime.datetime.now(datetime.timezone.utc).isoformat(timespec='seconds')
def ok(name): print(stamp(), 'PASS', name, flush=True)
def main():
    if sys.platform != 'linux': raise SystemExit("Live Windows is a separate qualification; this Linux harness does not emulate it.")
    install, fixture, examples = (Path(v).resolve(strict=True) for v in sys.argv[1:4])
    if len(sys.argv) != 4: raise SystemExit('installed_cli.py PRIVATE_INSTALL TEST_PROVIDER_JAR FROZEN_EXAMPLES')
    base=manifest(install)
    assert 'bin/bedrock2java' in base and 'lib/app.jar' in base and not any('test' in k.lower() for k in base)
    for jar in (install/'lib').glob('*.jar'):
        with zipfile.ZipFile(jar) as z:
            assert not any(n.startswith(('org/bedrock2java/e01/app/testing/','org/junit/','examples/','vectors/')) or
                n in ('META-INF/services/org.bedrock2java.e01.Ports$Analyzer','META-INF/services/org.bedrock2java.e01.Ports$Backend') for n in z.namelist())
    ok('01 production classpath has no fixtures, sibling providers or JUnit')
    with tempfile.TemporaryDirectory(prefix='e01-private-cli-') as fresh:
        root=Path(fresh); home=root/'copia privada'; shutil.copytree(install,home)
        folder=root/'working'; folder.mkdir(); shutil.copytree(examples,folder/'inputs')
        marker=root/'backend-calls'
        clean=os.environ.copy()
        for k in ('E01_CONTROL_MARKER','E01_ANALYZER_MARKER','E01_CONTROL_CASE',
                  'JAVA_TOOL_OPTIONS','JDK_JAVA_OPTIONS','_JAVA_OPTIONS','CLASSPATH'):
            clean.pop(k,None)
        clean['E01_CONTROL_MARKER']=str(marker)
        def args(inp='lima',out='out',mode='strict'):
            return ['convert','--input','inputs/'+inp,'--output',out,'--mode',mode,'--offline']
        def start(av,scenario='',prod=False,extra=None):
            env=dict(clean,E01_CONTROL_CASE=scenario);env.update(extra or {})
            return subprocess.Popen([str((install if prod else home)/'bin/bedrock2java'),*av],cwd=folder,
                env=env,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True)
        def end(p,expected,code=''):
            output,_=p.communicate(timeout=45)
            assert p.returncode==expected and code in output,(p.returncode,expected,code,output.replace(str(root),'DIR'))
            assert str(root) not in output and str(install) not in output
            return output
        def calls(): return len(marker.read_text().splitlines()) if marker.exists() else 0
        def rejected(av,scenario,code,stat='FAILED',exit=1):
            before=set(folder.glob('.b2j-failure-*'))
            text=end(start(av,scenario),exit,code); new=set(folder.glob('.b2j-failure-*'))-before
            assert len(new)==1 and not (folder/av[4]).exists()
            private=new.pop(); assert private.stat().st_mode & 0o777==0o700
            assert private.name+'/report.html' in text
            j=json.loads((private/'report.json').read_text())
            if code in ('LIMIT-001','JAR-001','BUILD-001'):
                phase,word=('ANALYSIS','análisis') if scenario=='timeout' else (
                    ('BUILD','compilación') if scenario in ('build-limit','build-limit-early','late') else
                    ('VERIFICATION','recibo' if code=='JAR-001' else 'verificación'))
                assert j['phase']==phase and word in text
                for name in ('report.html','conversion.log'):
                    assert word in (private/name).read_text() and code in (private/name).read_text()
            assert j['status']==stat and j['code']==code and j['jar'] is None and 'COMPILED' not in j['evidence']
            return j
        end(start(['--help'],prod=True),0,'Uso:')
        end(start(['convert','--input','@param','--output','o'],prod=True),64,'Uso:')
        shutil.copy2(fixture,folder/'untrusted-working-directory.jar')
        end(start(args(),prod=True,extra={'CLASSPATH':str(fixture)}),1,'PROVIDER-001')
        end(start(['--help'],prod=True,extra={'JDK_JAVA_OPTIONS':'not-a-java-option','JAVA_TOOL_OPTIONS':'not-a-java-option'}),0,'Uso:')
        ok('02 real launcher: help 0, argfile/usage 64, missing providers 1, Java injection variables cleared')
        shutil.copy2(fixture,home/'lib'/'private-test-provider.jar')
        dupe=home/'lib'/'second-test-declaration.jar'
        with zipfile.ZipFile(dupe,'x') as z:
            z.writestr('META-INF/services/org.bedrock2java.e01.Ports$Analyzer','org.bedrock2java.e01.app.testing.SecondAnalyzer\n')
        end(start(args()),1,'PROVIDER-001'); dupe.unlink()
        assert calls()==0 and not (folder/'out').exists()
        ok('02b ambiguous trusted providers are not selected')
        for i,mode in enumerate(('strict','permissive')):
            j=rejected(args('missing','missing-'+mode,mode),'','TEXTURE-001','REJECTED',2)
            assert calls()==0 and j['findings'][0]['source']=='RP/textures/items/missing.png'
        ok('03 Missing in both modes exits 2, no backend, no destination; private reports')
        good=folder/'good'; end(start(args(out='good')),0,'SUCCESS')
        M=manifest(good); report=json.loads((good/'report.json').read_text());receipt=report['hashes']
        assert report['status']=='SUCCESS' and report['evidence']==['ANALYZED','GENERATED','COMPILED']
        assert set(M)==set(receipt)|{'report.json','report.html','conversion.log'}
        assert all(M[k]==v for k,v in receipt.items()) and len(report['findings'])==4 and calls()==1
        ok('04 fresh installed conversion verifies every synthetic receipt byte and three reports')
        props='project/gradle.properties'; jar=report['jar']
        with zipfile.ZipFile(good/jar) as chain:
            mod_id=json.loads(chain.read('fabric.mod.json'))['id']
        assert (good/props).read_text().splitlines()==[
            'archives_base_name='+mod_id, 'org.gradle.daemon=false',
            'org.gradle.jvmargs=-Xmx1G','org.gradle.java.installations.auto-download=false']
        assert receipt[props]==sha((good/props).read_bytes())
        ok('04b editable project: all four exact properties, mod ID and verified receipt hash')
        before=calls()
        end(start(args(out='reordered'), 'reordered-properties'),0,'SUCCESS')
        reordered=folder/'reordered'; reordered_report=json.loads((reordered/'report.json').read_text())
        assert calls()==before+1 and reordered_report['status']=='SUCCESS'
        assert sorted((good/props).read_text().splitlines())==sorted((reordered/props).read_text().splitlines())
        assert (good/props).read_bytes()!=(reordered/props).read_bytes()
        assert reordered_report['hashes'][props]==sha((reordered/props).read_bytes()) and M==manifest(good)
        ok('04d reordered four-property editable project publishes through the installed launcher')
        for scenario in ('without-name','without-daemon','without-jvmargs','without-autodownload','without-properties-file'):
            before=calls()
            rejected(args(out='incomplete-'+scenario),scenario,'JAR-001')
            assert calls()==before+1 and M==manifest(good)
            ok('04e-'+scenario+' JAR-001 exit 1; no new output; previous complete manifest unchanged')
        alternate=folder/'inputs'/'ordinary'
        shutil.copytree(folder/'inputs'/'lima',alternate)
        item=alternate/'BP/items/lima.json'; data=json.loads(item.read_text())
        data['minecraft:item']['description']['identifier']='other:aux'
        item.write_text(json.dumps(data,ensure_ascii=False))
        before=calls();end(start(args('ordinary','aux-output')),0,'SUCCESS'); assert calls()==before+1
        aux=folder/'aux-output'; ar=json.loads((aux/'report.json').read_text())
        assert ar['status']=='SUCCESS' and {f['item'] for f in ar['findings']}=={'other:aux'}
        with zipfile.ZipFile(aux/ar['jar']) as z:
            for asset in ('items/aux.json','models/item/aux.json','textures/item/aux.png','lang/en_us.json'):
                name='assets/other/'+asset; path='project/src/main/resources/'+name
                assert z.read(name)==(aux/path).read_bytes() and ar['hashes'][path]==sha(z.read(name))
            assert json.loads(z.read('assets/other/lang/en_us.json'))['item.other.aux']=='Test Lima'
        ok('04c ordinary input names and real Linux output: other:aux unchanged in project, JAR and report')

        before=calls();end(start(args(out='good')),1,'OUTPUT-001')
        assert M==manifest(good) and calls()==before
        ok('05 occupied destination preserves the complete byte manifest, zero additional backend calls')
        j=rejected(args(out='late'),'late','BUILD-001')
        assert j['evidence']==['ANALYZED','GENERATED']
        end(start(args(out='late')),0,'SUCCESS')
        assert M==manifest(good)
        ok('06 partial backend failure leaves no destination and clean retry succeeds')
        for n in ('bad-hash','short-receipt','unexpected','version','truncated-jar','no-class','jar-icon','wrapper','properties','invalid-model','empty-jar-dir',
                  'near-key','wrong-id','auto-true','daemon-true','jvmargs-extra','duplicate-key',
                  'decoded-duplicate','conflicting-key','wrapper-duplicate'):
            rejected(args(out='negative-'+n),n,'JAR-001');ok('07-'+n+' receipt fails closed')
        for n in ('build-limit','build-limit-early','verification-limit','receipt-property-budget','archive-count-limit'):
            rejected(args(out='negative-'+n),n,'LIMIT-001')
            ok('07-'+n+' uses actual phase, correct Spanish guidance, no publication')
        assert M==manifest(good)
        before=calls(); rejected(args(out='strict-loss'),'loss','LOSS-001','REJECTED',2);assert calls()==before
        end(start(args(out='permissive-loss',mode='permissive'),'loss'),0,'PARTIAL')
        j=json.loads((folder/'permissive-loss'/'report.json').read_text())
        assert j['findings'][-1]['code']=='LOSS-001' and j['status']=='PARTIAL'
        ok('08 strict loss stops; permissive loss is visible and partial')
        rejected(args(out='cancel'),'cancel','CANCELLED',exit=130)
        ok('09 interrupted backend exits 130; final destination absent')
        before=calls();p=start(args(out='signal'),'wait')
        for _ in range(200):
            if calls()>before: break
            time.sleep(.05)
        assert calls()>before; p.send_signal(signal.SIGINT);end(p,130)
        assert not (folder/'signal').exists()
        ok('10 operating-system SIGINT of a live backend exits 130 without publication')
        one=start(args(out='competing')); two=start(args(out='competing'))
        out=[(p,p.communicate(timeout=25)[0]) for p in (one,two)]
        assert sorted(p.returncode for p,_ in out)==[0,1] and any('OUTPUT-001' in s for _,s in out)
        assert manifest(folder/'competing')==M
        ok('11 two installed writer processes: one complete winner, one OUTPUT-001')
        if os.environ.get('E01_LONG_CONTROL')=='1':
            before=calls(); t=time.monotonic()
            rejected(args(out='timeout'),'timeout','LIMIT-001')
            elapsed=time.monotonic()-t
            assert 29<=elapsed<=39 and calls()==before
            ok(f'11b actual 30-second analysis deadline ({elapsed:.2f}s), zero backend calls')
        assert manifest(install)==base and not list(folder.glob('.b2j-run-*'))
        ok('12 original distribution unchanged, no incomplete private run directories')
        print('Install SHA-256',sha(''.join(v+'  '+k+'\n' for k,v in base.items()).encode()))
        print('Synthetic successful output manifest SHA-256',sha(''.join(v+'  '+k+'\n' for k,v in M.items()).encode()))
if __name__=='__main__': main()
