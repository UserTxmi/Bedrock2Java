package org.bedrock2java.e02.app;

import java.nio.file.Path;
import java.util.List;

/** Parse exactly two named arguments. Never read argfiles, profiles, or the filesystem. */
record InspectOptions(Path input, Path output) {
    static InspectOptions parse(List<String> args, boolean resolveRelative) {
        if (args == null || args.size() != 5 || !"inspect".equals(args.getFirst()))
            throw new IllegalArgumentException();
        Path input = null, output = null;
        for (int i = 1; i < args.size(); i += 2) {
            String option = args.get(i), value = args.get(i + 1);
            if (value == null || value.isBlank() || value.startsWith("@") || value.startsWith("-"))
                throw new IllegalArgumentException();
            Path path = Path.of(value);
            if (!path.isAbsolute()) {
                if (!resolveRelative) throw new IllegalArgumentException();
                path = path.toAbsolutePath(); // Leave dot-segment policy to the anchored host.
            }
            if ("--input".equals(option) && input == null) input = path;
            else if ("--output".equals(option) && output == null) output = path;
            else throw new IllegalArgumentException();
        }
        if (input == null || output == null) throw new IllegalArgumentException();
        return new InspectOptions(input, output);
    }

    List<String> absoluteArgs(boolean outputFirst) {
        return outputFirst ? List.of("inspect", "--output", output.toString(), "--input", input.toString()) :
                List.of("inspect", "--input", input.toString(), "--output", output.toString());
    }
}
