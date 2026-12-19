package org.bedrock2java.e02.bedrock;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.core.StreamReadConstraints;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.core.exc.StreamConstraintsException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bedrock2java.inspect.Inspection;
import org.bedrock2java.inspect.Inspection.Fault;

/** Strict, in-memory JSON for inspect/v1, independent of e01/v1. */
public final class InspectJson {
    private static final int MAX_TOKENS_PER_FILE = 262_144;
    private static final int MAX_SCALARS = 65_536;
    private static final int MAX_NUMBER = 64;
    private static final JsonFactory JSON = JsonFactory.builder()
            .disable(JsonFactory.Feature.INTERN_FIELD_NAMES)
            .disable(JsonFactory.Feature.CANONICALIZE_FIELD_NAMES)
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .streamReadConstraints(StreamReadConstraints.builder().maxNestingDepth(48)
                    .maxNameLength(2 * MAX_SCALARS).maxStringLength(2 * MAX_SCALARS)
                    .maxNumberLength(MAX_NUMBER).build())
            .build();

    private InspectJson() {}

    /**
     * A bounded, read-only shape for B2/B3 projections. Null coordinates mean absent;
     * JSON null, booleans and nonprojectable numbers are present, opaque values.
     */
    public sealed interface Value permits ObjectValue, ArrayValue, TextValue, IntegerValue, Opaque {
        default Value field(String key) { return null; }
        default Value element(int index) { return null; }
        default int size() { return 0; }
        default boolean isArray() { return false; }
        default String text() { return null; }
    }
    private record ObjectValue(Map<String, Value> fields) implements Value {
        @Override public Value field(String key) { return fields.get(key); }
        @Override public int size() { return fields.size(); }
    }
    private record ArrayValue(List<Value> elements) implements Value {
        @Override public Value element(int index) {
            return index >= 0 && index < elements.size() ? elements.get(index) : null;
        }
        @Override public int size() { return elements.size(); }
        @Override public boolean isArray() { return true; }
    }
    private record TextValue(String text) implements Value {}
    private record IntegerValue(int number) implements Value {}
    private enum Opaque implements Value { SCALAR }

    public static Value parse(byte[] bytes, Budget budget) throws Fault, InterruptedException {
        if (budget == null || bytes == null) throw new Fault("CONTRACT-001");
        budget.check();
        if (bytes.length > Inspection.MIB) throw new Fault("LIMIT-001");
        try {
            // A character source prevents Jackson's UTF-16/32 autodetection.
            String source = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            if (source.startsWith("\uFEFF")) throw new Fault("JSON-001");
            try (JsonParser parser = JSON.createParser(source)) {
                var tokens = new Tokens(parser, budget);
                Value root = tokens.value(tokens.next());
                if (tokens.next() != null) throw new Fault("JSON-001");
                return root;
            }
        } catch (StreamConstraintsException ignored) {
            throw new Fault("LIMIT-001");
        } catch (IOException ignored) {
            throw new Fault("JSON-001");
        }
    }

    static Integer integer(Value value) {
        return value instanceof IntegerValue number ? number.number : null;
    }

    /** Admit a literal projected string. Invalid content is distinct from a pure scalar-budget overrun. */
    public static String projectedText(String text) throws Fault {
        if (!validText(text)) throw new Fault("PACK-001");
        if (text.codePointCount(0, text.length()) > 160) throw new Fault("LIMIT-001");
        return text;
    }

    static boolean validText(String text) {
        if (text == null) return false;
        boolean nonblank = false;
        for (int i = 0; i < text.length();) {
            int cp = text.codePointAt(i);
            if (isSurrogate(cp) || Character.isISOControl(cp)
                    || cp == 0x2028 || cp == 0x2029 || isBidiControl(cp)) return false;
            if (!Character.isWhitespace(cp) && !Character.isSpaceChar(cp)) nonblank = true;
            i += Character.charCount(cp);
        }
        return nonblank;
    }

    private static boolean isSurrogate(int cp) { return cp >= 0xD800 && cp <= 0xDFFF; }

    // Unicode Bidi_Control; unrelated format characters (such as ZWJ) are not removed.
    private static boolean isBidiControl(int cp) {
        return cp == 0x061C || cp == 0x200E || cp == 0x200F
                || (cp >= 0x202A && cp <= 0x202E) || (cp >= 0x2066 && cp <= 0x2069);
    }

    private static String checkedScalars(String text) throws Fault {
        int count = 0;
        for (int i = 0; i < text.length();) {
            int cp = text.codePointAt(i);
            if (isSurrogate(cp)) throw new Fault("JSON-001");
            if (++count > MAX_SCALARS) throw new Fault("LIMIT-001");
            i += Character.charCount(cp);
        }
        return text;
    }

    private static final class Tokens {
        private final JsonParser parser;
        private final Budget budget;
        private int count;

        Tokens(JsonParser parser, Budget budget) {
            this.parser = parser;
            this.budget = budget;
        }

        JsonToken next() throws IOException, Fault, InterruptedException {
            budget.check();
            JsonToken token = parser.nextToken();
            if (token != null) {
                if (++count > MAX_TOKENS_PER_FILE) throw new Fault("LIMIT-001");
                budget.tokens(1); // Account for keys, structural tokens, and unprojected data alike.
            }
            return token;
        }

        Value value(JsonToken token) throws IOException, Fault, InterruptedException {
            if (token == null) throw new Fault("JSON-001");
            return switch (token) {
                case START_OBJECT -> object();
                case START_ARRAY -> array();
                case VALUE_STRING -> new TextValue(checkedScalars(parser.getText()));
                case VALUE_NUMBER_FLOAT, VALUE_NUMBER_INT -> number(token);
                case VALUE_TRUE, VALUE_FALSE, VALUE_NULL -> Opaque.SCALAR;
                default -> throw new Fault("JSON-001");
            };
        }

        private Value object() throws IOException, Fault, InterruptedException {
            Map<String, Value> fields = new HashMap<>();
            JsonToken token;
            while ((token = next()) != JsonToken.END_OBJECT) {
                if (token != JsonToken.FIELD_NAME) throw new Fault("JSON-001");
                String key = checkedScalars(parser.currentName());
                fields.put(key, value(next()));
            }
            return new ObjectValue(fields);
        }

        private Value array() throws IOException, Fault, InterruptedException {
            List<Value> elements = new ArrayList<>();
            JsonToken token;
            while ((token = next()) != JsonToken.END_ARRAY) elements.add(value(token));
            return new ArrayValue(elements);
        }

        private Value number(JsonToken token) throws IOException, Fault {
            int length = parser.getTextLength();
            if (length > MAX_NUMBER) throw new Fault("LIMIT-001");
            // Only small integers are projected; never expand exponents or coerce decimals.
            if (token == JsonToken.VALUE_NUMBER_INT && length <= 6) return new IntegerValue(parser.getIntValue());
            return Opaque.SCALAR;
        }
    }
}
