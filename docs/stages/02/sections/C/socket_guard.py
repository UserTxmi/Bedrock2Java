"""Optional Linux x64 QA: execute fixed C tests with socket creation and sends denied.

After the private-tool bootstrap and delivery build, pass the pinned java executable and
the trusted compiled test classpath. No add-on input. This script is not application code.
"""
import ctypes
import errno
import os
import socket
import sys

def require(ok, note):
    if not ok:
        raise SystemExit(note)

def restrict():
    lib = ctypes.CDLL("libseccomp.so.2")
    lib.seccomp_init.argtypes = [ctypes.c_uint32]
    lib.seccomp_init.restype = ctypes.c_void_p
    lib.seccomp_rule_add.argtypes = [ctypes.c_void_p, ctypes.c_uint32, ctypes.c_int, ctypes.c_uint]
    lib.seccomp_load.argtypes = [ctypes.c_void_p]
    lib.seccomp_release.argtypes = [ctypes.c_void_p]
    lib.seccomp_syscall_resolve_name.argtypes = [ctypes.c_char_p]
    ctx = lib.seccomp_init(0x7fff0000)   # SCMP_ACT_ALLOW
    require(ctx, "no filter context")
    try:
        for name in (b"socket", b"socketpair", b"connect", b"sendto", b"sendmsg", b"sendmmsg"):
            number = lib.seccomp_syscall_resolve_name(name)
            deny = 0x00050000 | errno.EACCES  # SCMP_ACT_ERRNO(EACCES)
            require(number >= 0 and lib.seccomp_rule_add(ctx, deny, number, 0) == 0, "rule unavailable")
        require(lib.seccomp_load(ctx) == 0, "filter unavailable")
    finally:
        lib.seccomp_release(ctx)
    for family in (socket.AF_INET, socket.AF_INET6):
        try:
            probe = socket.socket(family)     # Never connect or send any data.
        except OSError as err:
            require(err.errno == errno.EACCES, "unexpected denial")
        else:
            probe.close()
            raise SystemExit("socket creation not denied")
    print("AF_INET, AF_INET6 socket creation denied (EACCES), child inherits filter", flush=True)

if __name__ == "__main__":
    require(len(sys.argv) == 3, "usage: python3 socket_guard.py <pinned-java> <trusted-classpath>")
    require(sys.platform.startswith("linux") and os.uname().machine == "x86_64", "Linux x64 only")
    java, classpath = sys.argv[1:]
    restrict()
    os.execv(java, [java, "-Xmx256m", "-Dinspect.owner=C", "-Dinspect.delivery=true", "-cp", classpath,
        "org.junit.platform.console.ConsoleLauncher", "execute",
        "--select-class", "org.bedrock2java.inspect.ProviderEvidenceTest",
        "--select-class", "org.bedrock2java.inspect.report.IndependentGraphOracleTest",
        "--select-class", "org.bedrock2java.inspect.report.InspectionPortReviewTest",
        "--select-class", "org.bedrock2java.inspect.ReporterInputBoundaryTest",
        "--select-class", "org.bedrock2java.inspect.report.ReportRendererTest",
        "--select-class", "org.bedrock2java.inspect.report.DeclarationMutationTest",
        "--disable-ansi-colors", "--details=summary"])
