"""Linux-only evidence harness, not part of the reader. No checkout, test oracle or network socket in the child."""
import ctypes as c
import errno
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import time

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]


def checked(rc):
    if rc != 0:
        raise RuntimeError("Blocked: cannot create socket-denial filter")


def filter_file(file):
    lib = c.CDLL("libseccomp.so.2")
    lib.seccomp_init.argtypes = [c.c_uint32]
    lib.seccomp_init.restype = c.c_void_p
    lib.seccomp_syscall_resolve_name.argtypes = [c.c_char_p]
    lib.seccomp_rule_add.argtypes = [c.c_void_p, c.c_uint32, c.c_int, c.c_uint]
    lib.seccomp_export_bpf.argtypes = [c.c_void_p, c.c_int]
    lib.seccomp_release.argtypes = [c.c_void_p]
    ctx = lib.seccomp_init(0x7fff0000)  # default allow, deny new sockets; no inherited network descriptors
    if not ctx:
        raise RuntimeError("Blocked: seccomp unavailable")
    try:
        for name in (b"socket", b"socketpair"):
            number = lib.seccomp_syscall_resolve_name(name)
            if number < 0:
                raise RuntimeError("Blocked: unsupported syscall table")
            checked(lib.seccomp_rule_add(ctx, 0x00050000 | errno.EPERM, number, 0))
        checked(lib.seccomp_export_bpf(ctx, file.fileno()))
        file.seek(0)
    finally:
        lib.seccomp_release(ctx)


def main():
    java = Path(os.environ["JAVA_HOME"]).resolve()
    cache = Path(os.environ["GRADLE_USER_HOME"]).resolve()
    jars = [ROOT / name / "build" / "libs" / (name+".jar") for name in ("contracts", "bedrock", "analysis")]
    jackson = sorted((cache / "b2j").glob("jackson-*.jar"))
    if not shutil.which("bwrap") or not shutil.which("cc") or len(jackson) != 3 or not all(p.is_file() for p in jars):
        raise RuntimeError("Blocked: need bwrap, C compiler, three production JARs and three pinned Jackson JARs")
    jars += jackson
    with tempfile.TemporaryDirectory(prefix="inspect-probe-") as tmp:
        caller = Path(tmp) / "caller"
        caller.mkdir()
        cases = ROOT / "analysis/src/test/java/org/bedrock2java/e02/analysis/ReaderBoundaryCases.java"
        subprocess.run([java/"bin/javac","--release","25","-cp",jars[0],"-d",caller,
                        HERE/"InventoryProbe.java",HERE/"IsolatedExchange.java",cases],check=True)
        check_c = "#include <sys/socket.h>\n#include <errno.h>\nint main(void){return !(socket(AF_INET,SOCK_STREAM,0)==-1 && errno==EPERM);}\n"
        socket_test = Path(tmp) / "socket-check"
        subprocess.run(["cc","-x","c","-","-o",socket_test],input=check_c.encode(),check=True)
        witness = ROOT / "contracts/src/main/java/org/bedrock2java/inspect/Inspection.java"
        if not witness.is_file():
            raise RuntimeError("Blocked: missing outside witness")
        cmd = ["bwrap","--die-with-parent","--new-session","--unshare-pid","--clearenv",
               "--ro-bind",java,"/jdk","--ro-bind","/usr/lib","/lib","--ro-bind","/usr/lib64","/lib64",
               "--dev","/dev","--proc","/proc","--tmpfs","/tmp","--dir","/cp","--ro-bind",caller,"/caller",
               "--ro-bind",socket_test,"/socket-check","--setenv","HOME","/tmp","--setenv","LANG","C.UTF-8"]
        cp = ["/caller"]
        for jar in jars:
            target = "/cp/"+jar.name
            cmd += ["--ro-bind",jar,target]
            cp.append(target)
        with tempfile.TemporaryFile() as rules:
            filter_file(rules)
            fixed = cmd + ["--seccomp",str(rules.fileno())]
            subprocess.run(fixed+["/socket-check"],pass_fds=(rules.fileno(),),check=True,timeout=10)
            rules.seek(0)
            start = time.monotonic()
            subprocess.run(fixed+["/jdk/bin/java","-Xmx256m","-XX:-UsePerfData","-cp",":".join(cp),
                                   "InventoryProbe",witness],pass_fds=(rules.fileno(),),check=True,timeout=30)
            print("PASS live provider, denied socket, no checkout or Samples; %.3f s" % (time.monotonic()-start))


if __name__ == "__main__":
    main()
