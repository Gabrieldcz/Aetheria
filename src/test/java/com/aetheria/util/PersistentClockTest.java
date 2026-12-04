package com.aetheria.util;
import com.aetheria.skills.PlayerSkillData;
import com.aetheria.resources.PlayerResources;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
final class PersistentClockTest {
    @Test void skillCooldownRoundTripSurvivesLongRunningWorld(){
        long now=(long)Integer.MAX_VALUE+12_000;
        var original=PlayerSkillData.starting().withCooldown("arcane_bolt",now+80);
        var json=PlayerSkillData.CODEC.encodeStart(JsonOps.INSTANCE,original).getOrThrow();
        var restored=PlayerSkillData.CODEC.parse(JsonOps.INSTANCE,json).getOrThrow();
        assertEquals(80,restored.remainingCooldown("arcane_bolt",now));
        assertEquals(0,restored.remainingCooldown("arcane_bolt",now+81));
    }
    @Test void resourceUseClockRoundTripPreservesLongTicks(){
        long tick=(long)Integer.MAX_VALUE+32_000;
        var original=PlayerResources.FULL.withLastUseTick(tick);
        var json=PlayerResources.CODEC.encodeStart(JsonOps.INSTANCE,original).getOrThrow();
        assertEquals(tick,PlayerResources.CODEC.parse(JsonOps.INSTANCE,json).getOrThrow().lastUseTick());
    }
}
