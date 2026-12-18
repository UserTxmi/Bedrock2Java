package dev.bedrock2java.tech01b;

import java.io.IOException;

/** Operational/validation problem; details are controlled text, never exception dumps or absolute paths. */
final class Failure extends IOException {
    private static final long serialVersionUID = 1L;
    final String code;
    final String source;

    Failure(String code, String source, String message) {
        super(message);
        this.code = code;
        this.source = source;
    }
}
