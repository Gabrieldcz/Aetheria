package com.aetheria.util;

import net.fabricmc.loader.api.FabricLoader;

/** Perfis de QA precisam de um opt-in separado; uma flag antiga de smoke test não pode alterar o jogo comum. */
public final class DevelopmentChecks {
    public static boolean enabled(String flag) {
        return FabricLoader.getInstance().isDevelopmentEnvironment()
                && Boolean.getBoolean("aetheria.isolatedQa") && Boolean.getBoolean(flag);
    }
    private DevelopmentChecks() { }
}
