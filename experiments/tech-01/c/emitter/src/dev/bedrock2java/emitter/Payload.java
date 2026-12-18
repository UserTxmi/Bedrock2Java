package dev.bedrock2java.emitter;

import com.fasterxml.jackson.core.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.regex.Pattern;

/** Validated v1 input. No caller-supplied filename is ever used to open a file. */
record Payload(String namespace, String path, String name, int maxStackSize, byte[] icon) {
    private static final Set<String> KEYS = Set.of("schema", "id", "name", "maxStackSize", "icon", "sha256");
    private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final Pattern RESERVED = Pattern.compile("(?:con|prn|aux|nul|com[1-9]|lpt[1-9])(?:\\..*)?");
    private static final JsonFactory JSON = JsonFactory.builder()
        .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
        .streamReadConstraints(StreamReadConstraints.builder().maxNestingDepth(2)
            .maxNumberLength(8).maxStringLength(2048).maxNameLength(32).build()).build();

    static Payload read(Path dir) throws IOException {
        SafePaths.checkNoLinks(dir);
        check(Files.isDirectory(dir, LinkOption.NOFOLLOW_LINKS), "payload must be a directory");
        Set<String> entries = new HashSet<>();
        try (var files = Files.newDirectoryStream(dir)) {
            for (Path p : files) {
                check(entries.size() < 2, "unexpected payload entry");
                entries.add(p.getFileName().toString());
            }
        }
        check(entries.equals(Set.of("item.json", "icon.png")), "expected only item.json and icon.png");
        var decoder = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT);
        String text = decoder.decode(ByteBuffer.wrap(boundedRead(dir.resolve("item.json"), 8192))).toString();
        var data = fields(text);
        check(Integer.valueOf(1).equals(data.get("schema")), "expected schema 1");
        String id = (String) data.get("id");
        check(id.length() <= 160 && ID.matcher(id).matches(), "invalid identifier");
        String[] parts = id.split(":", 2);
        validateSegment(parts[0]);
        for (String part : parts[1].split("/", -1)) validateSegment(part);
        String name = (String) data.get("name");
        check(!name.isBlank() && name.codePointCount(0, name.length()) <= 256 && name.codePoints()
            .noneMatch(c -> Character.isISOControl(c) || Character.getType(c) == Character.SURROGATE
                || Character.getType(c) == Character.FORMAT), "invalid plain display name");
        int stack = (int) data.get("maxStackSize");
        check(stack >= 1 && stack <= 64, "stack must be 1..64");
        check("icon.png".equals(data.get("icon")), "invalid icon reference");
        String digest = (String) data.get("sha256");
        check(digest.matches("[0-9a-f]{64}"), "invalid sha256");
        byte[] icon = boundedRead(dir.resolve("icon.png"), 1_048_576);
        check(hash(icon).equals(digest), "icon digest mismatch");
        Png.validate(icon);
        return new Payload(parts[0], parts[1], name, stack, icon);
    }

    private static Map<String, Object> fields(String text) throws IOException {
        Map<String, Object> result = new HashMap<>();
        try (var parser = JSON.createParser(text)) {
            check(parser.nextToken() == JsonToken.START_OBJECT, "expected JSON object");
            while (parser.nextToken() != JsonToken.END_OBJECT) {
                check(parser.currentToken() == JsonToken.FIELD_NAME, "expected JSON key");
                String key = parser.currentName();
                check(KEYS.contains(key), "unexpected field");
                var token = parser.nextToken();
                if (key.equals("schema") || key.equals("maxStackSize")) {
                    check(token == JsonToken.VALUE_NUMBER_INT, "expected JSON integer");
                    result.put(key, parser.getIntValue());
                } else {
                    check(token == JsonToken.VALUE_STRING, "expected JSON string");
                    result.put(key, parser.getText());
                }
            }
            check(result.keySet().equals(KEYS) && parser.nextToken() == null, "incomplete or trailing JSON");
        }
        return result;
    }

    private static void validateSegment(String part) throws IOException {
        check(!part.isEmpty() && !part.endsWith(".") && part.length() <= 100
            && !RESERVED.matcher(part).matches(), "unsafe identifier segment");
    }

    private static byte[] boundedRead(Path path, int limit) throws IOException {
        check(Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS), "expected regular input");
        try (var stream = Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS)) {
            byte[] bytes = stream.readNBytes(limit + 1);
            check(bytes.length <= limit, "input exceeds bound");
            return bytes;
        }
    }

    static String hash(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }

    static void check(boolean condition, String message) throws IOException {
        if (!condition) throw new IOException(message);
    }
}
