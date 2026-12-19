package org.bedrock2java.e01.analysis;

import java.util.List;
import java.util.function.LongSupplier;
import org.bedrock2java.e01.Ports;
import org.bedrock2java.e01.analysis.planner.Planner;
import org.bedrock2java.e01.bedrock.InputCause;
import org.bedrock2java.e01.bedrock.InputProblem;
import org.bedrock2java.e01.bedrock.SourceReader;
import org.bedrock2java.e01.bedrock.assets.Assets;

/** e01/v1 Analyzer ServiceLoader provider. Only the supplied, immutable snapshot can supply input. */
public final class SectionAnalyzer implements Ports.Analyzer {
    private final LongSupplier monotonicClock;
    public SectionAnalyzer() { this(System::nanoTime); }
    SectionAnalyzer(LongSupplier monotonicClock) { this.monotonicClock=monotonicClock; }

    @Override public Ports.Analysis analyze(Ports.Snapshot input, Ports.Mode mode) {
        var deadline=new Deadline(monotonicClock);
        try {
            if (mode==null) throw new InputProblem("ITEM-001","","","",InputCause.MODE_REQUIRED);
            var files=SnapshotBoundary.capture(input,deadline);
            deadline.check();
            var source=SourceReader.read(files);
            deadline.check();
            var asset=Assets.resolve(files,source);
            deadline.check();
            var result=Planner.plan(source,asset,mode);
            deadline.check();
            return result;
        } catch (InputProblem p) {
            var fidelity="UNSUPPORTED-001".equals(p.code()) ? Ports.Fidelity.UNSUPPORTED : Ports.Fidelity.INVALID;
            return new Ports.Rejected(List.of(new Ports.Finding(p.code(), Ports.Severity.ERROR,p.item(),p.source(),
                    p.pointer(),fidelity,p.reason().description(),"No se puede generar un plan completo que conserve el contenido del paquete.",
                    "Se rechazó la captura del paquete sin generar un plan.",remedy(p))));
        }
    }

    private static String remedy(InputProblem problem) {
        if (problem.reason() == InputCause.ITEM_NAME || ("ITEM-001".equals(problem.code())
                && "/minecraft:item/components/minecraft:display_name/value".equals(problem.pointer()))) {
            return "Escribí un nombre en texto sin formato: hasta 80 valores escalares Unicode, no solo espacios y sin controles ni códigos de formato.";
        }
        if ("ITEM-001".equals(problem.code()) && "/minecraft:item/components/minecraft:max_stack_size".equals(problem.pointer())) {
            return "Indicá una cantidad máxima por pila entera, entre 1 y 64.";
        }
        if (problem.reason() == InputCause.DEADLINE) {
            return "Volvé a intentar el análisis sin cancelarlo y dentro del plazo de 30 segundos.";
        }
        if (problem.reason() == InputCause.MODE_REQUIRED) return "Elegí el modo STRICT o PERMISSIVE.";
        return switch (problem.code()) {
            case "LIMIT-001" -> "Revisá el límite indicado y volvé a intentar el análisis con una entrada que lo respete.";
            case "PATH-001" -> "Usá nombres relativos válidos y distintos para los archivos y directorios del paquete.";
            case "PACK-001" -> "Revisá los manifiestos y corregí el campo indicado o la dependencia entre los paquetes.";
            case "JSON-001" -> "Proporcioná un único valor JSON en UTF-8, sin claves repetidas ni contenido adicional.";
            case "TEXTURE-001" -> "Restaurá el PNG indicado por el atlas.";
            case "TEXTURE-002" -> "Reemplazá la imagen por un PNG válido que cumpla el perfil e01/v1.";
            case "UNSUPPORTED-001" -> "Retirá o reemplazá la característica no admitida solo si podés prescindir de ella.";
            default -> "Corregí la propiedad de origen indicada y volvé a intentar la conversión.";
        };
    }
}
