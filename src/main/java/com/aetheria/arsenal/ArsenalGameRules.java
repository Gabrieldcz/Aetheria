package com.aetheria.arsenal;

import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.minecraft.world.GameRules;

/** Saved per world and authoritative on the server. Offensive abilities reach other players when the server has PvP on
 *  (a new rule name, so worlds saved with the old opt-in "aetheriaAbilityFriendlyFire"=false get the new default). */
public final class ArsenalGameRules {
    public static final GameRules.Key<GameRules.BooleanRule> FRIENDLY_FIRE=GameRuleRegistry.register("aetheriaAbilityPvp",GameRules.Category.PLAYER,GameRuleFactory.createBooleanRule(true));
    public static void init() { com.aetheria.util.AbilityTargets.init(); }
    private ArsenalGameRules() { }
}
