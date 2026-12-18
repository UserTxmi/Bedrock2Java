#!/usr/bin/env python3
"""Prepare exact real Java compilation inputs privately; do not redistribute this cache."""
import argparse
from concurrent.futures import ThreadPoolExecutor
import hashlib
import json
import os
from pathlib import Path
import shutil
import tempfile
import urllib.request

META = 'https://piston-meta.mojang.com/v1/packages/8a56e718e635b6285e362744be29149f3402cc6c/26.3.json'
META_SHA256 = '3d134ee4b2fcf6d85eb5703c1c896774cc3d5f8ee8df42f9597911f1d32aeaf4'
FABRIC = 'https://maven.fabricmc.net/net/fabricmc/'
LOADER = 'fabric-loader/0.20.1/fabric-loader-0.20.1.jar'
API = 'fabric-api/fabric-api/0.169.0+26.3/fabric-api-0.169.0+26.3.jar'

def download(spec):
    """All URLs come from constants or from the hash-pinned vendor metadata."""
    path, url, algorithm, digest, size = spec
    permitted = ('https://libraries.minecraft.net/', 'https://piston-data.mojang.com/', FABRIC)
    if not url.startswith(permitted):
        raise ValueError('Unexpected artifact origin')
    with urllib.request.urlopen(url, timeout=45) as response, path.open('xb') as out:
        shutil.copyfileobj(response, out, length=1024 * 1024)
    actual = path.stat().st_size
    with path.open('rb') as jar:
        verified = hashlib.file_digest(jar, algorithm).hexdigest()
    if verified != digest or size is not None and actual != size:
        raise ValueError('Invalid vendor checksum or size: ' + path.name)
    with path.open('rb') as jar:
        sha256 = hashlib.file_digest(jar, 'sha256').hexdigest()
    return (path.name, actual, sha256)

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('cache', type=Path, help='NEW private directory outside Git worktrees')
    dest = parser.parse_args().cache.absolute()
    if dest.exists() or dest.is_symlink():
        parser.error('cache must not exist')
    with urllib.request.urlopen(META, timeout=30) as source:
        data = source.read(1024 * 1024)
    if hashlib.sha256(data).hexdigest() != META_SHA256:
        raise ValueError('Wrong Minecraft metadata hash')
    version = json.loads(data)
    if (version['id'], version['javaVersion']['majorVersion']) != ('26.3', 25):
        raise ValueError('Wrong target')
    with tempfile.TemporaryDirectory(dir=dest.parent) as tmp:
        stage = Path(tmp) / 'verified'
        stage.mkdir(mode=0o700)
        client = version['downloads']['client']
        wanted = [(stage/'minecraft-client-26.3.jar', client['url'], 'sha1', client['sha1'], client['size'])]
        # Exact frozen metadata: allow only common Java coordinates. Skip platform-specific/native classifiers.
        for entry in version['libraries']:
            if 'rules' in entry or len(entry['name'].split(':')) != 3:
                continue
            item = entry['downloads']['artifact']
            wanted.append((stage/Path(item['path']).name, item['url'], 'sha1', item['sha1'], item['size']))
        wanted += [
            (stage / Path(LOADER).name, FABRIC + LOADER, 'sha256',
             'd0c5a082e07410aaff9de7ab196aa6b4236002870f9ba3ad5c1260fcce5110ad', None),
            (stage / Path(API).name, FABRIC + API, 'sha256',
             'd8d7182b2228979ba75efcbcb5610112d95a2035d0f682394b2d5ac0cfccee0b', None)]
        if len({entry[0] for entry in wanted}) != len(wanted):
            raise ValueError('Colliding artifact names')
        with ThreadPoolExecutor(max_workers=4) as executor:
            observed = list(executor.map(download, wanted))
        (stage / 'observed-sha256.txt').write_text(
            ''.join(f'{digest}  {name}\n' for name, _, digest in observed), encoding='utf8')
        (stage / 'classpath.txt').write_text(os.pathsep.join(str(dest / row[0]) for row in observed), encoding='utf8')
        stage.rename(dest)
        print(f'{len(observed)} verified artifacts, {sum(size for _,size,_ in observed)} bytes; no game launched.')

if __name__ == '__main__':
    main()
