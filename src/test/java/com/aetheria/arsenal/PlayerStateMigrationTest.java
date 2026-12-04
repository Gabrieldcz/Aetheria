package com.aetheria.arsenal;

import com.aetheria.stats.PlayerStats;
import com.aetheria.resources.PlayerResources;
import com.aetheria.quests.PlayerQuestData;
import com.aetheria.skills.PlayerSkillData;
import com.google.gson.*;
import com.mojang.serialization.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Registros legados da 0.8/0.9 não têm o campo de schema: adicioná-lo nunca pode zerar progresso algum. */
final class PlayerStateMigrationTest {
    private static <T>T legacy(Codec<T> codec,String json){return codec.parse(JsonOps.INSTANCE,JsonParser.parseString(json)).getOrThrow();}
    private static <T>void savedVersionPreserves(Codec<T> codec,T value){var saved=codec.encodeStart(JsonOps.INSTANCE,value).getOrThrow();assertEquals(1,saved.getAsJsonObject().get("schema_version").getAsInt());assertEquals(value,codec.parse(JsonOps.INSTANCE,saved).getOrThrow());}
    @Test void allocatedStatsXpAndUnspentPointsSurviveLegacyRead(){var s=legacy(PlayerStats.CODEC,"{\"strength\":17,\"vitality\":12,\"dexterity\":9,\"arcane\":24,\"luck\":6,\"level\":14,\"xp\":4200,\"stat_points\":8,\"skill_points\":11}");assertEquals(24,s.arcane());assertEquals(4200,s.xp());assertEquals(8,s.statPoints());assertEquals(11,s.skillPoints());savedVersionPreserves(PlayerStats.CODEC,s);}
    @Test void claimedRewardsAndPartialObjectivesSurviveLegacyRead(){var s=legacy(PlayerQuestData.CODEC,"{\"active\":[\"forest_trial\"],\"claimed\":[\"first_echo\"],\"progress\":{\"forest_trial#0\":7,\"__material_forest_trial#0\":1}}");assertTrue(s.isClaimed("first_echo"));assertEquals(7,s.progress("forest_trial",0));assertTrue(s.materialDelivered("forest_trial"));savedVersionPreserves(PlayerQuestData.CODEC,s);}
    @Test void LearnedSkillsNodesTogglesAndCooldownsSurviveLegacyRead(){var s=legacy(PlayerSkillData.CODEC,"{\"skill_points\":7,\"learned\":[\"arcane_bolt\"],\"toggles\":[\"iron_skin\"],\"cooldowns\":{\"arcane_bolt\":12345},\"nodes\":[\"mage_origin\",\"mage_focus\"]}");assertTrue(s.isLearned("arcane_bolt"));assertTrue(s.isToggled("iron_skin"));assertEquals(12345,s.cooldownEnd("arcane_bolt"));assertTrue(s.isNodeUnlocked("mage_focus"));savedVersionPreserves(PlayerSkillData.CODEC,s.withCooldown("arsenal:staff",14000));}
    @Test void CurrentResourcesAndRecoveryClockSurviveLegacyRead(){var s=legacy(PlayerResources.CODEC,"{\"vigor\":31.5,\"mana\":17.25,\"last_use_tick\":9000}");assertEquals(31.5,s.vigor());assertEquals(17.25,s.mana());assertEquals(9000,s.lastUseTick());savedVersionPreserves(PlayerResources.CODEC,s);}
}
