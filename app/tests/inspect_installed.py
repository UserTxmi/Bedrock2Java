#!/usr/bin/env python3
"""Offline E02-A probe. Requires Linux x64 and a private supported store.

python3 inspect_installed.py NEWLY_INSTALLED_A_DIR TEST_ONLY_SPI_JAR
Requires a trusted private JAVA_HOME; does not modify the installation or open a real add-on.
Run from a new directory outside the checkout. If -Xmx256m coverage is requested, call the
same Main as the launcher separately (the production launcher deliberately drops JVM option env).
"""
import hashlib
import json
import os
import resource
import shutil
import subprocess
import sys
import tempfile
import time
import zipfile
from pathlib import Path


def inventory(root):
    return {p.relative_to(root).as_posix(): hashlib.sha256(p.read_bytes()).hexdigest()
            for p in sorted(root.rglob('*')) if p.is_file()}


def test(install, controls, work):
    java = Path(os.environ['JAVA_HOME']).resolve(strict=True) / 'bin/java'
    base = inventory(install)
    assert len(list((install / 'bin').iterdir())) == 2
    spis = {}
    with_controls = work / 'with-controls'
    shutil.copytree(install, with_controls)
    for jar in (install / 'lib').glob('*.jar'):
        with zipfile.ZipFile(jar) as reader:
            for name in reader.namelist():
                if name.startswith('META-INF/services/org.bedrock2java'):
                    lines = [s for s in reader.read(name).decode().splitlines() if s and not s.startswith('#')]
                    spis.setdefault(name.split('/')[-1], []).extend(lines)
                assert 'GoldenTools' not in name and name != 'org/bedrock2java/inspect/Samples.class'
    assert spis.get('org.bedrock2java.inspect.Inspection$Command') == ['org.bedrock2java.e02.app.InspectCommand']
    assert not any(k.endswith(('$Reader', '$Reporter')) for k in spis)
    with zipfile.ZipFile(controls) as z:
        assert 'org/bedrock2java/inspect/Samples.class' in z.namelist()
    shutil.copyfile(controls, with_controls / 'lib' / 'controls.jar')
    # Misconfigured *conversion-only* service: reaching its resolution would spoil a valid inspect.
    with zipfile.ZipFile(with_controls / 'lib' / 'convert-control.jar', 'x') as z:
        z.writestr('META-INF/services/org.bedrock2java.e01.Ports$Application', 'example.NoSuchConversionProvider\n')

    cwd = work / 'operator'
    cwd.mkdir()
    safe_env = {'PATH': '/usr/bin:/bin', 'JAVA_HOME': str(java.parent.parent),
                'HOME': str(work / 'empty-home'), 'LANG': 'C.UTF-8', 'TZ': 'UTC'}
    Path(safe_env['HOME']).mkdir()
    def command(args, expected, code=None, heap=False, native=True, bare=False):
        tool = install if bare else with_controls
        launch = [str(tool / 'bin' / 'bedrock2java')]
        if heap or not native:
            launch = [str(java), '-Xmx256m', '--disable-@files',
                      '--enable-native-access=ALL-UNNAMED' if native else '--illegal-native-access=deny',
                      '-cp', str(tool / 'lib' / '*'), 'org.bedrock2java.e01.app.Main']
        p = subprocess.run([*launch, *args], cwd=cwd, env=safe_env, stdin=subprocess.DEVNULL,
                           capture_output=True, check=False, timeout=45)
        assert p.returncode == expected and (code is None or code.encode() in p.stderr), (expected, p.returncode)
        assert str(work).encode() not in p.stderr
    subprocess.run([str(java), '-Xmx256m', '-cp', str(with_controls / 'lib' / '*'),
                    'org.bedrock2java.inspect.GoldenTools', str(cwd)], cwd=cwd,
                   env=safe_env, capture_output=True, check=True, timeout=10)
    before = {n: inventory(cwd / n) for n in ('solo', 'full')}
    opt = lambda i, o: ['inspect', '--input', i, '--output', o]
    command(opt('full', 'absent'), 1, 'PROVIDER-001', bare=True)
    command(['inspect', '--input', 'full', '--input', 'full'], 64, 'Uso:', bare=True)
    assert not (cwd / 'absent').exists()
    command(opt('missing', 'unsupported'), 1, 'HOST-001', native=False)
    assert not (cwd / 'unsupported').exists()
    for name, code in [('full', 0), ('solo', 2)]:
        expected = inventory(cwd / (name + '-expected'))
        assert set(expected) == {'report.json', 'report.html', 'inspection.log'}
        for heap in (False, True):
            output = name + '-out-' + str(heap)
            command(opt(name, output), code, 'COMPLETE' if code == 0 else 'ISSUES', heap=heap)
            assert inventory(cwd / output) == expected
        command(opt(name, output), 1, 'OUTPUT-001')
        assert inventory(cwd / output) == expected
    for role, duplicate in [('Reader', 'GoldenTools$OtherReader'), ('Reporter', 'GoldenTools$OtherReporter')]:
        marker = with_controls / 'lib' / 'duplicate.jar'
        with zipfile.ZipFile(marker, 'x') as z:
            z.writestr('META-INF/services/org.bedrock2java.inspect.Inspection$' + role,
                       'org.bedrock2java.inspect.' + duplicate + '\n')
        command(opt('full', 'ambiguous'), 1, 'PROVIDER-001')
        assert not (cwd / 'ambiguous').exists()
        marker.unlink()
    assert before == {n: inventory(cwd / n) for n in before}
    assert base == inventory(install)
    return {'installationFiles': len(base), 'full': inventory(cwd / 'full-out-False'),
            'solo': inventory(cwd / 'solo-out-False'), 'sources': before}


if __name__ == '__main__':
    start = time.monotonic()
    with tempfile.TemporaryDirectory(prefix='e02-inspect-') as folder:
        result = test(Path(sys.argv[1]).resolve(strict=True), Path(sys.argv[2]).resolve(strict=True), Path(folder))
    result['elapsedSeconds'] = round(time.monotonic() - start, 3)
    result['largestChildKiB'] = resource.getrusage(resource.RUSAGE_CHILDREN).ru_maxrss
    print(json.dumps(result, sort_keys=True))
