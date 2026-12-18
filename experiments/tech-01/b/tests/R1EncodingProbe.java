package dev.bedrock2java.tech01b;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.bedrock2java.tech01.b.domain.ItemPipeline.PayloadItem;
import org.bedrock2java.tech01.b.domain.ItemPipeline.Plan;

/** Isolate the publication boundary: synthetic Plans intentionally bypass the (tighter) domain name limit. */
public final class R1EncodingProbe {
    private static Plan plan(String name) {
        var item = new PayloadItem(1, "x:id", name, 16, "icon.png", "a".repeat(64));
        return new Plan(item, new byte[]{1, 2, 3}); // not a CLI/PNG acceptance probe
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        String prefix = "é".repeat(3_000); // UTF-8 bytes, not UTF-16 char count
        int padding = 8192 - JsonPolicy.write(plan(prefix).item()).length;
        require(padding > 0, "wrong test budget");
        var atLimit = plan(prefix + "z".repeat(padding));
        var tooLarge = plan(atLimit.item().name() + "z");
        require(JsonPolicy.write(tooLarge.item()).length == 8193, "wrong oversized test vector");
        Path valid = root.resolve("valid");
        PayloadWriter.publish(atLimit, valid);
        var before = Files.readAllBytes(valid.resolve("item.json"));
        require(before.length == 8192 && new String(before, StandardCharsets.UTF_8).contains(prefix),
                "8192-byte publication did not preserve the multibyte name");
        var icon = Files.readAllBytes(valid.resolve("icon.png"));
        for (Path destination : new Path[]{root.resolve("new"), valid}) {
            try {
                PayloadWriter.publish(tooLarge, destination);
                throw new AssertionError("8193-byte publication accepted");
            } catch (Failure expected) {
                require("LIMIT-001".equals(expected.code), "wrong publication diagnostic " + expected.code);
            }
        }
        try (var entries = Files.list(root)) {
            require(entries.map(p -> p.getFileName().toString()).collect(Collectors.toSet()).equals(Set.of("valid")),
                    "oversized publication left residue");
        }
        require(Arrays.equals(before, Files.readAllBytes(valid.resolve("item.json")))
                && Arrays.equals(icon, Files.readAllBytes(valid.resolve("icon.png"))), "changed earlier payload");
        System.out.println("8192 bytes accepted; 8193 bytes refused with LIMIT-001; valid output unchanged");
    }
}
