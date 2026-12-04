package com.aetheria.character;

import com.aetheria.network.DamageNumberPayload;
import com.aetheria.util.AbilityMath;
import com.aetheria.util.CastMotion;
import com.aetheria.util.ComboRules;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * What the rest of the mod hears about a player's fighting: every ability cast, every elemental reaction set off (the
 * quest engine counts both), and the number each blow took off its target, which goes back to the striker alone to be
 * drawn floating over the enemy. Listeners run on the server thread, in the tick the thing happened.
 */
public final class CombatFeed {
    public interface CastListener { void cast(ServerPlayerEntity player,CharacterCatalog.Ability ability); }
    public interface ReactionListener { void reaction(ServerPlayerEntity player,ComboRules.Reaction reaction); }
    private static final List<CastListener> CASTS=new CopyOnWriteArrayList<>();
    private static final List<ReactionListener> REACTIONS=new CopyOnWriteArrayList<>();
    public static void onCast(CastListener listener){CASTS.add(listener);}
    public static void onReaction(ReactionListener listener){REACTIONS.add(listener);}
    static void cast(ServerPlayerEntity p,CharacterCatalog.Ability a){for(var l:CASTS)l.cast(p,a);}
    static void reaction(ServerPlayerEntity p,ComboRules.Reaction r){for(var l:REACTIONS)l.reaction(p,r);}

    /** The colour family of a number: the ability's element, else the state it leaves, else plain steel or arcane light. */
    public static int element(String effect){
        switch(AbilityMath.element(effect)){
            case "earth":return DamageNumberPayload.EARTH;case "fire":return DamageNumberPayload.FIRE;case "water":return DamageNumberPayload.WATER;
            case "air":return DamageNumberPayload.AIR;case "ice":return DamageNumberPayload.ICE;case "void":return DamageNumberPayload.VOID;
            default:break;
        }
        var state=ComboRules.applies(effect);
        if(state==ComboRules.State.SHOCK)return DamageNumberPayload.STORM;
        if(state==ComboRules.State.BURN)return DamageNumberPayload.FIRE;
        if(state==ComboRules.State.CHILL)return DamageNumberPayload.ICE;
        if(effect.startsWith("poison")||effect.startsWith("thorn")||effect.equals("roots")||effect.equals("acidflask"))return DamageNumberPayload.NATURE;
        var style=CastMotion.style(effect);
        return style==CastMotion.Style.SLASH||style==CastMotion.Style.HEAVY||style==CastMotion.Style.MARTIAL||style==CastMotion.Style.BOW?DamageNumberPayload.PHYSICAL:DamageNumberPayload.ARCANE;
    }
    static void damage(ServerPlayerEntity p,LivingEntity e,float amount,String effect,boolean crit,boolean reacted){
        send(p,e,amount,element(effect)|(crit?DamageNumberPayload.CRIT:0)|(reacted?DamageNumberPayload.REACTION:0));
    }
    /** A plain weapon blow (sword, arrow, fist): white. */
    static void weapon(ServerPlayerEntity p,LivingEntity e,float amount){send(p,e,amount,DamageNumberPayload.PHYSICAL);}
    /** Healing the player gave to someone (shown green over whoever was healed). */
    public static void healed(ServerPlayerEntity p,LivingEntity e,float amount){send(p,e,amount,DamageNumberPayload.HEAL);}
    private static void send(ServerPlayerEntity p,LivingEntity e,float amount,int flags){
        if(amount<.05F||!ServerPlayNetworking.canSend(p,DamageNumberPayload.ID))return;
        ServerPlayNetworking.send(p,new DamageNumberPayload(e.getId(),amount,flags));
    }
    private CombatFeed(){}
}
