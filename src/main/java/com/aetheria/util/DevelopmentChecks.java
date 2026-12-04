package com.aetheria.util;

import net.fabricmc.loader.api.FabricLoader;

/** QA profiles need a separate opt-in; a stale smoke-test flag cannot alter ordinary play. */
public final class DevelopmentChecks {
    public static boolean enabled(String flag) {
        return FabricLoader.getInstance().isDevelopmentEnvironment()
                && Boolean.getBoolean("aetheria.isolatedQa") && Boolean.getBoolean(flag);
    }
    private DevelopmentChecks() { }
}
