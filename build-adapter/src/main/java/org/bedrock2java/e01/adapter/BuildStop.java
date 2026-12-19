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
                "Use a dedicated private cache and reconnect to provision its bundled verified catalog.");
    }

    static BuildStop download() {
        return new BuildStop("CACHE-001", "An official pinned artifact could not be retrieved and verified.",
                "Check connectivity to the fixed official release sources and retry connected preparation.");
    }

    static BuildStop incompleteCatalog() {
        return new BuildStop("CACHE-001", "Verified bootstrap objects are present, but the Loom closure is incomplete.",
                "Use a release with a reviewed complete runtime catalog and offline cache projection.");
    }

    static BuildStop unqualified() {
        return new BuildStop("CACHE-001", "Verified originals prepared; isolated Loom control is not qualified.",
                "Validate the fixed test-only control on an authorized compatible host before release qualification.");
    }

    static BuildStop limit() {
        return new BuildStop("LIMIT-001", "The isolated build exceeded a resource budget.",
                "Inspect the trusted project and resource budget on an authorized host.");
    }

    static BuildStop build() {
        return new BuildStop("BUILD-001", "The pinned isolated build did not produce its expected output.",
                "Verify the pinned target, reviewed dependency catalog and isolated build configuration.");
    }
}
