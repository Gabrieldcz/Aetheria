package com.aetheria.registry;

import com.aetheria.util.CastMotion;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Os efeitos sonoros próprios das habilidades de Aetheria (tools/generate_sfx.py os sintetiza, três variantes cada). Toda habilidade
 * de classe, habilidade de criatura e padrão de chefe corresponde a um destes nomes; o servidor os toca para que todos
 * por perto ouçam o uso onde ele acontece.
 */
public final class ModSounds {
    public static final List<String> NAMES=List.of(
        "cast_slash","cast_heavy","cast_bow","cast_bolt","cast_ritual","cast_guard","cast_restore","cast_summon","cast_mobility","cast_martial",
        "hit_blade","hit_heavy","hit_martial","arrow_hit","fire_burst","frost_shatter","poison_hiss","holy_chime","shadow_drain",
        "thorn_crack","spark_zap","arcane_ping","heal_sparkle","ward_hum","blink","summon_appear","stone_skin","mist_veil","power_up",
        "echo_strike","wind_gust","whale_song","amb_owl","amb_frog","amb_ember","amb_creak","earth_quake","water_splash","creature_lunge","creature_charge","boss_phase","boss_beam","boss_arena","boss_blink",
        "boss_charge_astral","boss_charge_cinder","boss_charge_tide","boss_charge_root","boss_charge_void",
        "boss_impact_astral","boss_impact_cinder","boss_impact_tide","boss_impact_root","boss_impact_void","voice_blip",
        "boss_roar","creature_roar","sonic_wave","arena_rise","cave_omen","ominous_wake","portal_rise",
        "cue_meteor","cue_beam","cue_wave","cue_mirror","cue_gust","cue_summon","cue_curse",
        "weapon_fire","weapon_frost","weapon_nature","weapon_light","weapon_shadow","weapon_storm","weapon_tide",
        "breath_frost","breath_fire","breath_bone","breath_bog","breath_storm","breath_tide","breath_crystal","breath_shadow","breath_verdant","breath_sand",
        "bell_toll","chain_rattle","stun_crash","ward_break","shadow_step","abyss_pulse","pressure_groan","abyss_ambient",
        // As classes elementais, as reações elementais e a esquiva (madrugada de 25/11/2026).
        "rock_rip","rock_impact","earth_wall","earth_fissure","basalt_plate","flame_torrent","magma_erupt","ember_dash","solar_fall",
        "water_whip","wave_crash","geyser_burst","tide_surf","tide_heal","maelstrom","wind_slice","air_deflect","tornado_howl","vacuum_pop",
        "ice_spike","ice_tomb","void_rift","void_echo","react_steam","react_mud","react_swirl","react_collapse","dodge_whoosh",
        // The blows of the creatures (Renascimento, F3): the snarl as a blow starts, the air as it is thrown, what it does when it lands.
        "strike_snarl_small","strike_snarl_medium","strike_snarl_large","strike_swing","strike_bite","strike_claw","strike_thud","strike_sting","step_heavy",
        // O chamado de cada campeão elemental: quando desperta e antes de cada um de seus golpes característicos (tools/generate_champion_voices.py).
        "champion_earth","champion_fire","champion_water","champion_air");
    /** Índice de elemento do chefe (RealmBossEntity.element()) para o sufixo do som. */
    public static final List<String> ELEMENTS=List.of("astral","cinder","tide","root","void");
    /** Canções curtas e originais de ocarina para momentos do jogo (renderizadas por tools/generate_boss_music.py). */
    public static final List<String> SONGS=List.of("quest","trial","puzzle","heart","treasure");
    /** F15: the biomes' ambient loops (tools/generate_ambient_loops.py), played by the biome's ambient_sound. */
    public static final List<String> LOOPS=List.of("wind","marsh","embers","forest");
    private static final Map<String,SoundEvent> EVENTS=new HashMap<>();
    /** Mobs fora do catálogo de ecologia com vozes sintetizadas próprias (tools/generate_creature_voices.py). */
    public static final List<String> CREATURES=List.of("crystal_deer","root_stalker","root_warden","songbird","echo_guide","leviathan","guardian","tide_warden","root_herald","void_echo","herobrine","traveler","minotaur","naja","bellringer",
        "dragon_frost","dragon_fire","dragon_bone","dragon_bog","dragon_storm","dragon_tide","dragon_crystal","dragon_shadow","dragon_verdant","dragon_sand",
        "citizen_man","citizen_woman","guard","story_npc","echo_familiar","grove_companion","abyss");

