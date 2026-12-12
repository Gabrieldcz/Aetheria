package com.aetheria.util;

import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.GameRules;

/**
 * Quem as habilidades ofensivas de um jogador (habilidades de classe e usos do arsenal) podem atingir. Monstros, sempre; animais e outras
 * criaturas pacíficas também (gamerule {@code aetheriaAbilitiesHitPassive}, ligada por padrão); qualquer outro jogador de
 * qualquer classe, a menos que os dois compartilhem um clã ({@link com.aetheria.social.Clans}; a gamerule {@code aetheriaAbilityPvp} desliga isso). Nunca os pets domados, montarias, dragões aliados ou
 * companheiros de classe de ninguém, e nunca os moradores (aldeões, comerciantes, NPCs da história, cidadãos, viajantes e os golens que os guardam), a menos que
 * sejam eles os que atacam.
 */
public final class AbilityTargets {
    public static final GameRules.Key<GameRules.BooleanRule> HIT_PASSIVE=GameRuleRegistry.register("aetheriaAbilitiesHitPassive",GameRules.Category.PLAYER,GameRuleFactory.createBooleanRule(true));
    public static void init(){}
    public static boolean valid(ServerPlayerEntity p,LivingEntity e){
        if(e==p||e.getWorld()!=p.getWorld()||!e.isAlive()||e instanceof ArmorStandEntity||e.isInvulnerable())return false;
        if(e instanceof com.aetheria.entity.TrainingDummyEntity)return true;
        // Todo jogador, qualquer que seja a classe: só um clã em comum (/cla) protege um das habilidades do outro.
        if(e instanceof ServerPlayerEntity other)return !other.isCreative()&&!other.isSpectator()&&p.getWorld().getGameRules().getBoolean(com.aetheria.arsenal.ArsenalGameRules.FRIENDLY_FIRE)&&!com.aetheria.social.Clans.allied(p,other);
        if(e.isTeammate(p))return false;
        if(p.getVehicle()==e||e.hasPassenger(p))return false;
        // Pets, montarias domadas, dragões aliados e companheiros de classe de qualquer um são poupados: amigos no co-op ficam com os seus.
        if(e instanceof TameableEntity pet&&pet.getOwnerUuid()!=null)return false;
        if(e instanceof AbstractHorseEntity horse&&horse.isTame())return false;
        if(e instanceof com.aetheria.dragon.ElementalDragonEntity dragon&&dragon.owner()!=null)return false;
        if(e instanceof com.aetheria.character.ClassCompanions.Companion c&&c.getOwnerUuid()!=null)return false;
        var spec=com.aetheria.wildlife.CreatureCatalog.spec(e.getType());
        if(e instanceof HostileEntity||spec!=null&&spec.hostile()||e instanceof MobEntity mob&&mob.getTarget()==p)return true;
        if(e instanceof MerchantEntity||e instanceof GolemEntity||e instanceof com.aetheria.entity.CitizenEntity||e instanceof com.aetheria.entity.TravelerEntity)return false;
        return p.getWorld().getGameRules().getBoolean(HIT_PASSIVE);
    }
    /**
     * A target the caster may strike that is also a foe: a monster, a creature hunting the caster, another player outside
     * the clan, or a training dummy. Peaceful animals, which {@link #valid} lets aimed blows reach (the gamerule), are left
     * out: taunts, weakening shouts, the jumps of a chain and the trigger of a trap say "hostile" and mean it (F2).
     */
    public static boolean hostile(ServerPlayerEntity p,LivingEntity e){
        if(!valid(p,e))return false;
        if(e instanceof com.aetheria.entity.TrainingDummyEntity||e instanceof ServerPlayerEntity)return true;
        var spec=com.aetheria.wildlife.CreatureCatalog.spec(e.getType());
        return e instanceof HostileEntity||spec!=null&&spec.hostile()||e instanceof MobEntity mob&&mob.getTarget()==p;
    }
    private AbilityTargets(){}
}
