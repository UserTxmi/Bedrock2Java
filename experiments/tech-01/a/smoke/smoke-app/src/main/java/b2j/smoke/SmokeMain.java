package b2j.smoke;

import java.io.IOException;

/** Exercise descriptor/Jackson through the installed application, not through a fixture-specific converter. */
public final class SmokeMain {
    private SmokeMain() {}

    static String describe(String json) throws IOException {
        return "Bedrock2Java smoke: " + SmokeDescriptor.parse(json).name();
    }

    public static void main(String[] args) throws IOException {
        System.out.println(describe("""
                {"schema": 1, "name": "sample"}
                """));
    }
}
