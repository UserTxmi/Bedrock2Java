package dev.bedrock2java.emitter;

import java.io.IOException;
import java.nio.file.*;

public final class Main {
    public static void main(String[] args) {
        if (args.length != 2) {
            System.err.println("EMIT-USAGE: java -jar emitter.jar PAYLOAD PROJECT");
            System.exit(64);
        }
        String diagnostic = "EMIT-INPUT: invalid or unreadable v1 payload";
        try {
            Path input = SafePaths.absolute(args[0]);
            var item = Payload.read(input);
            diagnostic = "EMIT-OUTPUT: destination must be new, accessible, and separate from input";
            Path output = SafePaths.absolute(args[1]);
            SafePaths.checkDestination(input, output);
            diagnostic = "EMIT-PLAN: unable to prepare trusted project template";
            var plan = Project.plan(item);
            diagnostic = "EMIT-WRITE: unable to write the new project";
            Project.write(output, plan);
            System.out.println("GENERATED " + item.namespace() + ":" + item.path());
        } catch (IOException | InvalidPathException | SecurityException e) {
            // Never echo untrusted JSON text, filesystem paths or exception messages.
            System.err.println(diagnostic);
            System.exit(1);
        }
    }
    private Main() {}
}