    public static void init(){
        for(String name:NAMES){var id=Identifier.of("aetheria","sfx."+name);EVENTS.put(name,Registry.register(Registries.SOUND_EVENT,id,SoundEvent.of(id)));}
        for(String mob:CREATURES)for(String kind:List.of("ambient","hurt","death")){var id=Identifier.of("aetheria","creature."+mob+"."+kind);EVENTS.put("creature."+mob+"."+kind,Registry.register(Registries.SOUND_EVENT,id,SoundEvent.of(id)));}
        for(String name:SONGS){var id=Identifier.of("aetheria","song."+name);EVENTS.put("song."+name,Registry.register(Registries.SOUND_EVENT,id,SoundEvent.of(id)));}
        for(String name:LOOPS){var id=Identifier.of("aetheria","amb_loop."+name);EVENTS.put("amb_loop."+name,Registry.register(Registries.SOUND_EVENT,id,SoundEvent.of(id)));}
    }

    /** Toca uma das canções de ocarina só para este jogador, no canal de música. */
    public static void song(net.minecraft.server.network.ServerPlayerEntity player,String name){
        var event=EVENTS.get("song."+name);
        if(event!=null)player.playSoundToPlayer(event,SoundCategory.MUSIC,1,1);
    }

    public static SoundEvent get(String name){return EVENTS.get(name);}
    /** O primeiro destes nomes que for um efeito registrado: um som mais novo recai sobre um mais antigo da sua família. */
    public static String first(String... names){for(String name:names)if(EVENTS.containsKey(name)||NAMES.contains(name))return name;return names[names.length-1];}
    /** kind: ambient, hurt ou death. */
    public static SoundEvent creature(String mob,String kind){return EVENTS.get("creature."+mob+"."+kind);}

    /** Isolated QA only (the aim sweep): told of every sound the server plays, to prove none of a blow's comes early. */
    public static java.util.function.BiConsumer<String,Vec3d> qaListener;
    /** Isolated QA only: told the pitch each sound is asked for, to prove a song's waves and a note's bounces rise. */
    public static java.util.function.BiConsumer<String,Float> qaPitchListener;
    public static void play(ServerWorld w,Vec3d at,String name,SoundCategory category,float volume,float pitch){
        if(qaListener!=null)qaListener.accept(name,at);
        if(qaPitchListener!=null)qaPitchListener.accept(name,pitch);
        var event=EVENTS.get(name);
        if(event!=null)w.playSound(null,at.x,at.y,at.z,event,category,volume,pitch*(.96F+w.random.nextFloat()*.08F));
    }

    /** O som de preparação de uma habilidade de classe, pela sua coreografia. */
    public static String cast(String effect){
        // A shock wave of brute force (the Titan's Tremor, the palm's wave) winds up heavy, not as a rite (F2).
        if(effect.equals("wave"))return "cast_heavy";
        // Haste starts on the arcane tick its end answers lower, not on the heals' restoring chime (F2).
        if(effect.equals("haste"))return "arcane_ping";
        return switch(CastMotion.style(effect)){
            case SLASH->"cast_slash";case HEAVY->"cast_heavy";case BOW->"cast_bow";case BOLT->"cast_bolt";case RITUAL->"cast_ritual";
            case GUARD->"cast_guard";case RESTORE->"cast_restore";case SUMMON->"cast_summon";case MOBILITY->"cast_mobility";case MARTIAL->"cast_martial";
        };
    }

