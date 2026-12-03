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
 * O que o resto do mod fica sabendo sobre a luta de um jogador: cada habilidade lançada, cada reação elemental disparada (o
 * motor de missões conta as duas) e o número que cada golpe tirou do alvo, que volta só para quem golpeou para ser
 * desenhado flutuando sobre o inimigo. Os ouvintes rodam na thread do servidor, no tick em que a coisa aconteceu.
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

    /** A família de cor de um número: o elemento da habilidade, senão o estado que ela deixa, senão aço simples ou luz arcana. */
    public static int element(String effect){
        switch(AbilityMath.element(effect)){
            case "earth":return DamageNumberPayload.EARTH;case "fire":return DamageNumberPayload.FIRE;case "water":return DamageNumberPayload.WATER;
            case "air":return DamageNumberPayload.AIR;case "ice":return DamageNumberPayload.ICE;case "void":return DamageNumberPayload.VOID;case "storm":return DamageNumberPayload.STORM;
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
    static void damage(ServerPlayerEntity p,LivingEntity e,float amount,String effect,boolean crit,ComboRules.Reaction reaction){
        if(amount<.05F||!ServerPlayNetworking.canSend(p,DamageNumberPayload.ID))return;
        int flags=element(effect)|(crit?DamageNumberPayload.CRIT:0)|(reaction!=null?DamageNumberPayload.REACTION:0);
        ServerPlayNetworking.send(p,new DamageNumberPayload(e.getId(),amount,flags,reaction==null?0:reaction.kind().ordinal()+1));
    }
    /** Um golpe de arma simples (espada, flecha, punho): branco. */
    static void weapon(ServerPlayerEntity p,LivingEntity e,float amount){send(p,e,amount,DamageNumberPayload.PHYSICAL);}
    /** Cura que o jogador deu a alguém (mostrada em verde sobre quem foi curado). */
    public static void healed(ServerPlayerEntity p,LivingEntity e,float amount){send(p,e,amount,DamageNumberPayload.HEAL);}
    private static void send(ServerPlayerEntity p,LivingEntity e,float amount,int flags){
        if(amount<.05F||!ServerPlayNetworking.canSend(p,DamageNumberPayload.ID))return;
        ServerPlayNetworking.send(p,new DamageNumberPayload(e.getId(),amount,flags));
    }
    private CombatFeed(){}
}
