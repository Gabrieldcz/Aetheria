package com.aetheria.arsenal;

import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.minecraft.world.GameRules;

/** Salvo por mundo e com autoridade no servidor. Habilidades ofensivas atingem outros jogadores quando o servidor tem PvP ativo
 *  (um nome de regra novo, para que mundos salvos com o antigo opt-in "aetheriaAbilityFriendlyFire"=false recebam o novo padrão). */
public final class ArsenalGameRules {
    public static final GameRules.Key<GameRules.BooleanRule> FRIENDLY_FIRE=GameRuleRegistry.register("aetheriaAbilityPvp",GameRules.Category.PLAYER,GameRuleFactory.createBooleanRule(true));
    public static void init() { com.aetheria.util.AbilityTargets.init(); }
    private ArsenalGameRules() { }
}
