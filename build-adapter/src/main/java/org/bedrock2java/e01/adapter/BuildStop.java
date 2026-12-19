package org.bedrock2java.e01.adapter;

import java.io.IOException;

/** Closed operational outcomes. Messages never contain paths, environment, URLs, or child output. */
final class BuildStop extends IOException {
    final String code;
    final String remedy;

    BuildStop(String code, String reason, String remedy) {
        super(reason);
        this.code = code;
        this.remedy = remedy;
    }

    static BuildStop host() {
        return new BuildStop("HOST-001", "Required private Linux build containment is unavailable.",
                "Use an authorized Linux host with working user, PID, mount and network namespaces.");
    }

    static BuildStop cache() {
        return new BuildStop("CACHE-001", "The verified offline build cache is missing or invalid.",
                "Use a dedicated private cache with the pinned distribution and an independently approved seed.");
    }

    static BuildStop limit() {
        return new BuildStop("LIMIT-001", "The isolated build exceeded a resource budget.",
                "Inspect the trusted project and resource budget on an authorized host.");
    }

    static BuildStop build() {
        return new BuildStop("BUILD-001", "The pinned isolated build did not produce its expected output.",
                "Verify the pinned target, reviewed dependency seed and isolated build configuration.");
    }
}
