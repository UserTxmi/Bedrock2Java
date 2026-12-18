#!/usr/bin/env python3
"""Inspect an already built synthetic output, not a substitute for loading it into a game."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import struct
import subprocess
from zipfile import ZipFile


def require(condition, message):
    if not condition:
        raise ValueError(message)


def inspect(jar, payload):
    spec = json.loads((payload / 'item.json').read_bytes())
    ns, path = spec['id'].split(':', 1)
    key, ref = f"item.{ns}.{path.replace('/', '.')}", f'{ns}:item/{path}'
    root = f'assets/{ns}'
    expected_json = {
        f'{root}/items/{path}.json': {'model': {'type': 'minecraft:model', 'model': ref}},
        f'{root}/models/item/{path}.json': {'parent': 'minecraft:item/generated', 'textures': {'layer0': ref}},
        f'{root}/lang/en_us.json': {key: spec['name']},
    }
    class_name = 'org.bedrock2java.probe.ProbeMod'
    cls = class_name.replace('.', '/') + '.class'
    tex = f'{root}/textures/item/{path}.png'
    with ZipFile(jar) as z:
        names = [n for n in z.namelist() if not n.endswith('/')]
        exact = {*expected_json, tex, cls, 'fabric.mod.json', 'META-INF/MANIFEST.MF'}
        require(len(names) == len(exact) and set(names) == exact, 'Wrong, extra or duplicate JAR entry')
        metadata = json.loads(z.read('fabric.mod.json'))
        require((metadata['schemaVersion'], metadata['id'], metadata['version']) == (1, 'b2j_probe', '0.0.1'),
                'Wrong Fabric mod identity')
        require(metadata['environment'] == '*' and metadata['entrypoints'] == {'main': [class_name]},
                'Common entrypoint changed')
        require(metadata['depends'] == {'fabricloader': '=0.20.1', 'minecraft': '=26.3',
                                      'java': '>=25', 'fabric-api': '=0.169.0+26.3'}, 'Dependency mismatch')
        for name, obj in expected_json.items():
            require(json.loads(z.read(name)) == obj, f'Wrong JSON: {name}')
        icon = (payload / 'icon.png').read_bytes()
        require(z.read(tex) == icon and hashlib.sha256(icon).hexdigest() == spec['sha256'], 'Texture mismatch')
        bytecode = z.read(cls)
    require(bytecode[:4] == bytes.fromhex('cafebabe') and struct.unpack('>H', bytecode[6:8]) == (69,),
            'Unexpected bytecode target')
    for client_ref in (b'net/minecraft/client/', b'org/lwjgl/', b'net/fabricmc/api/ClientModInitializer'):
        require(client_ref not in bytecode, 'Client-only symbol in common class')
    tool = Path(os.environ['JAVA_HOME']) / 'bin' / 'javap'
    disasm = subprocess.check_output([str(tool), '-c', '-classpath', str(jar), class_name], text=True)
    stack = spec['maxStackSize']
    push = rf'iconst_{stack}\b' if 1 <= stack <= 5 else rf'bipush\s+{stack}\b'
    set_stack = push + r'\s*\n\s*\d+: invokevirtual\s+#[0-9]+\s+// Method [^\n]*Item\$Properties\.stacksTo:'
    require(re.search(set_stack, disasm) and 'Registry.register:' in disasm,
            'Registration or stack bytecode missing')
    require(f'// String {ns}\n' in disasm and f'// String {path}\n' in disasm, 'Wrong identifier constants')
    print(f'{spec["id"]} stack={stack} entries={len(exact)} bytecode=69 PNG={spec["sha256"]}'
          f' JAR={hashlib.sha256(jar.read_bytes()).hexdigest()} PASS (static)')


if __name__ == '__main__':
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument('jar', type=Path)
    ap.add_argument('payload', type=Path)
    args = ap.parse_args()
    inspect(args.jar, args.payload)
