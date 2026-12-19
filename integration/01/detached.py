"""Linux-only private launch: read-only installation, no checkout and no external interface."""
import argparse
import os
from pathlib import Path
import re
import subprocess
import sys

def check(ok, label):
    if not ok: raise SystemExit('Refused: '+label)

def main():
    p=argparse.ArgumentParser(description=__doc__)
    for k in ('jdk','install','case'):p.add_argument('--'+k,type=Path,required=True)
    p.add_argument('--observer',type=Path)
    p.add_argument('command',nargs=argparse.REMAINDER)
    a=p.parse_args()
    args=a.command[1:] if a.command[:1]==['--'] else a.command
    check(args and args[0] in ('launch','observe','probe'),'unknown command')
    jdk,install,case=[path.resolve(strict=True) for path in (a.jdk,a.install,a.case)]
    check(all(x.is_dir() for x in (jdk,install,case)),'non-directory')
    check(case.stat().st_uid==os.getuid() and case.stat().st_mode & 0o077==0,'non-private case root')
    check(os.access(jdk/'bin/java',os.X_OK) and os.access(install/'bin/bedrock2java',os.X_OK),'missing executable')
    check(all(not x.is_relative_to(y) for x in (jdk,install,case) for y in (jdk,install,case) if x!=y)
          and len({jdk,install,case})==3,'overlapping roots')
    check(subprocess.check_output(['stat','-f','-c','%T',case],text=True).strip()=='tmpfs','unqualified case store')
    cmd=['/usr/bin/unshare','-Urn','--','/usr/bin/bwrap','--unshare-user','--unshare-pid','--unshare-ipc',
         '--die-with-parent','--new-session','--cap-drop','ALL','--clearenv',
         '--ro-bind','/usr','/usr','--symlink','usr/bin','/bin','--symlink','usr/lib','/lib',
         '--symlink','usr/lib64','/lib64','--proc','/proc','--dev','/dev','--tmpfs','/tmp',
         '--ro-bind',str(jdk),'/opt/jdk','--ro-bind',str(install),'/opt/b2j','--bind',str(case),'/case',
         '--setenv','HOME','/tmp','--setenv','TZ','UTC','--setenv','LANG','C.UTF-8',
         '--setenv','PATH','/opt/jdk/bin:/usr/bin:/bin','--setenv','JAVA_HOME','/opt/jdk','--chdir','/tmp']
    if args[0]=='observe':
        check(a.observer and len(args)>=2 and re.fullmatch(r'[A-Za-z_$][\w$]*(\.[A-Za-z_$][\w$]*)*',args[1]),'observer class')
        observer=a.observer.resolve(strict=True)
        check((observer.is_dir() or observer.is_file()) and not observer.is_relative_to(case) and not case.is_relative_to(observer),'observer path')
        target='/observer' if observer.is_dir() else '/observer.jar'
        cmd+=['--ro-bind',str(observer),target]
        command=['/opt/jdk/bin/java','--disable-@files','--enable-native-access=ALL-UNNAMED',
                 '-cp',target+':/opt/b2j/lib/*',*args[1:]]
    else:
        check(a.observer is None,'production/probe must not mount observer')
        command=['/opt/b2j/bin/bedrock2java',*args[1:]] if args[0]=='launch' else ['/bin/sh','-c',
            'test "$PWD" = /tmp && test ! -e /workspace && test ! -e /home && '
            'test ! -e /observer && test ! -e /observer.jar && test "$(stat -f -c %T /tmp)" = tmpfs && '
            'test "$(stat -f -c %T /case)" = tmpfs && test -z "$(grep -v ^Iface /proc/net/route)" && '
            'test "$(tail -n +3 /proc/net/dev | cut -d: -f1 | tr -d " ")" = lo && '
            'printf "%s\\n" "checkout=absent observer=absent cwd=/tmp tmp=tmpfs case=tmpfs externalInterfaces=0 ipv4Routes=0"']
    os.execv(cmd[0],[*cmd,'--',*command])

if __name__=='__main__':main()
