package org.bedrock2java.e01.app;

import java.util.List;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;
import static org.bedrock2java.e01.Ports.*;

/** Use only this installation's class loader. Never scan a pack, current directory or profile. */
public final class Main {
    private Main() {}
    public static void main(String[] args) {
        Thread owner = Thread.currentThread();
        Thread stop = Thread.ofPlatform().unstarted(() -> {
            owner.interrupt();
            try { owner.join(3000); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        });
        Runtime.getRuntime().addShutdownHook(stop);
        int code;
        try { code = dispatch(List.of(args)); }
        finally {
            try { Runtime.getRuntime().removeShutdownHook(stop); }
            catch (IllegalStateException alreadyStopping) { /* The signal owns the JVM exit. */ }
        }
        System.exit(code);
    }

    static int dispatch(List<String> args) {
        if (args != null && !args.isEmpty() && "inspect".equals(args.getFirst()))
            return org.bedrock2java.e02.app.InspectLauncher.dispatch(args);
        try {
            Application application = exactlyOne(Application.class);
            if (application == null) { System.err.println("Bedrock2Java: PROVIDER-001"); return 1; }
            // Usage and help do not require sibling providers or filesystem access.
            try { Command.parse(args); }
            catch (IllegalArgumentException invalid) { return application.run(args, null, null); }
            return application.run(args, exactlyOne(Analyzer.class), exactlyOne(Backend.class));
        } catch (ServiceConfigurationError | RuntimeException unavailable) {
            System.err.println("Bedrock2Java: PROVIDER-001"); return 1;
        }
    }
    private static <T> T exactlyOne(Class<T> service) {
        var entries = ServiceLoader.load(service, Main.class.getClassLoader()).stream().limit(2).toList();
        return entries.size() == 1 ? entries.getFirst().get() : null;
    }
}
