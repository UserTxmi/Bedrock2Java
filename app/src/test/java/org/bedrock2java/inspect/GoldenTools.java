package org.bedrock2java.inspect;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.bedrock2java.inspect.Inspection.*;

/** Test-only bridge to the frozen Samples. Never included in the installed application. */
public final class GoldenTools {
    private GoldenTools() {}
    public static View view(boolean solo) { return solo ? Samples.SOLO : Samples.FULL; }
    public static Inventory inventory(boolean solo) throws Exception { return Samples.inventory(solo); }
    public static Bundle bundle(boolean solo) throws Exception { return Samples.golden(solo); }
    public static void copy(View v, Path root) throws Exception {
        for (var e : v.files().entrySet()) {
            Path file = root.resolve(e.getKey());
            Files.createDirectories(file.getParent());
            Files.write(file, e.getValue().data(), java.nio.file.StandardOpenOption.CREATE_NEW);
        }
    }

    /** Called only by the isolated installed test harness on newly created synthetic roots. */
    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        for (boolean solo : List.of(false, true)) {
            String name = solo ? "solo" : "full";
            copy(view(solo), root.resolve(name));
            Path answers = Files.createDirectory(root.resolve(name + "-expected"));
            Bundle b = bundle(solo);
            Files.writeString(answers.resolve("report.html"), b.html());
            Files.writeString(answers.resolve("report.json"), b.json());
            Files.writeString(answers.resolve("inspection.log"), b.log());
        }
    }

    public static class SampleReader implements Reader {
        @Override public Inventory read(View v) throws Fault {
            if (!view(false).equals(v) && !view(true).equals(v)) throw new Fault("PACK-001");
            try { return inventory(view(true).equals(v)); }
            catch (Exception e) { throw new Fault("CONTRACT-001"); }
        }
    }
    /** A distinct legitimate type for the ambiguous-provider test. */
    public static final class OtherReader extends SampleReader {}
    public static final class OtherReporter extends SampleReporter {}
    public static class SampleReporter implements Reporter {
        @Override public Bundle render(Inventory inventory) throws Fault {
            try { return bundle(inventory.packs().size() == 1); }
            catch (Exception e) { throw new Fault("CONTRACT-001"); }
        }
    }
}
