import com.fasterxml.jackson.core.*;
import com.google.gson.*;
import com.google.gson.stream.JsonReader;
import java.io.*;

/** Small malformed/schema comparison, distinct from the product parser; Gson is a test-only alternative. */
class ParserComparison {
    static boolean jackson(String s) {
        try (var p = JsonFactory.builder().enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
                .build().createParser(s)) {
            if (p.nextToken() != JsonToken.START_OBJECT || p.nextToken() != JsonToken.FIELD_NAME
                    || !p.currentName().equals("schema") || p.nextToken() != JsonToken.VALUE_NUMBER_INT
                    || p.getIntValue() != 1) return false;
            return p.nextToken() == JsonToken.END_OBJECT && p.nextToken() == null;
        } catch (Exception invalid) { return false; }
    }

    static boolean gson(String s) {
        // Explicit token name/value checks; JSON Schema is not native to either candidate.
        try (var r = new JsonReader(new StringReader(s))) {
            r.setStrictness(Strictness.STRICT);
            r.beginObject();
            if (!r.nextName().equals("schema") || r.peek() != com.google.gson.stream.JsonToken.NUMBER
                    || !r.nextString().equals("1")) return false;
            if (r.hasNext()) return false;
            r.endObject();
            return r.peek() == com.google.gson.stream.JsonToken.END_DOCUMENT;
        } catch (Exception invalid) { return false; }
    }

    public static void main(String[] args) {
        String[] items = {"{\"schema\":1}", "{\"schema\":2}", "{\"schema\":1,\"schema\":1}",
            "{\"schema\":1.0}", "{\"schema\":", "{\"schema\":1}{}", "{\"schema\":\"1\"}"};
        String[] labels = {"valid", "unknown", "duplicate", "fraction", "malformed", "trailing", "string-number"};
        for (int i = 0; i < items.length; i++) {
            boolean expected = i == 0;
            if (jackson(items[i]) != expected || gson(items[i]) != expected) throw new AssertionError(labels[i]);
            System.out.println("PASS " + labels[i] + " (Jackson and Gson)");
        }
    }
}
