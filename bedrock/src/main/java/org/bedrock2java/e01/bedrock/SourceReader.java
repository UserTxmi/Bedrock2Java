package org.bedrock2java.e01.bedrock;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Map;
import java.util.Set;

/** Parse documents from a checked snapshot map, never from a host path. */
public final class SourceReader {
    private static final String ITEM = "/minecraft:item", C = ITEM + "/components";
    private static final String DESC = ITEM + "/description", ID = DESC + "/identifier";
    private static final String DISPLAY = "minecraft:display_name", STACK = "minecraft:max_stack_size";
    private static final String ICON = "minecraft:icon", GLINT = "minecraft:glint";
    private static final Set<String> NO = Set.of();
    public record Documents(ManifestReader.Pair manifests, SourceItem item) {}
    private SourceReader() {}

    public static Documents documents(Map<String, byte[]> files) throws InputProblem {
        ManifestReader.Pair manifests = ManifestReader.read(files);
        var items = files.keySet().stream().filter(p -> p.startsWith("BP/items/") && p.endsWith(".json"))
                .sorted().toList();
        if (items.size()!=1) {
            throw new InputProblem("ITEM-001","","BP/items","","Exactly one item definition is required.");
        }
        String file = items.getFirst();
        if (!ItemRules.stem(file.substring("BP/items/".length(),file.length()-5))) {
            throw new InputProblem("PATH-001","",file,"","Unsupported item filename.");
        }
        return new Documents(manifests,item(manifests, file, StrictJson.parse(files.get(file),file)));
    }

    public static SourceItem read(Map<String, byte[]> files) throws InputProblem {
        return documents(files).item();
    }

    private static SourceItem item(ManifestReader.Pair packs, String file, JsonNode root) throws InputProblem {
        var initial = new JsonShape("ITEM-001",file,"");
        initial.object(root, "", Set.of("format_version","minecraft:item"),NO);
        if (!"1.21.90".equals(initial.string(root.path("format_version"),"/format_version"))) {
            throw initial.invalid("/format_version","Expected item format 1.21.90.");
        }
        var node = root.path("minecraft:item");
        initial.object(node,ITEM,Set.of("description","components"),NO);
        var desc = node.path("description");
        initial.object(desc,DESC,Set.of("identifier"),NO);
        String id = initial.string(desc.path("identifier"),ID);
        if (!ItemRules.id(id)) throw initial.invalid(ID,"Invalid or reserved item identifier.");
        var s = new JsonShape("ITEM-001",file,id);
        var c = node.path("components");
        s.object(c,C,Set.of(DISPLAY,STACK,ICON),Set.of(GLINT));
        var d = c.path(DISPLAY);
        s.object(d,C+"/"+DISPLAY,Set.of("value"),NO);
        String name = s.string(d.path("value"),C+"/"+DISPLAY+"/value");
        if (!ItemRules.display(name)) throw s.invalid(C+"/"+DISPLAY+"/value","Invalid literal display name.");
        int stack = s.integer(c.path(STACK),C+"/"+STACK,1,64);
        var icon = c.path(ICON);
        s.object(icon,C+"/"+ICON,Set.of("textures"),NO);
        var textures = icon.path("textures");
        s.object(textures,C+"/"+ICON+"/textures", Set.of("default"),NO);
        String key = s.string(textures.path("default"),C+"/"+ICON+"/textures/default");
        if (!ItemRules.stem(key)) throw s.invalid(C+"/"+ICON+"/textures/default","Invalid texture key.");
        Boolean glint = null;
        if (c.has(GLINT)) {
            if (!c.path(GLINT).isBoolean()) throw s.invalid(C+"/"+GLINT,"Glint must be a JSON boolean.");
            glint = c.path(GLINT).booleanValue();
        }
        return new SourceItem(packs.behavior().header().uuid(),file,id,name,stack,key,glint);
    }
}
