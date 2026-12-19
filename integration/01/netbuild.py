"""Linux x64: run trusted development checks in a new private, loopback-only network namespace.
Unlike Gradle --offline, this physically drops the inherited network. Local IPC stays available.
No route, interface or permission in the caller's namespace is changed."""
import fcntl
import os
import socket
import struct
import sys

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
    os.execvp(cmd[0],cmd)
if __name__=='__main__': main()
