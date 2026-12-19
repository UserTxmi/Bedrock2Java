import java.util.Map;
import java.util.ServiceLoader;
import org.bedrock2java.e01.Ports;

/** Observer on a separate test-only classpath; neither provider nor installation payload. */
public final class ProviderProbe {
    public static void main(String[] args) {
        var entries = Map.of(Ports.Application.class, "org.bedrock2java.e01.app.E01Application",
                Ports.Analyzer.class, "org.bedrock2java.e01.analysis.SectionAnalyzer",
                Ports.Backend.class, "org.bedrock2java.e01.adapter.FabricBackend");
        for (var e : entries.entrySet()) {
            var services = ServiceLoader.load(e.getKey()).stream().toList();
            if (services.size()!=1 || !services.getFirst().get().getClass().getName().equals(e.getValue()))
                throw new IllegalStateException("Missing, ambiguous or unexpected provider");
            System.out.println(e.getKey().getSimpleName()+"="+e.getValue());
        }
    }
}
