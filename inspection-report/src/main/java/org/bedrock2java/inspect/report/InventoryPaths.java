package org.bedrock2java.inspect.report;

import static org.bedrock2java.inspect.Inspection.*;
import static org.bedrock2java.inspect.report.InventoryGraph.*;
import java.util.*;

/** Logical slash paths, never host filesystem paths. Marker is part of the container identity. */
final class InventoryPaths {
    private enum Kind { FILE, DIRECTORY, CONTAINER }
    private record Node(String spelling, Kind kind) {}
    private final Map<String,Node> names = new HashMap<>();
    private int dirs, containers;
    private boolean loose, nested;

    static String parent(String path) { return path.substring(0,path.lastIndexOf('/')+1); }
    static String[] spelling(String path, Layout layout) throws Fault {
        valid(path != null); limit(path.length() <= MAX_PATH);
        String[] parts=path.split("/",-1);
        limit(parts.length <= MAX_DEPTH);
        boolean nested=false;
        for (int i=0;i<parts.length;i++) {
            String p=parts[i]; boolean marker=p.endsWith("!");
            if (marker) p=p.substring(0,p.length()-1);
            String lower=p.toLowerCase(Locale.ROOT);
            limit(p.length()<=64);
            valid(!p.isEmpty() && p.charAt(0)!=' ' && p.charAt(p.length()-1)!=' ' && !p.endsWith("."));
            for (int j=0;j<p.length();j++) {
                char c=p.charAt(j);
                valid(c>='A' && c<='Z' || c>='a' && c<='z' || c>='0' && c<='9' || c=='-' || c=='_' || c=='.' || c==' ');
            }
            String stem = lower.split("\\.",2)[0].stripTrailing();
            valid(!Set.of("con","prn","aux","nul").contains(stem)
                    && !(stem.length()==4 && (stem.startsWith("com") || stem.startsWith("lpt"))
                    && stem.charAt(3)>='1' && stem.charAt(3)<='9'));
            if (marker) {
                valid(!nested && layout!=Layout.MCPACK && lower.endsWith(".mcpack") && i+1<parts.length);
                nested=true;
            } else if (i+1==parts.length) valid(!lower.endsWith(".zip") && !lower.endsWith(".mcaddon") && !lower.endsWith(".mcpack"));
        }
        return parts;
    }
    void add(String path, Layout layout, int leaves) throws Fault {
        String[] parts=spelling(path,layout);
        StringBuilder prefix=new StringBuilder();
        boolean inside=false;
        for (int i=0;i<parts.length;i++) {
            String part=parts[i]; boolean marker=part.endsWith("!");
            if (i>0) prefix.append('/');
            prefix.append(marker ? part.substring(0,part.length()-1) : part);
            Kind kind=marker?Kind.CONTAINER:i+1==parts.length?Kind.FILE:Kind.DIRECTORY;
            String name=prefix.toString(), key=name.toLowerCase(Locale.ROOT);
            Node old=names.putIfAbsent(key,new Node(name,kind));
            if (old!=null) valid(kind!=Kind.FILE && old.kind()==kind && name.equals(old.spelling()));
            else if (kind==Kind.CONTAINER) limit(++containers<=32 && containers+leaves<=MAX_FILES);
            else if (kind==Kind.DIRECTORY) limit(++dirs<=2048);
            if (marker) { inside=true; prefix.append('!'); }
        }
        nested|=inside; loose|=!inside;
        valid(!nested || !loose);
    }
}
