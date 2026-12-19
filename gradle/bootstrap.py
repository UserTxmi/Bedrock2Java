"""Provision a trusted development checkout only. No project code or game downloads."""
import argparse
import hashlib
import os
from pathlib import Path
import urllib.request

ROOT = Path(__file__).resolve().parents[1]
CENTRAL = 'https://repo.maven.apache.org/maven2/'
GRADLE = 'https://raw.githubusercontent.com/gradle/gradle/v9.8.2/'
LIMIT = 8 * 1024 * 1024


def provision(path, digest, cache, offline):
    wrapper = path == 'gradle/wrapper/gradle-wrapper.jar'
    dest = ROOT / path if wrapper else cache / Path(path).name
    if dest.is_symlink():
        raise SystemExit('Refusing link: ' + dest.name)
    existing = dest.exists()
    if existing:
        with dest.open('rb') as stream:
            data = stream.read(LIMIT + 1)
    elif offline:
        raise SystemExit('Missing offline: ' + dest.name)
    else:
        with urllib.request.urlopen((GRADLE if wrapper else CENTRAL) + path, timeout=30) as stream:
            data = stream.read(LIMIT + 1)
    if len(data) > LIMIT or hashlib.sha256(data).hexdigest() != digest:
        raise SystemExit('Integrity error: ' + dest.name)
    if not existing:
        dest.parent.mkdir(parents=True, exist_ok=True)
        with dest.open('xb') as out:
            out.write(data)
    print('Verified', dest.name)


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--offline', action='store_true')
    args = parser.parse_args()
    home = Path(os.environ['GRADLE_USER_HOME'])
    if not home.is_absolute():
        raise SystemExit('Set GRADLE_USER_HOME to an absolute private path')
    for lock in ('e01.lock', 'inspect.lock'):
        for line in (ROOT / 'gradle' / lock).read_text(encoding='ascii').splitlines():
            if line and not line.startswith('#'):
                checksum, relative = line.split()
                provision(relative, checksum, home / 'b2j', args.offline)
