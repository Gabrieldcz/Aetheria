package com.aetheria.client.debug;
import net.minecraft.client.MinecraftClient;
/** Requests actual client respawns; never repairs attributes. */
public final class RespawnSmokeTest {
    private int tick, deaths, wait; private boolean dying;
    public void tick(MinecraftClient c) {
        if(c.player==null||c.world==null)return;
        if(!c.runDirectory.getName().startsWith("run-boss-"))throw new IllegalStateException("Dedicated disposable profile required");
        c.setScreen(null);tick++;
        if(tick==30)c.getNetworkHandler().sendChatCommand("respawnqa setup");
        if(!c.player.isAlive()){dying=true;c.player.requestRespawn();wait=0;return;}
        if(dying){if(++wait<40)return;dying=false;deaths++;c.getNetworkHandler().sendChatCommand("respawnqa snapshot after-"+deaths);tick=60;}
        if(tick==100&&deaths<3)c.getNetworkHandler().sendChatCommand("respawnqa death "+deaths);
        if(deaths==3&&tick>100)c.scheduleStop();
        if(tick>1600){com.aetheria.Aetheria.LOGGER.error("[RespawnQA] TIMEOUT death={}",deaths);c.scheduleStop();}
    }
}
