package dev.bedrock2java.tech01b;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.StreamReadConstraints;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;

/** Strict UTF-8 tree parsing without reflection into untrusted types or coercing domain scalars. */
final class JsonPolicy {
    static final int MAX_BYTES = 256 * 1024;
    private static final ObjectMapper MAPPER = new ObjectMapper(JsonFactory.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .streamReadConstraints(StreamReadConstraints.builder()
                    .maxNestingDepth(32).maxNumberLength(32).maxStringLength(16_384).build())
            .build()).enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);

    private JsonPolicy() {}

    static JsonNode object(byte[] bytes) throws IOException {
        if (bytes.length > MAX_BYTES) {
            throw new IOException("JSON byte limit exceeded");
        }
        final String decoded;
        try {
            decoded = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException ex) {
            throw new IOException("invalid UTF-8");
        }
        final JsonNode tree;
        try {
            tree = MAPPER.readTree(decoded);
        } catch (JsonProcessingException ex) {
            var location = ex.getLocation();
            String where = location == null ? "" : " at " + location.getLineNr() + ":" + location.getColumnNr();
            throw new IOException("invalid JSON" + where);
        }
        if (tree == null || !tree.isObject()) {
            throw new IOException("JSON root must be an object");
        }
        return tree;
    }

    static byte[] write(Object value) throws IOException {
        return MAPPER.writeValueAsBytes(value);
    }
}
