package com.aetheria.client.debug;

import com.aetheria.Aetheria;
import com.aetheria.client.BestiaryScreen;
import com.aetheria.client.ClientCharacter;
import net.minecraft.client.MinecraftClient;
import net.minecraft.world.GameMode;

/** Regressão só de leitura: uma flag antiga de smoke test sozinha não pode disparar scripts administrativos. */
public final class IsolationCheck {
    private int ticks;
    public void tick(MinecraftClient client){
        if(client.player==null)return;
        if(++ticks<120)return;
        if(!Boolean.getBoolean("aetheria.worldSmokeTest")||Boolean.getBoolean("aetheria.isolatedQa"))throw new IllegalStateException("Invalid isolation-check launch");
        if(client.interactionManager.getCurrentGameMode()!=GameMode.SURVIVAL||ClientCharacter.chosen()||client.currentScreen instanceof BestiaryScreen)
            throw new IllegalStateException("Old smoke flag altered ordinary survival");
        Aetheria.LOGGER.info("[IsolationQA] staleWorldSmokeFlagIgnored=PASS normalSurvival=PASS noAutomatedBestiary=PASS");
        client.scheduleStop();
    }
}
