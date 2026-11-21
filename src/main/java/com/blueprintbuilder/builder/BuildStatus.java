package com.blueprintbuilder.builder;

import net.minecraft.network.chat.Component;

public enum BuildStatus {
    /** Nothing started yet (or the position changed). */
    IDLE,
    BUILDING,
    /** Paused by the player. */
    PAUSED,
    /** Waiting for materials; retries every second and resumes by itself. */
    MISSING_MATERIALS,
    /** Something is in the way; the player clears it and presses Start again. */
    BLOCKED,
    /** A claim/protection mod refused the placement. */
    NO_PERMISSION,
    /** Part of the build area is not loaded; retries every second. */
    NOT_LOADED,
    DONE;

    /** While the build is running (or waiting to continue by itself) the position can't be changed. */
    public boolean isRunning() {
        return this == BUILDING || this == MISSING_MATERIALS || this == NOT_LOADED;
    }

    public Component label() {
        return Component.translatable("status.blueprintbuilder." + name().toLowerCase(java.util.Locale.ROOT));
    }

    public static BuildStatus byOrdinal(int ordinal) {
        BuildStatus[] values = values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : IDLE;
    }
}
