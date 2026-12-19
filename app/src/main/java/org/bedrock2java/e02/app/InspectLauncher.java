package org.bedrock2java.e02.app;

import java.util.List;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;
import org.bedrock2java.inspect.Inspection;

/** Inspect is dispatched before conversion services. The installation class loader is explicit. */
public final class InspectLauncher {
    private InspectLauncher() {}

    public static int dispatch(List<String> args) {
        final InspectOptions options;
        try { options = InspectOptions.parse(args, true); }
        catch (IllegalArgumentException invalid) { return InspectMessages.usage(System.err); }
        try {
            var command = one(Inspection.Command.class);
            var reader = one(Inspection.Reader.class);
            var reporter = one(Inspection.Reporter.class);
            if (command == null || reader == null || reporter == null)
                return InspectMessages.failure("PROVIDER-001", System.err);
            return command.run(options.absoluteArgs("--output".equals(args.get(1))), reader, reporter);
        } catch (ServiceConfigurationError | RuntimeException unavailable) {
            return InspectMessages.failure("PROVIDER-001", System.err);
        }
    }

    private static <T> T one(Class<T> type) {
        var services = ServiceLoader.load(type, InspectLauncher.class.getClassLoader()).stream().limit(2).toList();
        return services.size() == 1 ? services.getFirst().get() : null;
    }
}
