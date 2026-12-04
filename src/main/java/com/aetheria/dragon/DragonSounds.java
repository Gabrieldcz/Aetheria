package com.aetheria.dragon;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import java.util.HashMap;
import java.util.Map;

/** creature.dragon.ambient/hurt/death, renderizados por tools/generate_creature_voices.py (família colossus-drake). */
public final class DragonSounds {
    private static final Map<String,SoundEvent> EVENTS=new HashMap<>();
    static void register(){for(String k:new String[]{"ambient","hurt","death"}){var id=Identifier.of("aetheria","creature.dragon."+k);EVENTS.put(k,Registry.register(Registries.SOUND_EVENT,id,SoundEvent.of(id)));}}
    public static SoundEvent event(String kind){return EVENTS.get(kind);}
    private DragonSounds(){}
}
