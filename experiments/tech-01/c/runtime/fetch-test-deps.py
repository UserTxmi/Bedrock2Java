#!/usr/bin/env python3
"""Fetch exact public test tooling into an absent private directory; no system installation."""
import hashlib
import json
from pathlib import Path
import sys
import urllib.request

META = "https://meta.fabricmc.net/v2/versions/loader/26.3/0.20.1"
PIN = "0e49a6029421bb53251eea6533bcc2d40c75888e24d7534b6271f3237286e8c7"
FABRIC = "https://maven.fabricmc.net/"
CENTRAL = "https://repo.maven.apache.org/maven2/"

def exact(url, digest):
    with urllib.request.urlopen(url, timeout=45) as stream:
        data = stream.read(16_777_217)
    if len(data) > 16_777_216 or hashlib.sha256(data).hexdigest() != digest:
        raise ValueError(f"Unexpected artifact or changed metadata at {url}")
    return data

def artifacts(meta):
    yield (FABRIC + "net/fabricmc/fabric-loader-junit/0.20.1/fabric-loader-junit-0.20.1.jar",
           "d8a34f60d0653d8be60673411f5e29125d709be298f9883bbdaf12412b03ec3c")
    yield (CENTRAL + "org/junit/platform/junit-platform-console-standalone/1.10.0/"
           "junit-platform-console-standalone-1.10.0.jar",
           "8192d377bdb53969273ca3805af0eef3b864690f7818300c0d39ac7758da39a0")
    groups = meta["launcherMeta"]["libraries"]
    for entry in groups["common"] + groups["development"]:
        group, artifact, version = entry["name"].split(":")
        if entry["url"] != FABRIC:
            raise ValueError("Unexpected upstream repository")
        yield (f"{FABRIC}{group.replace('.', '/')}/{artifact}/{version}/{artifact}-{version}.jar",
               entry["sha256"])

if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit("Usage: fetch-test-deps.py ABSENT_DIRECTORY")
    dest = Path(sys.argv[1])
    dest.mkdir(mode=0o700, exist_ok=False)
    meta = json.loads(exact(META, PIN))
    for url, digest in artifacts(meta):
        target = dest / url.rsplit("/", 1)[-1]
        target.write_bytes(exact(url, digest))
        print(digest, target.name)
