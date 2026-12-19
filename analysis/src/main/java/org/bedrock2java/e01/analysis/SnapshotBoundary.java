package org.bedrock2java.e01.analysis;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.bedrock2java.e01.Ports;
import org.bedrock2java.e01.bedrock.InputCause;
import org.bedrock2java.e01.bedrock.InputProblem;
import org.bedrock2java.e01.bedrock.ItemRules;

/** A second boundary over existing JVM values; never interprets strings as host paths. */
final class SnapshotBoundary {
    static final int MAX_FILE=65_536, MAX_TOTAL=1_048_576, MAX_DEPTH=6, MAX_COUNT=32, MAX_DIRECTORIES=64;
    private static final int MAX_PATH = 6 * 64 + 5 + 5;
    private static final Pattern COMPONENT = Pattern.compile("[A-Za-z0-9_-]{1,64}");
    private static final Pattern DEVICE = Pattern.compile("(?i)con|prn|aux|nul|com[1-9]|lpt[1-9]");
    private SnapshotBoundary() {}

    static Map<String,byte[]> capture(Ports.Snapshot input, Deadline deadline) throws InputProblem {
        if (input == null) throw problem("PACK-001","", InputCause.SNAPSHOT_ABSENT);
        var files=input.files();
        if (files.size() > MAX_COUNT) throw limit(InputCause.FILE_COUNT);
        for (String path:files.keySet()) {
            if (path.length()>MAX_PATH) throw limit(InputCause.PATH_LENGTH);
        }
        var paths=files.keySet().stream().sorted().toList();
        validateNames(paths,deadline);
        for (String path:paths) if (!supported(path)) {
            throw problem("UNSUPPORTED-001",path,InputCause.EXTRA_FILE);
        }
        Map<String,byte[]> result=new HashMap<>();
        int total=0;
        for (String p:paths) {
            deadline.check();
            // Bytes has no public size accessor. This is the first possible byte-length check.
            byte[] value=files.get(p).data();
            if (value.length>MAX_FILE) throw problem("LIMIT-001",p,InputCause.FILE_SIZE);
            if (value.length>MAX_TOTAL-total) throw limit(InputCause.TOTAL_SIZE);
            total+=value.length;
            result.put(p,value);
        }
        return Map.copyOf(result);
    }

    private static void validateNames(List<String> paths,Deadline deadline) throws InputProblem {
        var spellings = new HashMap<String,String>();
        var dirs = new HashSet<String>();
        var leaves = new HashSet<String>();
        for (String p:paths) {
            deadline.check();
            String[] parts=p.split("/",-1);
            if (parts.length>MAX_DEPTH) throw limit(InputCause.PATH_DEPTH);
            var prefix=new StringBuilder();
            for (int i=0;i<parts.length;i++) {
                boolean leaf=i==parts.length-1;
                validateComponent(parts[i],leaf);
                if (i>0) prefix.append('/');
                String original=prefix.append(parts[i]).toString();
                String folded=original.toLowerCase(Locale.ROOT);
                String prior=spellings.putIfAbsent(folded,original);
                if ((prior!=null && !prior.equals(original)) || (leaf?dirs:leaves).contains(folded)) {
                    throw problem("PATH-001","",InputCause.AMBIGUOUS_NAME);
                }
                (leaf?leaves:dirs).add(folded);
                if (dirs.size()>MAX_DIRECTORIES) throw limit(InputCause.DIRECTORY_COUNT);
            }
        }
    }

    private static void validateComponent(String component,boolean file) throws InputProblem {
        int dot=component.indexOf('.');
        String name=file && dot>=0 ? component.substring(0,dot) : component;
        if (!COMPONENT.matcher(name).matches() || DEVICE.matcher(name).matches()) {
            throw problem("PATH-001","",InputCause.PATH_COMPONENT);
        }
        if (file && !(component.endsWith(".json") || component.endsWith(".png"))) {
            if (dot<0 || (dot>0 && COMPONENT.matcher(component.substring(dot+1)).matches())) {
                throw problem("UNSUPPORTED-001","",InputCause.FILE_TYPE);
            }
            throw problem("PATH-001","",InputCause.FILE_EXTENSION);
        }
        if (file && dot>=0 && !Set.of(".json",".png").contains(component.substring(dot))) {
            throw problem("PATH-001","",InputCause.REPEATED_EXTENSION);
        }
    }

    private static boolean supported(String path) {
        if (Set.of("BP/manifest.json","RP/manifest.json","RP/textures/item_texture.json").contains(path)) return true;
        return family(path,"BP/items/",".json") || family(path,"RP/textures/items/",".png");
    }
    private static boolean family(String path,String prefix,String extension) {
        return path.startsWith(prefix) && path.endsWith(extension)
                && ItemRules.stem(path.substring(prefix.length(),path.length()-extension.length()));
    }
    private static InputProblem limit(InputCause reason) { return problem("LIMIT-001","",reason); }
    private static InputProblem problem(String code,String file,InputCause reason) {
        return new InputProblem(code,"",file,"",reason);
    }
}
