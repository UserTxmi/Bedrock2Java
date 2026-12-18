package dev.bedrock2java.tech01b;

import org.bedrock2java.tech01.b.domain.ItemPipeline.PayloadItem;
import org.bedrock2java.tech01.b.domain.ItemPipeline.Plan;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.SecureDirectoryStream;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributeView;
import java.util.Set;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** Stage both fixed files in a private sibling; a single same-filesystem directory rename commits the pair. */
final class PayloadWriter {
    private static final Path ITEM = Path.of("item.json");
    private static final Path ICON = Path.of("icon.png");
    private static final int MAX_ITEM_JSON_BYTES = 8_192;

    private PayloadWriter() {}

    private static void writable(SecureDirectoryStream<Path> parent, Path name) throws IOException {
        try {
            var attrs = parent.getFileAttributeView(name, BasicFileAttributeView.class, NOFOLLOW_LINKS).readAttributes();
            if (!attrs.isDirectory()) throw new Failure("OUTPUT-001", "", "Payload destination is not a directory");
            try (var dir = parent.newDirectoryStream(name, NOFOLLOW_LINKS)) {
                if (dir.iterator().hasNext()) throw new Failure("OUTPUT-001", "", "Payload directory must be empty");
            }
        } catch (NoSuchFileException absent) {
            // New destinations are allowed. POSIX directory rename cannot replace a nonempty directory or a file.
        }
    }

    private static void write(SecureDirectoryStream<Path> dir, Path name, byte[] contents) throws IOException {
        var options = Set.of(StandardOpenOption.WRITE, StandardOpenOption.CREATE_NEW, NOFOLLOW_LINKS);
        try (var channel = dir.newByteChannel(name, options)) {
            var data = ByteBuffer.wrap(contents);
            while (data.hasRemaining()) channel.write(data);
        }
    }

    private static void removeStage(SecureDirectoryStream<Path> parent, Path stage) throws IOException {
        try (var temp = parent.newDirectoryStream(stage, NOFOLLOW_LINKS)) {
            for (var file : new Path[]{ITEM, ICON}) {
                try { temp.deleteFile(file); }
                catch (NoSuchFileException absent) { /* not created */ }
            }
        }
        parent.deleteDirectory(stage);
    }

    static byte[] encodeItem(PayloadItem item) throws IOException {
        byte[] bytes = JsonPolicy.write(item); // exact UTF-8 bytes passed to write(), not Java character count.
        if (bytes.length > MAX_ITEM_JSON_BYTES) {
            throw new Failure("LIMIT-001", "item.json", "Serialized item.json exceeds the byte budget");
        }
        return bytes;
    }

    private static void commitStage(SecureDirectoryStream<Path> parent, Path stage, Path name) throws IOException {
        try {
            parent.move(stage, parent, name); // SecureDirectoryStream.move has ATOMIC_MOVE semantics.
        } catch (IOException moveFailure) {
            // Another valid converter may have won after writable(). Classify only a confirmed collision.
            try {
                writable(parent, name);
            } catch (Failure occupied) {
                throw occupied;
            } catch (IOException failedRecheck) {
                moveFailure.addSuppressed(failedRecheck);
            }
            throw moveFailure;
        }
    }

    static void publish(Plan plan, Path destination) throws IOException {
        byte[] itemJson = encodeItem(plan.item()); // Reject before creating even a temporary payload directory.
        Path parentPath = destination.getParent();
        if (parentPath == null) throw new Failure("OUTPUT-001", "", "Payload may not be a filesystem root");
        Path name = destination.getFileName();
        try (var parent = InputTree.openAbsoluteDirectory(parentPath)) {
            writable(parent, name);
            Path stage = Files.createTempDirectory(parentPath, ".b2j-").getFileName();
            boolean committed = false;
            try {
                try (var temp = parent.newDirectoryStream(stage, NOFOLLOW_LINKS)) {
                    write(temp, ITEM, itemJson);
                    write(temp, ICON, plan.iconBytes());
                }
                commitStage(parent, stage, name);
                committed = true;
            } finally {
                if (!committed) removeStage(parent, stage);
            }
        }
    }
}
