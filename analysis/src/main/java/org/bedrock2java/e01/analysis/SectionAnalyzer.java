package org.bedrock2java.e01.analysis;

import java.util.List;
import java.util.function.LongSupplier;
import org.bedrock2java.e01.Ports;
import org.bedrock2java.e01.analysis.planner.Planner;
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
            if (mode==null) throw new InputProblem("ITEM-001","","","","A conversion mode is required.");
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
                    p.pointer(),fidelity,p.getMessage(),"An equivalent complete plan cannot be produced.",
                    "Rejected this snapshot without a plan.",remedy(p.code()))));
        }
    }

    private static String remedy(String code) {
        return switch (code) {
            case "LIMIT-001" -> "Reduce input size, count or depth; retry within the analysis budget.";
            case "PATH-001" -> "Use distinct canonical relative pack member names.";
            case "PACK-001" -> "Correct the two manifests and their versioned dependency.";
            case "JSON-001" -> "Supply one strict UTF-8 JSON value without duplicate properties.";
            case "TEXTURE-001" -> "Supply the PNG at the atlas-resolved path.";
            case "TEXTURE-002" -> "Replace the malformed image with a valid supported PNG.";
            case "UNSUPPORTED-001" -> "Remove or replace the unsupported feature explicitly.";
            default -> "Correct the indicated source property and retry.";
        };
    }
}
