package b2j.smoke;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.io.IOException;

/** Minimal synthetic description for exercising a runtime dependency; not the Bedrock2Java payload contract. */
public record SmokeDescriptor(String name) {
    private static final JsonMapper PARSER = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    public static SmokeDescriptor parse(String json) throws IOException {
        JsonNode root = PARSER.readTree(json);
        if (root == null || !root.isObject()) {
            throw new IllegalArgumentException("Expected an object");
        }
        JsonNode schema = root.path("schema");
        if (!schema.isIntegralNumber() || !schema.canConvertToInt() || schema.intValue() != 1) {
            throw new IllegalArgumentException("Unsupported smoke schema");
        }
        JsonNode name = root.path("name");
        if (!name.isTextual() || name.textValue().isBlank()) {
            throw new IllegalArgumentException("Expected a nonblank name");
        }
        return new SmokeDescriptor(name.textValue());
    }
}
