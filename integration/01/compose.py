"""D139: recover exactly four frozen Git trees, not an integration merge."""
import argparse
import hashlib
import os
from pathlib import Path
import subprocess as sp
import tempfile

BASE = '047789f07fec1e801d27ca622004c34acd553138'
BASE_TREE = '376ec568a2b170e0dd7834267bb12e8247cab47f'
PARTS = (
    ('591a72ecd9267b6bc1ca438a9512d61f80dd6a15','924bb1948bb45b50a95a2546481335d41090d332',55),
    ('4780d2ab4c973b87288ab05e146fdd1d1e67b27f','53e9a5a79a582c38b85a6d92aaf6f7805c9fe134',46),
    ('7b08e8763bb787df8ccd0f98d0b361b8a5d2c371','cff06116590c5a952adca6335b7290eaed034795',90))
TREE = 'ef8089e71d26eda7d10dff1cbcce272e648eb607'

def must(ok, label):
    if not ok: raise SystemExit('Refused: '+label)

def verify(path, expected):
    must(hashlib.sha256(path.read_bytes()).hexdigest()==expected,'fixture digest')

def git(root,*args,data=None):
    return sp.check_output(['git','-C',str(root),*args],input=data)

def compose(src, dst):
    must(not dst.exists() and not dst.is_symlink(),'destination already exists')
    must(git(src,'rev-parse',BASE+'^{tree}').decode().strip()==BASE_TREE,'base tree')
    seen=set()
    stats={'A':0,'M':0}
    for sha,tree,count in PARTS:
        must(git(src,'rev-parse',sha+'^{tree}').decode().strip()==tree,'section tree')
        must(git(src,'merge-base',BASE,sha).decode().strip()==BASE,'ancestor')
        rows=git(src,'diff','--no-renames','--name-status',BASE,sha).decode().splitlines()
        must(len(rows)==count,'section path count')
        for row in rows:
            kind,path=row.split('\t')
            must(kind in stats and path not in seen,'non-disjoint or non-add/modify')
            seen.add(path); stats[kind]+=1
    must(stats=={'A':178,'M':13},'scope counts')
    git(src,'worktree','add','--detach',str(dst),BASE)
    for sha,_,_ in PARTS:
        patch=git(src,'diff','--binary','--full-index','--no-ext-diff',BASE,sha)
        git(dst,'apply','--binary','--index','-',data=patch)
    must(git(dst,'write-tree').decode().strip()==TREE,'composed tree')
    must(len(git(dst,'ls-files','-z').split(b'\x00'))-1==278,'tracked files')
    must(not git(dst,'diff','--name-only') and not git(dst,'ls-files','--others','--exclude-standard'),'worktree differs')
    for row in git(dst,'ls-files','--stage').decode().splitlines():
        meta,rel=row.split('\t'); mode=meta.split()[0]
        f=dst/rel
        must(mode in ('100644','100755') and f.is_file() and not f.is_symlink() and bool(f.stat().st_mode & 0o111)==(mode=='100755'),'file mode')
    rows=(dst/'vectors/SHA256SUMS').read_text().splitlines()
    must(len(rows)==26,'checksum count')
    for row in rows:
        h,rel=row.split(); verify(dst/rel,h)
    h,rel=rows[0].split()
    with tempfile.TemporaryDirectory() as d:
        altered=Path(d)/'altered'; altered.write_bytes((dst/rel).read_bytes()+b'!')
        try: verify(altered,h)
        except SystemExit: pass
        else: raise SystemExit('Alteration went undetected')
    raw=(dst/'gradlew.bat').read_bytes(); blob=git(dst,'show',':gradlew.bat')
    must(b'\n' in blob and raw==blob.replace(b'\n',b'\r\n') and b'\r' not in blob,'BAT CRLF/LF')
    must(os.access(dst/'gradlew',os.X_OK),'gradlew execute')
    print('composed',TREE,'paths=278 modes=278 vectors=26 altered-copy=rejected gradlew=executable BAT=CRLF/blob-LF')

if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__); p.add_argument('source',type=Path);p.add_argument('destination',type=Path)
    a=p.parse_args();compose(a.source.resolve(),a.destination.absolute())
