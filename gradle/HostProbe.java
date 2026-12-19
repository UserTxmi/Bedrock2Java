import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SecureDirectoryStream;

/** Development capability probe, not a security decision or an input reader. */
class HostProbe {
    public static void main(String[] args) throws Exception {
        Path temp = Files.createTempDirectory("e01-probe");
        try (var directory = Files.newDirectoryStream(temp)) {
            System.out.println("OS=" + System.getProperty("os.name"));
            System.out.println("JDK=" + Runtime.version());
            System.out.println("provider=" + directory.getClass().getName());
            System.out.println("secureDirectoryStream=" + (directory instanceof SecureDirectoryStream<?>));
        } finally {
            Files.delete(temp);
        }
    }
}
