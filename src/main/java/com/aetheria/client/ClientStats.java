package com.aetheria.client;

import com.aetheria.network.StatsSyncPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class ClientStats {
    private static StatsSyncPayload latest = new StatsSyncPayload(5, 5, 5, 5, 5, 0, 1, 0);
    private static int revision;
    public static StatsSyncPayload get() { return latest; }
    public static int revision() { return revision; }
    public static void update(StatsSyncPayload data) { latest = data; revision++; }
    public static void reset() { update(new StatsSyncPayload(5, 5, 5, 5, 5, 0, 1, 0)); }
    private ClientStats() { }
}
