package org.bedrock2java.e02.bedrock;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.regex.Pattern;
import org.bedrock2java.e02.bedrock.InspectJson.Value;
import org.bedrock2java.inspect.Inspection.Component;
import org.bedrock2java.inspect.Inspection.Fault;
import org.bedrock2java.inspect.Inspection.Need;
import org.bedrock2java.inspect.Inspection.Pack;
import org.bedrock2java.inspect.Inspection.Version;

/** Projects the declared inspect/v1 manifest fields; never resolves dependencies. */
public final class ManifestParser {
    private static final Pattern UUID = Pattern.compile("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}");
    private static final String NIL_UUID = "00000000-0000-0000-0000-000000000000";

    private ManifestParser() {}

    public static Pack read(String virtualManifest, byte[] bytes, Budget budget) throws Fault, InterruptedException {
        if (virtualManifest == null) throw new Fault("CONTRACT-001");
        Value root = InspectJson.parse(bytes, budget);
        if (!Integer.valueOf(2).equals(InspectJson.integer(root.field("format_version")))) throw malformed();

        Value header = root.field("header");
        if (header == null) throw malformed();
        String name = InspectJson.projectedText(literal(header.field("name")));
        String uuid = uuid(header.field("uuid"));
        Version version = version(header.field("version"));
        List<Component> modules = modules(root.field("modules"), uuid, budget);
        List<Need> needs = needs(root.field("dependencies"), budget);
        budget.check();
        return new Pack(virtualManifest, name, uuid, version, modules, needs);
    }

    private static List<Component> modules(Value value, String header, Budget budget)
            throws Fault, InterruptedException {
        if (value == null || !value.isArray() || value.size() == 0) throw malformed();
        if (value.size() > 32) throw new Fault("LIMIT-001");
        var seen = new HashSet<String>();
        seen.add(header);
        var modules = new ArrayList<Component>(value.size());
        Boolean resourcePack = null;
        for (int i = 0; i < value.size(); i++) {
            budget.check();
            Value object = value.element(i);
            String type = literal(object.field("type"));
            boolean resource = "resources".equals(type);
            if (!resource && !"data".equals(type) && !"script".equals(type)) throw malformed();
            if (resourcePack != null && resource != resourcePack) throw malformed();
            resourcePack = resource;
            String uuid = uuid(object.field("uuid"));
            if (!seen.add(uuid)) throw malformed();
            modules.add(new Component(type, uuid, version(object.field("version"))));
        }
        return modules;
    }

    private static List<Need> needs(Value value, Budget budget) throws Fault, InterruptedException {
        if (value == null) return List.of();
        if (!value.isArray()) throw malformed();
        if (value.size() > 64) throw new Fault("LIMIT-001");
        var needs = new ArrayList<Need>(value.size());
        for (int i = 0; i < value.size(); i++) {
            budget.check();
            Value object = value.element(i);
            Value uuidSelector = object.field("uuid");
            Value moduleSelector = object.field("module_name");
            if ((uuidSelector == null) == (moduleSelector == null)) throw malformed();
            Value requirement = object.field("version");
            needs.add(uuidSelector != null
                    ? new Need(uuid(uuidSelector), version(requirement), "", "")
                    : new Need("", null, InspectJson.projectedText(literal(moduleSelector)),
                            InspectJson.projectedText(literal(requirement))));
        }
        return needs;
    }

    private static Version version(Value value) throws Fault {
        if (value == null || !value.isArray() || value.size() != 3) throw malformed();
        return new Version(part(value.element(0)), part(value.element(1)), part(value.element(2)));
    }

    private static int part(Value value) throws Fault {
        Integer number = InspectJson.integer(value);
        if (number == null || number < 0 || number > 65_535) throw malformed();
        return number;
    }

    private static String uuid(Value value) throws Fault {
        String literal = literal(value);
        if (literal == null || !UUID.matcher(literal).matches() || NIL_UUID.equals(literal)) throw malformed();
        return literal;
    }

    private static String literal(Value value) {
        return value == null ? null : value.text();
    }

    private static Fault malformed() { return new Fault("PACK-001"); }
}
