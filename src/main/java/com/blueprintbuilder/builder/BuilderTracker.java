package com.blueprintbuilder.builder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/** Client-side list of loaded builders, so the outline renderer doesn't have to scan the world. */
public final class BuilderTracker {
    private static final Set<BuilderBlockEntity> CLIENT_BUILDERS = Collections.newSetFromMap(new WeakHashMap<>());

    private BuilderTracker() {
    }

    static void add(BuilderBlockEntity builder) {
        CLIENT_BUILDERS.add(builder);
    }

    static void remove(BuilderBlockEntity builder) {
        CLIENT_BUILDERS.remove(builder);
    }

    public static List<BuilderBlockEntity> snapshot() {
        return new ArrayList<>(CLIENT_BUILDERS);
    }

    public static void clear() {
        CLIENT_BUILDERS.clear();
    }
}
