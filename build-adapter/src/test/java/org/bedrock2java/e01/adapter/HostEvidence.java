package org.bedrock2java.e01.adapter;

import java.nio.file.*;
import java.time.*;
import java.util.List;

/** Standalone after section compilation: no resolver, Gradle wrapper, game inputs, network, or user project. */
public final class HostEvidence {
    private HostEvidence() {}
    public static void main(String[] args) throws Exception {
        if(args.length!=1 || !List.of("inventory","probe").contains(args[0])) throw new IllegalArgumentException();
        System.out.printf("UTC=%s os=%s arch=%s requiredTools=%s verifiedLibraryBindings=%d%n",Instant.now(),
                System.getProperty("os.name"),System.getProperty("os.arch"),
                Files.isExecutable(LinuxCapsule.BWRAP) && Files.isExecutable(LinuxCapsule.PRLIMIT),
                LinuxLibraries.bindings().stream().filter("--ro-bind"::equals).count());
        if(args[0].equals("inventory")) {
            System.out.println("Inventory only; no namespace creation or network access. Not a successful host probe.");
            return;
        }
        Path dir=Files.createTempDirectory("e01-true-",PrivatePaths.PRIVATE);
        try {
            LinuxCapsule.probe(dir,new Budget(Duration.ofSeconds(5)));
            System.out.printf("UTC=%s PASS isolated fixed /usr/bin/true only%n",Instant.now());
        } catch(BuildStop stop) {
            System.out.printf("UTC=%s BLOCKED %s%n",Instant.now(),stop.code); throw stop;
        } finally { PrivatePaths.removeOwnTemporary(dir); }
    }
}
