package com.aetheria.client;
import com.aetheria.network.BossMusicPayload;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.*;
import net.minecraft.sound.*;
import net.minecraft.util.Identifier;
import java.util.*;

/** Transição cruzada de dois segundos; nunca grava as preferências de volume do usuário. */
public final class BossMusic {
    private record Encounter(String event,long lastSeen){}
    private static final Map<UUID,Encounter> ACTIVE=new LinkedHashMap<>();
    private static BattleLoop loop;
    private static float gain;
    private static long clock,starts,stops,duckedSamples;
    public static long duckedSamples(){return duckedSamples;}
    public static float mixAmbient(float volume){if(gain>0&&volume>0)duckedSamples++;return volume*ambientGain();}
    public static float ambientGain(){return 1-.92F*gain;}
    public static float gain(){return gain;}
    /** Um chefe de reino está enfrentando este jogador, ou a música dele ainda está sumindo. */
    public static boolean engaged(){return !ACTIVE.isEmpty()||gain>0;}
    private static float appliedGain=-1;
    public static long starts(){return starts;}
    public static long stops(){return stops;}
    public static boolean playing(){return loop!=null&&MinecraftClient.getInstance().getSoundManager().isPlaying(loop);}
    public static void receive(BossMusicPayload p){if(p.active())ACTIVE.put(p.boss(),new Encounter(p.event(),clock));else ACTIVE.remove(p.boss());}
    /** Entrar numa cidade começa o tema de entrada daquela cidade pelo music tracker vanilla, nunca por cima de uma luta de chefe
     *  nem de si mesmo; uma cidade desconhecida cai na valsa compartilhada. */
    public static void cityTheme(MinecraftClient c,String city){
        var entry=net.minecraft.registry.Registries.SOUND_EVENT.getEntry(Identifier.of("aetheria","music.city_"+city));
        if(entry.isEmpty())entry=net.minecraft.registry.Registries.SOUND_EVENT.getEntry(Identifier.of("aetheria","music.city_theme"));
        if(entry.isEmpty()||gain>0||!ACTIVE.isEmpty())return;
        var music=new MusicSound(entry.get(),12000,24000,true);
        if(c.getMusicTracker().isPlayingType(music))return;
        c.getMusicTracker().stop();c.getMusicTracker().play(music);
    }
    public static void reset(){ACTIVE.clear();if(loop!=null)MinecraftClient.getInstance().getSoundManager().stop(loop);loop=null;gain=0;appliedGain=-1;}
    public static void tick(MinecraftClient c){
        if(c.world==null||c.player==null){reset();return;}if(c.isPaused())return;clock++;
        if(!c.player.isAlive())ACTIVE.clear();ACTIVE.entrySet().removeIf(e->clock-e.getValue().lastSeen>60);
        String requested=ACTIVE.isEmpty()?null:ACTIVE.values().iterator().next().event;
        if(requested!=null){var id=Identifier.tryParse(requested);if(id==null||c.getSoundManager().get(id)==null)requested="aetheria:music.boss_battle";}
        // Uma faixa por vez mesmo com dois chefes. Só troca depois de a faixa antiga sumir.
        boolean matching=loop!=null&&requested!=null&&loop.getId().toString().equals(requested);
        if(loop==null&&requested!=null){
            Identifier id=Identifier.tryParse(requested);if(id==null||c.getSoundManager().get(id)==null)id=Identifier.of("aetheria","music.boss_battle");
            loop=new BattleLoop(SoundEvent.of(id));c.getSoundManager().play(loop);starts++;
            com.aetheria.Aetheria.LOGGER.info("[BossMusic] start {}",id);matching=true;
        }
        gain=Math.clamp(gain+(requested!=null&&matching?.025F:-.025F),0,1);
        if(loop!=null){loop.level(Math.max(.001F,gain));if(gain<=0){c.getSoundManager().stop(loop);loop=null;stops++;com.aetheria.Aetheria.LOGGER.info("[BossMusic] fade complete; ambient restored");}}
        // Atualiza os canais ativos usando a preferência de categoria existente e o ganho do mixin.
        // Só quando o abaixamento de volume realmente mudou: ticks parados não mexem mais em todos os canais tocando.
        if(gain!=appliedGain){appliedGain=gain;c.getSoundManager().updateSoundVolume(SoundCategory.MUSIC,c.options.getSoundVolume(SoundCategory.MUSIC));}
    }
    public static final class BattleLoop extends MovingSoundInstance {
        BattleLoop(SoundEvent event){super(event,SoundCategory.MUSIC,SoundInstance.createRandom());repeat=true;repeatDelay=0;relative=true;attenuationType=AttenuationType.NONE;volume=.001F;pitch=1;}
        void level(float value){volume=value;}
        @Override public void tick(){}
        @Override public boolean shouldAlwaysPlay(){return true;}
    }
    private BossMusic(){}
}
