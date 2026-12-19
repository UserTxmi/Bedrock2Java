package org.bedrock2java.e01.bedrock;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.StreamReadConstraints;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;

/** Bounded, in-memory JSON only. Do not pass bytes to Jackson's encoding autodetection. */
public final class StrictJson {
    private static final int FILE_LIMIT = 65_536;
    private static final ObjectMapper MAPPER = new ObjectMapper(JsonFactory.builder()
            .streamReadConstraints(StreamReadConstraints.builder().maxNestingDepth(32)
                    .maxStringLength(FILE_LIMIT).maxNameLength(FILE_LIMIT).maxNumberLength(FILE_LIMIT).build())
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build())
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);

    private StrictJson() {}

    public static JsonNode parse(byte[] data, String source) throws InputProblem {
        if (data == null) throw error(source, InputCause.JSON_ABSENT);
        if (data.length > FILE_LIMIT) {
            throw new InputProblem("LIMIT-001", "", source, "", InputCause.JSON_SIZE);
        }
        try {
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(data)).toString();
            if (text.startsWith("\uFEFF")) throw error(source, InputCause.JSON_BOM);
            JsonNode root = MAPPER.readTree(text);
            if (root == null || root.isMissingNode() || !allScalars(root)) {
                throw error(source, InputCause.JSON_SCALARS);
            }
            return root;
        } catch (CharacterCodingException ex) {
            throw error(source, InputCause.JSON_UTF8);
        } catch (IOException ex) {
            throw error(source, InputCause.JSON_SYNTAX);
        }
    }

    private static InputProblem error(String source, InputCause cause) {
        return new InputProblem("JSON-001", "", source, "", cause);
    }

    private static boolean allScalars(JsonNode node) {
        if (node.isTextual()) return scalarString(node.textValue());
        if (node.isObject()) {
            for (var field : node.properties()) {
                if (!scalarString(field.getKey()) || !allScalars(field.getValue())) return false;
            }
        } else if (node.isArray()) {
            for (var item : node) if (!allScalars(item)) return false;
        }
        return true;
    }

    public static boolean scalarString(String value) {
        return value.codePoints().noneMatch(cp -> cp >= 0xD800 && cp <= 0xDFFF);
    }
}
