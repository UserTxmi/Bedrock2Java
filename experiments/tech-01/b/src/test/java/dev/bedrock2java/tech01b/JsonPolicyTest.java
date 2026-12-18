package dev.bedrock2java.tech01b;

import com.google.gson.JsonParser;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;

public final class JsonPolicyTest {
    private static void require(boolean condition, String name) {
        if (!condition) throw new AssertionError(name);
        System.out.println("PASS " + name);
    }

    private static void rejects(byte[] source, String label) {
        try {
            JsonPolicy.object(source);
            throw new AssertionError("unexpectedly accepted " + label);
        } catch (IOException expected) {
            require(!expected.getMessage().isEmpty(), label);
        }
    }

    private static byte[] utf8(String text) { return text.getBytes(StandardCharsets.UTF_8); }

    public static void main(String[] args) throws Exception {
        String duplicate = "{\"o\":{\"n\":1,\"n\":2}}";
        rejects(utf8(duplicate), "Jackson nested duplicate rejected");
        rejects(utf8("{} {}"), "Jackson trailing root rejected");
        rejects(utf8("/*not in the contract*/ {}"), "Jackson comment rejected");
        rejects(utf8("{\"n\":NaN}"), "Jackson non-JSON numeric token rejected");
        rejects(utf8("[]"), "object-root policy");
        rejects(new byte[]{'{','"',(byte)0xff,'"',':','1','}'}, "malformed UTF-8 rejected");
        rejects(utf8("{\"a\":" + "[".repeat(33) + "0" + "]".repeat(33) + "}"), "depth limit");
        rejects(new byte[JsonPolicy.MAX_BYTES + 1], "byte cap");
        var tree = JsonPolicy.object(utf8("{\"i\":5,\"f\":5.0,\"s\":\"5\",\"b\":true}"));
        require(tree.get("i").isIntegralNumber() && !tree.get("f").isIntegralNumber()
                && tree.get("s").isTextual() && tree.get("b").isBoolean(), "node types do not coerce");
        try {
            JsonPolicy.object(utf8("{\n\"x\":}"));
            throw new AssertionError("malformed JSON");
        } catch (IOException expected) {
            require(expected.getMessage().matches("invalid JSON at 2:[0-9]+"), "sanitized line/column");
        }
        JsonReader reader = new JsonReader(new StringReader(duplicate));
        reader.setStrictness(Strictness.STRICT);
        int observed = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("o").get("n").getAsInt();
        require(observed == 2, "Gson STRICT tree kept last duplicate (comparison, not selected)");
    }
}
