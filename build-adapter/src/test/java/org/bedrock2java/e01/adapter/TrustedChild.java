package org.bedrock2java.e01.adapter;

import java.nio.file.*;

/** Fixed benign helper used only by the supervisor tests; not part of the application/provider. */
public final class TrustedChild {
    public static void main(String[] args) throws Exception {
        switch (args[0]) {
            case "env" -> {
                if (!System.getenv().equals(java.util.Map.of("LANG", "C"))) System.exit(4);
                System.out.print("clean");
            }
            case "family" -> {
                var child = new ProcessBuilder("/usr/bin/sleep", "30").start();
                Files.writeString(Path.of("child.pid"), Long.toString(child.pid()));
                child.waitFor();
            }
            case "output" -> System.out.write(new byte[100_000]);
            default -> throw new IllegalArgumentException("Unknown synthetic test");
        }
    }
}
