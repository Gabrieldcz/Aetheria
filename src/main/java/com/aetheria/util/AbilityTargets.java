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
 * Who a player's offensive abilities (class skills and arsenal casts) may strike. Monsters always; animals and other
 * peaceful creatures too (gamerule {@code aetheriaAbilitiesHitPassive}, on by default); every other player of
 * any class, unless both share a clan ({@link com.aetheria.social.Clans}; gamerule {@code aetheriaAbilityPvp} turns it off). Never anyone's tamed pets, mounts, allied dragons or
 * class companions, and never the townsfolk (villagers, traders, story NPCs, citizens, travellers and the golems that guard them) unless they
 * are the ones attacking.
 */
public final class AbilityTargets {
    public static final GameRules.Key<GameRules.BooleanRule> HIT_PASSIVE=GameRuleRegistry.register("aetheriaAbilitiesHitPassive",GameRules.Category.PLAYER,GameRuleFactory.createBooleanRule(true));
    public static void init(){}
    public static boolean valid(ServerPlayerEntity p,LivingEntity e){
        if(e==p||e.getWorld()!=p.getWorld()||!e.isAlive()||e instanceof ArmorStandEntity||e.isInvulnerable())return false;
        if(e instanceof com.aetheria.entity.TrainingDummyEntity)return true;
        // Every player, whatever the class: only a shared clan (/cla) shelters one from another's abilities.
        if(e instanceof ServerPlayerEntity other)return !other.isCreative()&&!other.isSpectator()&&p.getWorld().getGameRules().getBoolean(com.aetheria.arsenal.ArsenalGameRules.FRIENDLY_FIRE)&&!com.aetheria.social.Clans.allied(p,other);
        if(e.isTeammate(p))return false;
        if(p.getVehicle()==e||e.hasPassenger(p))return false;
        // Anyone's pets, tamed mounts, allied dragons and class companions are spared: co-op friends keep theirs.
        if(e instanceof TameableEntity pet&&pet.getOwnerUuid()!=null)return false;
        if(e instanceof AbstractHorseEntity horse&&horse.isTame())return false;
        if(e instanceof com.aetheria.dragon.ElementalDragonEntity dragon&&dragon.owner()!=null)return false;
        if(e instanceof com.aetheria.character.ClassCompanions.Companion c&&c.getOwnerUuid()!=null)return false;
        var spec=com.aetheria.wildlife.CreatureCatalog.spec(e.getType());
        if(e instanceof HostileEntity||spec!=null&&spec.hostile()||e instanceof MobEntity mob&&mob.getTarget()==p)return true;
        if(e instanceof MerchantEntity||e instanceof GolemEntity||e instanceof com.aetheria.entity.CitizenEntity||e instanceof com.aetheria.entity.TravelerEntity)return false;
        return p.getWorld().getGameRules().getBoolean(HIT_PASSIVE);
    }
    private AbilityTargets(){}
}
