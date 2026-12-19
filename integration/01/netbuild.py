"""Linux x64: run trusted development checks in a new private, loopback-only network namespace.
Unlike Gradle --offline, this physically drops the inherited network. Local IPC stays available.
Only the disposable source, private development cache, JDK and optional empty installation parent
are mounted. No personal profile or inherited credential is exposed to the command."""
import fcntl
import os
import socket
import struct
import sys

def launch_development(cmd):
    """Mount only the verified disposable source, private development cache and read-only JDK."""
    from pathlib import Path
    jdk = Path(os.environ['JAVA_HOME']).resolve(strict=True)
    cache = Path(os.environ['GRADLE_USER_HOME']).resolve(strict=True)
    src = Path.cwd().resolve(strict=True)
    if not (src/'gradle/e01.lock').is_file() or not (jdk/'bin/javac').is_file():
        raise SystemExit('Run in the verified composition with a complete JDK')
    roots = [src, cache, jdk]
    mounts = ['--bind',str(src),'/src','--bind',str(cache),'/gradle','--ro-bind',str(jdk),'/jdk']
    install_args = [i for i, arg in enumerate(cmd) if arg.startswith('-PinstallDir=')]
    if install_args:
        if len(install_args) != 1 or ':app:installPrivate' not in cmd:
            raise SystemExit('Unexpected install destination')
        i = install_args[0]
        dest = Path(cmd[i].split('=',1)[1])
        if not dest.is_absolute() or dest.exists() or dest.is_symlink() or dest.name in ('', '.', '..'):
            raise SystemExit('Install requires a new external destination')
        parent = dest.parent.resolve(strict=True)
        if any(parent.iterdir()):
            raise SystemExit('Use a new empty owner-only installation parent')
        roots.append(parent)
        mounts += ['--bind',str(parent),'/publish']
        cmd[i] = '-PinstallDir=/publish/'+dest.name
    if any(a == b or a.is_relative_to(b) or b.is_relative_to(a) for i, a in enumerate(roots) for b in roots[i+1:]):
        raise SystemExit('Overlapping development mounts')
    if any(p.stat().st_uid != os.geteuid() or p.stat().st_mode & 0o077 for p in roots):
        raise SystemExit('Development mounts must be private and owned by the current account')
    box = ['/usr/bin/bwrap','--unshare-user','--unshare-pid','--unshare-ipc','--new-session',
           '--die-with-parent','--cap-drop','ALL','--clearenv','--ro-bind','/usr','/usr',
           '--symlink','usr/bin','/bin','--symlink','usr/lib','/lib','--symlink','usr/lib64','/lib64',
           '--proc','/proc','--dev','/dev','--tmpfs','/tmp',*mounts,
           '--setenv','HOME','/tmp','--setenv','TZ','UTC','--setenv','LANG','C.UTF-8',
           '--setenv','JAVA_HOME','/jdk','--setenv','GRADLE_USER_HOME','/gradle',
           '--setenv','PATH','/jdk/bin:/usr/bin:/bin','--setenv','PYTHONDONTWRITEBYTECODE','1','--chdir','/src']
    os.execv(box[0],[*box,'--',*cmd])

def main():
    args=sys.argv[1:]
    if args[:1]!=['--inside']:
        if not args: raise SystemExit('supply a trusted local command and its arguments')
        parent=os.readlink('/proc/self/ns/net')
        os.execv('/usr/bin/unshare',['unshare','--user','--map-root-user','--net','--',sys.executable,
                                    os.path.abspath(__file__),'--inside',parent,*args])
    _,parent,*cmd=args
    if not cmd or parent==os.readlink('/proc/self/ns/net'): raise SystemExit('no new network namespace')
    with open('/proc/net/dev') as f: interfaces=[x.split(':')[0].strip() for x in f.read().splitlines()[2:]]
    if interfaces!=['lo']: raise SystemExit('external network interface present')
    with open('/proc/net/route') as f:
        if any(line.split() and line.split()[0]!='Iface' for line in f): raise SystemExit('external route present')
    # SIOCGIFFLAGS/SIOCSIFFLAGS only for the loopback of this new namespace.
    with socket.socket(socket.AF_INET,socket.SOCK_DGRAM) as sock:
        flag=struct.unpack_from('H',fcntl.ioctl(sock,0x8913,struct.pack('16sH22x',b'lo',0)),16)[0]
        fcntl.ioctl(sock,0x8914,struct.pack('16sH22x',b'lo',flag|1))
    with socket.socket() as test:
        test.bind(('127.0.0.1',0));test.listen()
        with socket.create_connection(test.getsockname(),timeout=1):pass
    print('private network: one interface (lo), zero external routes; local TCP verified',flush=True)
    launch_development(cmd)
if __name__=='__main__': main()