    /** The sound a class ability's blow makes where it lands: the classes' own sounds first, then what it is made of. */
    public static String blow(String effect){
        return switch(effect){
            case "stormbolt","thunder","tempest","stormdash","balllightning","staticfield","cyclone" -> "spark_zap";
            case "notebolt","echonote","anthem","ballad","lullaby","crescendo" -> "holy_chime";
            case "dissonance" -> "sonic_wave";
            case "chronobolt","stasis","haste","recast" -> "arcane_ping";
            case "rewind","paradox" -> "blink";
            case "delayedblast","bigbomb" -> "fire_burst";
            case "flask","firepool" -> "fire_burst";
            case "acidflask" -> "poison_hiss";
            case "frostflask" -> "frost_shatter";
            case "elixir" -> "heal_sparkle";
            // A catalyst is a reaction, not a cure: the hiss of something brewing over (F2).
            case "catalyst" -> first("react_steam","poison_hiss");
            case "impale","whirl" -> "hit_blade";
            case "jumpslam","skydive" -> "earth_quake";
            case "harpoon" -> "chain_rattle";
            case "spearrain" -> "arrow_hit";
            case "updraft" -> "wind_gust";
            case "shadowecho" -> first("void_rift","shadow_step");
            default -> impact(effect);
        };
    }
    /** O som de uma habilidade de classe acertando (ou da sua zona pulsando), pelo material de que é feita. */
    public static String impact(String effect){
        return switch(effect){
            case "strike","sweep","execute"->"hit_blade";
            case "smash","meteor"->effect.equals("meteor")?"fire_burst":"hit_heavy";
            case "palm","flurry"->"hit_martial";
            case "arrow","pierce","volley"->"arrow_hit";
            case "firebolt"->"fire_burst";
            case "frostbolt"->"frost_shatter";
            case "poisonbolt","poisoncloud"->"poison_hiss";
            case "holybolt","holywave","smite"->"holy_chime";
            case "drainbolt","drain","curse","mark","curseburst","harvest"->"shadow_drain";
            case "thornbolt","roots","thorns"->"thorn_crack";
            case "sparkbolt","chain","turret"->"spark_zap";
            case "wave"->"earth_quake";
            case "bolt","nova","runeburst","runetrap"->"arcane_ping";
            // A sprung snare bites shut (F2).
            case "trap"->first("strike_bite","hit_blade");
            case "guard","counter","ward","aura"->"ward_hum";
            case "heal","secondwind","meditate"->"heal_sparkle";
            // Runes laid on a blade ring like runes, not like a cure; the wolf's aspect snarls (F2).
            case "enchant"->"arcane_ping";
            case "aspect"->first("strike_snarl_medium","power_up");
            case "rally","fury"->"power_up";
            case "familiar","companion","procession"->"summon_appear";
            case "dash","lunge","leap"->"cast_mobility";
            case "blink"->"blink";
            // As classes elementais; cada som mais novo recai sobre um mais antigo da sua família até ser registrado.
            case "rockthrow","rockprison"->first("rock_impact","stun_crash");
            case "earthwall","pillar"->first("earth_wall","earth_quake");
            case "fissure"->first("earth_fissure","earth_quake");
            case "earthquake"->"earth_quake";
            case "basaltskin"->first("basalt_plate","stone_skin");
            case "emberlance","chaincombust","ashmantle","flametorrent"->"fire_burst";
            case "magmaeruption","supernova"->first("magma_erupt","fire_burst");
            case "firedash"->first("ember_dash","fire_burst");
            case "waterwhip"->first("water_whip","water_splash");
            case "tidalwave"->first("wave_crash","water_splash");
            case "geyser"->first("geyser_burst","water_splash");
            case "tidesurf"->first("tide_surf","water_splash");
            case "restoringtide"->first("tide_heal","heal_sparkle");
            case "maelstrom"->first("maelstrom","water_splash");
            case "glacialprison","frozentomb","crystalarmor"->first("ice_tomb","frost_shatter");
            case "iceshard","icelance","frostspikes"->first("ice_spike","frost_shatter");
            case "blizzard","absolutezero"->"frost_shatter";
            case "windblade","galebarrage"->first("wind_slice","wind_gust");
            case "gustdeflect"->first("air_deflect","wind_gust");
            case "tornado","stormeye"->first("tornado_howl","wind_gust");
            case "vacuum"->first("vacuum_pop","wind_gust");
            case "zephyrstep"->"wind_gust";
            case "riftslash","voidstep","voidrend","silenceveil"->first("void_rift","shadow_step");
            case "gravitywell","shadowecho"->first("void_echo","abyss_pulse");
            case "drainblade"->"shadow_drain";
            default->"arcane_ping";
        };
    }

    /** Habilidades de criaturas (CreatureCatalog) e escolas de projéteis (EchoBoltEntity). */
    public static String creature(String ability){
        return switch(ability){
            case "fire"->"fire_burst";case "frost"->"frost_shatter";case "venom","sting"->"poison_hiss";case "roots"->"thorn_crack";
            case "gust","feathers"->"wind_gust";case "quake"->"earth_quake";case "tide"->"water_splash";case "mist"->"mist_veil";
            case "gaze"->"shadow_drain";case "leap","charge","burrow","ram"->"creature_lunge";case "heal","glow"->"heal_sparkle";
            default->"arcane_ping";
        };
    }

    /** Toca um destes sons a partir de uma entidade, com a mesma leve variação aleatória de tom de {@link #play}. */
    public static void play(net.minecraft.entity.Entity e,String name,SoundCategory category,float volume,float pitch){
        if(e.getWorld() instanceof ServerWorld w)play(w,e.getPos(),name,category,volume,pitch);
    }
    public static String bossCharge(int element){return "boss_charge_"+ELEMENTS.get(Math.floorMod(element,5));}
    public static String bossImpact(int element){return "boss_impact_"+ELEMENTS.get(Math.floorMod(element,5));}

    private ModSounds(){}
}
