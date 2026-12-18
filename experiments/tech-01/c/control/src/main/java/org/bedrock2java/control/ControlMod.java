package org.bedrock2java.control;

import net.fabricmc.api.ModInitializer;

/** A control entrypoint: proves compilation and packaging, not content registration. */
public final class ControlMod implements ModInitializer {
    @Override
    public void onInitialize() {
        // No game startup, mixins, client hooks or server acceptance are required to build.
    }
}
