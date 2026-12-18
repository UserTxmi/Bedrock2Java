"""Fail-closed, Linux-only harness isolation; independent of the converter."""

import ctypes
import ctypes.util
import errno
import os
import shutil
import subprocess
import tempfile
from pathlib import Path


class IsolationUnavailable(RuntimeError):
    """No evidence is possible under the required child policy."""


def network_filter(destination):
    """Use the system libseccomp API; never grant a child extra privileges."""
    library = ctypes.util.find_library("seccomp")
    if not library:
        raise IsolationUnavailable("libseccomp not available")
    lib = ctypes.CDLL(library)
    lib.seccomp_init.argtypes = [ctypes.c_uint32]
    lib.seccomp_init.restype = ctypes.c_void_p
    lib.seccomp_release.argtypes = [ctypes.c_void_p]
    lib.seccomp_syscall_resolve_name.argtypes = [ctypes.c_char_p]
    lib.seccomp_rule_add.argtypes = [ctypes.c_void_p, ctypes.c_uint32, ctypes.c_int, ctypes.c_uint]
    lib.seccomp_export_bpf.argtypes = [ctypes.c_void_p, ctypes.c_int]
    ctx = lib.seccomp_init(0x7FFF0000)  # SCMP_ACT_ALLOW
    if not ctx:
        raise IsolationUnavailable("cannot initialize seccomp")
    try:
        for name in (b"socket", b"socketpair", b"connect", b"io_uring_setup"):
            number = lib.seccomp_syscall_resolve_name(name)
            if number < 0 or lib.seccomp_rule_add(ctx, 0x00050000 | errno.EPERM, number, 0):
                raise IsolationUnavailable("cannot restrict " + name.decode())
        if lib.seccomp_export_bpf(ctx, destination.fileno()):
            raise IsolationUnavailable("cannot export seccomp filter")
        destination.seek(0)
    finally:
        lib.seccomp_release(ctx)


def run_child(jar, jdk, source, destination, label, command=None):
    """Only a copied INPUT, standalone JAR, runtime and empty results are mounted."""
    bwrap = shutil.which("bwrap")
    if not bwrap:
        raise IsolationUnavailable("bubblewrap not installed")
    source = Path(source).resolve(strict=True)
    destination = Path(destination).resolve(strict=True)
    src = "/run-" + label + "/input"
    dst = "/run-" + label + "/out"
    args = [bwrap, "--die-with-parent", "--new-session", "--unshare-user", "--unshare-pid",
            "--unshare-ipc", "--unshare-uts", "--cap-drop", "ALL", "--clearenv",
            "--setenv", "HOME", "/tmp", "--setenv", "PATH", "/jdk/bin:/usr/bin",
            "--setenv", "LANG", "C.UTF-8", "--setenv", "TZ", "UTC"]
    for item in ("/usr", "/lib", "/lib64", "/etc/ld.so.cache", "/etc/localtime"):
        if Path(item).exists():
            args.extend(["--ro-bind", item, item])
    for config in sorted(Path("/etc").glob("java-*-openjdk")):
        args.extend(["--ro-bind", str(config), str(config)])
    args += ["--proc", "/proc", "--dev", "/dev", "--tmpfs", "/tmp",
             "--ro-bind", str(jdk), "/jdk", "--ro-bind", str(jar), "/app/converter.jar",
             "--ro-bind", str(source), src, "--bind", str(destination), dst, "--chdir", "/tmp"]
    child = command or ["/jdk/bin/java", "-XX:-UsePerfData", "-jar", "/app/converter.jar",
                         src, dst + "/payload"]
    with tempfile.TemporaryFile() as bf:
        network_filter(bf)
        args += ["--seccomp", str(bf.fileno()), "--", *child]
        return subprocess.run(args, pass_fds=(bf.fileno(),), stdin=subprocess.DEVNULL,
                              capture_output=True, timeout=45, check=False, env={"PATH": "/usr/bin:/bin"})


def preflight(jar, jdk, source, destination, oracles):
    """Verify exactly the same mounts and filter before any converter invocation."""
    script = """
import errno, json, os, socket, sys
for name in sys.argv[1:]:
    try:
        fd = os.open(name, os.O_RDONLY)
    except FileNotFoundError:
        pass
    else:
        os.close(fd)
        raise SystemExit('unexpectedly opened: oracle or repository')
with open('/run-check/input/BP/manifest.json', 'rb') as manifest:
    if not isinstance(json.load(manifest), dict):
        raise SystemExit('allowed input manifest was not readable JSON')
with open('/app/converter.jar', 'rb') as archive:
    if archive.read(4) != bytes((80, 75, 3, 4)):
        raise SystemExit('allowed JAR was not readable ZIP data')
try:
    socket.socket()
except OSError as ex:
    if ex.errno != errno.EPERM:
        raise
else:
    raise SystemExit('socket unexpectedly allowed')
print('oracle absent; both allowed files opened and read; socket creation denied')
"""
    result = run_child(jar, jdk, source, destination, "check",
                       ["/usr/bin/python3", "-c", script, *map(str, oracles)])
    if result.returncode or not result.stdout.startswith(b"oracle absent;"):
        error = result.stderr.decode(errors="replace").strip()[-380:]
        raise IsolationUnavailable("child policy preflight failed: " + error)
    return result.stdout.decode().strip()
