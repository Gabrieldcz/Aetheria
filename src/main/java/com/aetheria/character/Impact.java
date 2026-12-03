package com.aetheria.character;

import com.aetheria.util.AbilityMath;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * What a blow of any of the 147 abilities is made of when it lands, in layers: the sound of what it is made of, at the
 * body it struck (never at the caster, never before it lands); a heavy thud under it when the blow is heavy; a short
 * shake of the ground for the heaviest; and the hit-stop, the beat the caster's picture holds still (client option
 * "Pausa de impacto", off with "movimento reduzido"). The weight is the ability's own ({@code Ability.weight} in the catalog).
 *
 * <p>A <b>pulse</b> (a tick of a field or zone that is already there: a storm, thorns, a song) is no new blow: it plays
 * its own pulse sound where it is and gets no hit-stop. A blow on several bodies at once sounds once.</p>
 */
final class Impact {
    /** Set by the engines while a lasting field or zone pulses (server thread only). */
    static boolean pulsing;
    private static final Map<UUID,Long> STOPPED=new HashMap<>(),SOUNDED=new HashMap<>();
    /** Ticks between two hit-stops of one player: a volley or a sweep through a crowd holds once. */
    static final int STOP_REST=8;

    /** Called by {@link ClassCombat#hit} once damage has really landed on {@code e}. */
    static void landed(ServerPlayerEntity p,LivingEntity e,CharacterCatalog.Ability a,float damage){
        if(pulsing||damage<=0)return;
        var w=p.getServerWorld();long now=w.getTime();String effect=a.effect();
        int weight=a.weight();
        int ticks=AbilityMath.hitStopTicks(weight);
        if(ticks>0&&now>=STOPPED.getOrDefault(p.getUuid(),0L)){STOPPED.put(p.getUuid(),now+STOP_REST);com.aetheria.network.HitStopPayload.send(p,ticks);}
        // The elemental engine times its own sounds with its mechanics (a geyser bursts, a tomb closes): only the weight is added here.
        boolean own=AbilityMath.ownsHitSound(effect);
        if(SOUNDED.getOrDefault(p.getUuid(),-1L)==now)return;
        SOUNDED.put(p.getUuid(),now);
        var at=e.getBoundingBox().getCenter();
        if(!own)com.aetheria.registry.ModSounds.play(w,at,ClassCombat.impactSound(effect),SoundCategory.PLAYERS,.85F,1);
        if(weight>=AbilityMath.HEAVY){
            com.aetheria.registry.ModSounds.play(w,at,"strike_thud",SoundCategory.PLAYERS,.55F,.8F);
            if(!own&&AbilityMath.shake(effect)==0)AbilityFx.shake(w,at,10,5,.22F);
        }
    }
    static void forget(UUID id){STOPPED.remove(id);SOUNDED.remove(id);}
    static void clear(){STOPPED.clear();SOUNDED.clear();pulsing=false;}
    private Impact(){}
}
