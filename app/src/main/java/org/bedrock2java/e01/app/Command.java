package org.bedrock2java.e01.app;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import org.bedrock2java.e01.Ports.Mode;

/** The four switches in e01/v1. No argfile, environment or config file expansion. */
record Command(Path input, Path output, Mode mode, boolean offline) {
    static boolean help(List<String> args) {
        return List.of("--help").equals(args) || List.of("convert", "--help").equals(args);
    }

    static Command parse(List<String> args) {
        if (args == null || args.isEmpty() || args.size() > 8 || !"convert".equals(args.getFirst()))
            throw new IllegalArgumentException();
        var seen = new HashSet<String>();
        Path input = null, output = null;
        Mode mode = Mode.STRICT;
        boolean offline = false;
        for (int i = 1; i < args.size(); i++) {
            String flag = args.get(i);
            if (flag == null || !seen.add(flag)) throw new IllegalArgumentException();
            if (flag.equals("--offline")) { offline = true; continue; }
            if (!List.of("--input", "--output", "--mode").contains(flag) || ++i >= args.size())
                throw new IllegalArgumentException();
            String value = args.get(i);
            if (value == null || value.isBlank() || value.startsWith("-") || value.startsWith("@"))
                throw new IllegalArgumentException();
            switch (flag) {
                case "--input" -> input = Path.of(value);
                case "--output" -> output = Path.of(value);
                case "--mode" -> mode = switch (value) {
                    case "strict" -> Mode.STRICT;
                    case "permissive" -> Mode.PERMISSIVE;
                    default -> throw new IllegalArgumentException();
                };
                default -> throw new IllegalArgumentException();
            }
        }
        if (input == null || output == null) throw new IllegalArgumentException();
        return new Command(input, output, mode, offline);
    }
}
