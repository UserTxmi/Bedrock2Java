package org.bedrock2java.e02.app;

import com.fasterxml.jackson.core.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import org.bedrock2java.inspect.Inspection.Fault;
import org.bedrock2java.inspect.Inspection.Report;
import static org.bedrock2java.e02.app.InventoryReceipt.require;
import static org.bedrock2java.inspect.Inspection.MAX_REPORT;

/** Compare a stream against the already bounded expected record. Never build a tree from untrusted JSON. */
final class ReceiptJson {
    private static final JsonFactory FACTORY = JsonFactory.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .streamReadConstraints(StreamReadConstraints.builder().maxDocumentLength(MAX_REPORT)
                    .maxNestingDepth(32).maxNameLength(32).maxNumberLength(24).maxStringLength(2048).build())
            .build();
    private static final ObjectMapper RECORDS = new ObjectMapper();

    private ReceiptJson() {}
    static void verify(byte[] json, Report report, InspectTime time) throws Fault, InterruptedException {
        time.check();
        JsonNode expected = RECORDS.valueToTree(report);
        try (var input = FACTORY.createParser(json)) {
            require(input.nextToken() != null);
            compare(input, expected, time);
            require(input.nextToken() == null);
        } catch (IOException malformed) {
            throw new Fault("CONTRACT-001");
        }
    }

    private static void compare(JsonParser in, JsonNode expected, InspectTime time)
            throws Fault, IOException, InterruptedException {
        time.check();
        if (expected.isObject()) {
            require(in.hasToken(JsonToken.START_OBJECT));
            int fields = 0;
            while (in.nextToken() != JsonToken.END_OBJECT) {
                require(in.hasToken(JsonToken.FIELD_NAME));
                var child = expected.get(in.currentName());
                require(child != null && ++fields <= expected.size() && in.nextToken() != null);
                compare(in, child, time);
            }
            require(fields == expected.size());
        } else if (expected.isArray()) {
            require(in.hasToken(JsonToken.START_ARRAY));
            for (var child : expected) {
                require(in.nextToken() != null);
                compare(in, child, time);
            }
            require(in.nextToken() == JsonToken.END_ARRAY);
        } else if (expected.isTextual()) {
            require(in.hasToken(JsonToken.VALUE_STRING) && expected.textValue().equals(in.getText()));
        } else if (expected.isIntegralNumber()) {
            require(in.hasToken(JsonToken.VALUE_NUMBER_INT) && in.getLongValue() == expected.longValue());
        } else {
            require(expected.isNull() && in.hasToken(JsonToken.VALUE_NULL));
        }
    }
}
