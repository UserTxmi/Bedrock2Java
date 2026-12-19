package org.bedrock2java.e01.analysis.planner;

import java.util.UUID;
import org.bedrock2java.e01.Ports.Bytes;
import org.bedrock2java.e01.bedrock.Asset;
import org.bedrock2java.e01.bedrock.SourceItem;

/** Immutable internal values; only the validated frontend seam is translated here. */
record ItemIr(UUID pack, Identity identity, Properties properties, Icon icon, Glint glint) {
    record Identity(String namespace, String path) {
        String value() {
            return namespace + ":" + path;
        }
    }

    record Properties(String name, int stack, String source) {}
    record Icon(String key, String source, Bytes bytes, String sha256) {}
    enum Glint { NONE, PRESENT }

    static ItemIr from(SourceItem source, Asset asset) {
        int colon = source.id().indexOf(':');
        var id = new Identity(source.id().substring(0, colon), source.id().substring(colon + 1));
        var properties = new Properties(source.name(), source.stack(), source.itemPath());
        var icon = new Icon(source.iconKey(), asset.path(), asset.png(), asset.sha256());
        var glint = Boolean.TRUE.equals(source.glint()) ? Glint.PRESENT : Glint.NONE;
        return new ItemIr(source.pack(), id, properties, icon, glint);
    }
}
