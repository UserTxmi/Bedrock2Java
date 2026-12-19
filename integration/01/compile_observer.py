"""Compile one integration-only observer without processors, credentials, checkout or external network."""
from pathlib import Path
import os
import subprocess as sp
import sys

def main(jdk, install, output, source):
    jdk,install,source=[Path(p).resolve(strict=True) for p in (jdk,install,source)]
    output=Path(output).absolute()
    if source.name not in {'ProviderProbe.java','BoundaryObserver.java'} or not source.is_file():
        raise SystemExit('Unknown observer source')
    if output.exists() or output.is_symlink() or output.parent.resolve(strict=True)!=output.parent:
        raise SystemExit('Use a fresh external classes directory')
    if any(output.is_relative_to(root) for root in (jdk,install,source.parent)):
        raise SystemExit('Store test classes away from all inputs')
    output.mkdir(mode=0o700)
    code='/code/'+source.name
    args=['/usr/bin/unshare','-Urn','--','/usr/bin/bwrap','--unshare-user','--unshare-pid','--unshare-ipc',
          '--die-with-parent','--new-session','--clearenv','--cap-drop','ALL',
          '--ro-bind','/usr','/usr','--symlink','usr/lib','/lib','--symlink','usr/lib64','/lib64',
          '--symlink','usr/bin','/bin','--proc','/proc','--dev','/dev','--tmpfs','/tmp',
          '--ro-bind',str(jdk),'/jdk','--ro-bind',str(install),'/tool','--ro-bind',str(source),code,
          '--bind',str(output),'/classes','--setenv','LANG','C.UTF-8','--setenv','HOME','/tmp',
          '--setenv','PATH','/jdk/bin:/usr/bin:/bin','--chdir','/tmp','--','/jdk/bin/javac',
          '-proc:none','--release','25','-encoding','UTF-8','-cp','/tool/lib/*','-d','/classes',code]
    sp.run(args,check=True)

if __name__=='__main__':
    if len(sys.argv)!=5: raise SystemExit('usage: compile_observer.py JDK INSTALL NEW_CLASSES SOURCE')
    main(*sys.argv[1:])
