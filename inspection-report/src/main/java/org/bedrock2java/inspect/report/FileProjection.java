package org.bedrock2java.inspect.report;

import static org.bedrock2java.inspect.Inspection.*;
import static org.bedrock2java.inspect.report.InventoryGraph.*;

/** C checks path compatibility and visible observations, not the absent source bytes. */
final class FileProjection {
    private FileProjection() {}
    static void validate(String path, Entry entry, Budget budget) throws Fault, InterruptedException {
        int slash=path.indexOf('/');
        String folder=slash<0?"":path.substring(0,slash);
        Family expected=Family.OTHER;
        if (path.equals("manifest.json")) expected=Family.MANIFEST;
        else {
            valid(!path.endsWith("/manifest.json"));
            if (path.endsWith(".json")) expected=switch (folder) {
                case "items" -> Family.ITEM; case "entities" -> Family.ENTITY; case "entity" -> Family.CLIENT_ENTITY;
                case "particles" -> Family.PARTICLE; case "models" -> Family.GEOMETRY; default -> Family.OTHER;
            };
            else if (folder.equals("functions") && path.endsWith(".mcfunction")) expected=Family.FUNCTION;
            else if (folder.equals("scripts") && path.endsWith(".js")) expected=Family.SCRIPT;
            else if (folder.equals("textures") && path.endsWith(".png")) expected=Family.TEXTURE;
            else if (folder.equals("texts") && path.endsWith(".lang")) expected=Family.LANGUAGE;
        }
        boolean structured=switch (expected) { case ITEM,ENTITY,CLIENT_ENTITY,GEOMETRY,PARTICLE -> true; default -> false; };
        if (structured || expected==Family.MANIFEST) limit(entry.bytes()<=MIB);
        valid(entry.family()==expected || (structured && entry.family()==Family.OTHER));
        if (!structured || entry.family()==Family.OTHER) { valid(entry.definitions().isEmpty()); return; }
        valid(!entry.definitions().isEmpty() && (expected==Family.GEOMETRY || entry.definitions().size()==1));
        for (int i=0;i<entry.definitions().size();i++) {
            budget.check();
            String owner=switch (expected) {
                case ITEM -> "minecraft:item"; case ENTITY -> "minecraft:entity"; case CLIENT_ENTITY -> "minecraft:client_entity";
                case PARTICLE -> "particle_effect"; case GEOMETRY -> "minecraft:geometry/"+i;
                default -> throw new AssertionError();
            };
            Definition d=entry.definitions().get(i); text(d.id());
            valid(("/"+owner+"/description/identifier").equals(d.pointer()));
        }
    }
}
