package com.blueprintbuilder;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Server config: per world in {@code <world>/serverconfig/blueprintbuilder-server.toml}, synced to clients.
 * Put a copy in the instance's {@code defaultconfigs/} folder to set pack-wide defaults for new worlds.
 */
public final class ServerConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue MAX_BLUEPRINT_SIZE;
    public static final ForgeConfigSpec.IntValue MAX_THICKNESS;
    public static final ForgeConfigSpec.IntValue TICKS_PER_BLOCK;
    public static final ForgeConfigSpec.IntValue MAX_BUILD_DISTANCE;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        MAX_BLUEPRINT_SIZE = b.comment("Maximum size (in blocks) of a wand selection along each axis.")
                .defineInRange("maxBlueprintSize", 64, 2, 256);
        MAX_THICKNESS = b.comment("Maximum wall / floor / ceiling thickness that can be set in the wand UI.")
                .defineInRange("maxThickness", 8, 1, 64);
        TICKS_PER_BLOCK = b.comment("Ticks between two placed blocks (20 ticks = 1 second). 2 = 10 blocks per second.")
                .defineInRange("ticksPerBlock", 2, 1, 200);
        MAX_BUILD_DISTANCE = b.comment("Maximum distance between the builder and the nearest edge of the blueprint.")
                .defineInRange("maxBuildDistance", 32, 1, 256);
        SPEC = b.build();
    }

    private ServerConfig() {
    }

    /** Config values are only available once a world is loaded; fall back to the defaults before that. */
    public static int get(ForgeConfigSpec.IntValue value) {
        return SPEC.isLoaded() ? value.get() : value.getDefault();
    }
}
