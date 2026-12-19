package org.bedrock2java.e01.adapter;

import java.io.IOException;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;

final class LinuxCapsule {
    static final Path BWRAP = Path.of("/usr/bin/bwrap"), PRLIMIT = Path.of("/usr/bin/prlimit");
    private LinuxCapsule() {}

    static void probe(Path scratch, Budget total) throws IOException, InterruptedException {
        if (!"Linux".equals(System.getProperty("os.name")) || !Files.isExecutable(BWRAP)
                || !Files.isExecutable(PRLIMIT) || !Files.isExecutable(Path.of("/usr/bin/true"))) throw BuildStop.host();
        for (Path tool : List.of(BWRAP, PRLIMIT, Path.of("/usr/bin/true"))) LinuxLibraries.requireSystemProgram(tool);
        var cmd = base();
        cmd.addAll(LinuxLibraries.bindings());
        cmd.addAll(List.of("--ro-bind", "/usr/bin/true", "/probe", "--", "/probe"));
        var time = new Budget(Duration.ofMillis(Math.min(total.remainingMillis(), 5000)));
        try {
            if (CapsuleProcess.run(cmd, scratch, time, 16384).exit() != 0) throw BuildStop.host();
        } catch (BuildStop e) { throw e; }
        catch (IOException e) { throw BuildStop.host(); }
    }

    static CapsuleProcess.Outcome build(Path project, OriginalLayout.Original originals, Path jdk, Budget budget)
            throws IOException, InterruptedException {
        var cmd = base();
        cmd.addAll(LinuxLibraries.bindings());
        cmd.addAll(List.of("--ro-bind", jdk.toString(), "/jdk",
                "--ro-bind", originals.repository().toString(), "/repository",
                "--bind", project.toString(), "/work", "--bind", originals.home().toString(), "/gradle",
                "--dir", "/home/build", "--chdir", "/work", "--setenv", "HOME", "/home/build",
                "--setenv", "GRADLE_USER_HOME", "/gradle", "--setenv", "JAVA_HOME", "/jdk",
                "--setenv", "PATH", "/jdk/bin", "--setenv", "LANG", "C.UTF-8", "--",
                "/jdk/bin/java", "-Xmx256m", "-XX:ActiveProcessorCount=2", "-Duser.home=/home/build",
                "-classpath", "/work/gradle/wrapper/gradle-wrapper.jar", "org.gradle.wrapper.GradleWrapperMain",
                "--no-daemon", "--offline", "--no-build-cache", "--no-configuration-cache", "--max-workers=2",
                "-Dorg.gradle.jvmargs=-Xmx768m -XX:ActiveProcessorCount=2 -Duser.home=/home/build",
                "clean", "build"));
        return CapsuleProcess.run(cmd, project, budget, 4L << 20);
    }

    static List<String> base() {
        var cmd = new ArrayList<>(List.of(PRLIMIT.toString(), "--core=0:0", "--cpu=900:900",
                "--nofile=1024:1024", "--nproc=512:512", "--as=8589934592:8589934592",
                "--fsize=1073741824:1073741824", "--", BWRAP.toString(),
                "--unshare-all", "--unshare-user", "--disable-userns", "--die-with-parent", "--new-session",
                "--clearenv", "--cap-drop", "ALL", "--proc", "/proc", "--dev", "/dev",
                "--size", "268435456", "--tmpfs", "/tmp", "--dir", "/usr", "--dir", "/usr/lib",
                "--symlink", "usr/lib", "/lib", "--symlink", "usr/lib", "/lib64",
                "--symlink", "lib", "/usr/lib64"));
        return cmd;
    }
}
