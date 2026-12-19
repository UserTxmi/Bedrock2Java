package org.bedrock2java.e01.bedrock;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Set;

/** Exact keys: unknown features must not be silently normalized or dropped. */
record JsonShape(String code, String file, String id) {
    InputProblem invalid(String pointer, String reason) {
        return new InputProblem(code, id, file, pointer, reason);
    }
    InputProblem unsupported(String pointer, String reason) {
        return new InputProblem("UNSUPPORTED-001", id, file, pointer, reason);
    }
    void object(JsonNode node, String pointer, Set<String> required, Set<String> optional) throws InputProblem {
        if (!node.isObject()) throw invalid(pointer, "Expected a JSON object.");
        for (var entry : node.properties()) {
            String key = entry.getKey();
            if (!required.contains(key) && !optional.contains(key)) {
                throw unsupported(pointer + "/" + escape(key), "This property is not mapped by e01/v1.");
            }
        }
        for (String key : required.stream().sorted().toList()) {
            if (!node.has(key)) throw invalid(pointer + "/" + escape(key), "A required property is missing.");
        }
    }
    String string(JsonNode node, String pointer) throws InputProblem {
        if (!node.isTextual() || node.textValue().isBlank()) throw invalid(pointer, "Expected nonblank JSON text.");
        return node.textValue();
    }
    int integer(JsonNode node, String pointer, int min, int max) throws InputProblem {
        if (!node.isIntegralNumber() || !node.canConvertToInt() || node.intValue()<min || node.intValue()>max) {
            throw invalid(pointer, "Expected a JSON integer in the supported range.");
        }
        return node.intValue();
    }
    static String escape(String value) { return value.replace("~", "~0").replace("/", "~1"); }
}
