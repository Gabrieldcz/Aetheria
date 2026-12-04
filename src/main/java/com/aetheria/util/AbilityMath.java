package com.aetheria.util;

import java.util.*;

/** Shared by combat and ability inspection; no duplicated display-only formulas. */
public final class AbilityMath {
    public static final int BOSS_HEALTH_THRESHOLD=200;
    public record ImpactStatus(String kind,int ticks,int amplifier) { }
    public static ImpactStatus impactStatus(String effect) {
        return switch(effect) {
            case "roots" -> new ImpactStatus("slowness",65,3);
            case "frostbolt","thornbolt","trap","runetrap","thorns","chronobolt" -> new ImpactStatus("slowness",40,1);
            case "stasis","frostflask" -> new ImpactStatus("slowness",25,3);
            case "thunder","harpoon" -> new ImpactStatus("slowness",30,2);
            case "poisonbolt","poisoncloud","acidflask" -> new ImpactStatus("poison",60,0);
            case "smite","smash","holybolt","curse","dissonance" -> new ImpactStatus("weakness",70,0);
            // The elemental classes: a thrown rock staggers, a quake knocks down, ice roots, the void saps strength.
            case "rockthrow","icelance","gravitywell" -> new ImpactStatus("slowness",30,2);
            case "fissure","iceshard","blizzard" -> new ImpactStatus("slowness",40,1);
            case "earthquake","absolutezero" -> new ImpactStatus("slowness",50,3);
            case "frostspikes" -> new ImpactStatus("slowness",30,4);
            case "silenceveil","voidrend" -> new ImpactStatus("weakness",60,0);
            default -> null;
        };
    }
    public static int statusTicks(int base,boolean technique,boolean boss) {
        int ticks=technique?Math.round(base*1.15F):base;
        return boss?Math.min(ticks,35):ticks;
    }
    public static int statusAmplifier(int base,boolean boss) { return boss?0:base; }
    private static final Set<String> PROJECTILES=Set.of("bolt","firebolt","frostbolt","arrow","pierce","volley","poisonbolt","holybolt","drainbolt","thornbolt","sparkbolt",
        "stormbolt","notebolt","chronobolt","harpoon","echonote","emberlance","windblade","iceshard","icelance");
    /** How many targets one shot of this effect may pass through (1 = it stops on the first). Ember lances and ice shards
     *  only pierce what their element already holds (ClassCombat checks the flame or the frost on the target). */
    /**
     * How hard the camera of those nearby jolts when an ability of the older classes lands (0: not at all). Only blows
     * with real weight shake, in proportion to it; a strike that repeats every second shakes far less than one that
     * falls once. The elemental classes time their own tremors and are not listed here.
     */
    public static float shake(String effect){
        if(effect==null||ELEMENTAL.contains(effect))return 0;
        return switch(effect){
            case "meteor" -> .7F;
            case "bigbomb" -> .65F;
            case "skydive" -> .6F;
            case "jumpslam" -> .55F;
            case "nova","runeburst","delayedblast" -> .5F;
            case "thunder","curseburst" -> .45F;
            case "wave","holywave" -> .4F;
            case "balllightning","spearrain" -> .3F;
            case "tempest" -> .22F;
            default -> 0;
        };
    }
    public static int pierceLimit(String effect){return switch(effect){case "pierce","emberlance"->3;case "windblade"->5;case "icelance","iceshard"->2;default->1;};}
    /** Shots fired at once: a volley of five, a fan of three crystal lances. */
    public static int shotCount(String effect){return switch(effect){case "volley"->5;case "icelance"->3;default->1;};}
    /** Power of each shot of a multi-shot effect relative to a single one. */
    public static float shotScale(String effect){return switch(effect){case "volley"->.65F;case "icelance"->.6F;default->1F;};}
    /** Thrown flasks: arcing shots that break into an effect where they land. */
    private static final Set<String> FLASKS=Set.of("flask","firepool","acidflask","frostflask","bigbomb");
    public static boolean isProjectile(String effect) { return PROJECTILES.contains(effect); }
    public static boolean isFlask(String effect) { return FLASKS.contains(effect); }
    /** Gravity of a thrown flask per tick, mirrored by the client so the drawn arc is the simulated one. */
    public static final double FLASK_GRAVITY=.045;
    /** Every effect ClassCombat executes. A catalog ability outside this set is a data error. */
    public static final Set<String> EFFECTS=Set.of("strike","sweep","smite","execute","smash","fury","rally","aspect","arrow","pierce","volley",
        "bolt","firebolt","frostbolt","poisonbolt","holybolt","drainbolt","thornbolt","sparkbolt","chain","mark","curse","drain",
        "meteor","nova","wave","holywave","runeburst","curseburst","harvest","roots","trap","runetrap","thorns","poisoncloud",
        "guard","counter","heal","secondwind","meditate","ward","aura","enchant","familiar","companion","procession","turret",
        "dash","lunge","leap","blink","palm","flurry",
        "stormbolt","thunder","tempest","stormdash","cyclone","balllightning","staticfield",
        "notebolt","anthem","ballad","dissonance","lullaby","echonote","crescendo",
        "chronobolt","rewind","paradox","stasis","delayedblast","haste","recast",
        "flask","firepool","bigbomb","acidflask","frostflask","elixir","catalyst",
        "impale","jumpslam","skydive","harpoon","spearrain","whirl","updraft",
        // Geomante, Piromante, Hidromante, Aeromante, Cavaleiro do Vazio, Criomante (ElementalAbilities)
        "rockthrow","earthwall","pillar","fissure","basaltskin","rockprison","earthquake",
        "emberlance","flametorrent","magmaeruption","firedash","ashmantle","chaincombust","supernova",
        "waterwhip","tidalwave","geyser","tidesurf","glacialprison","restoringtide","maelstrom",
        "windblade","gustdeflect","zephyrstep","tornado","vacuum","galebarrage","stormeye",
        "riftslash","voidstep","gravitywell","shadowecho","drainblade","silenceveil","voidrend",
        "iceshard","frostspikes","blizzard","icelance","crystalarmor","frozentomb","absolutezero");
    /** The effects of the six elemental classes, executed by ElementalAbilities. */
    public static final Set<String> ELEMENTAL=Set.of("rockthrow","earthwall","pillar","fissure","basaltskin","rockprison","earthquake",
        "emberlance","flametorrent","magmaeruption","firedash","ashmantle","chaincombust","supernova",
        "waterwhip","tidalwave","geyser","tidesurf","glacialprison","restoringtide","maelstrom",
        "windblade","gustdeflect","zephyrstep","tornado","vacuum","galebarrage","stormeye",
        "riftslash","voidstep","gravitywell","shadowecho","drainblade","silenceveil","voidrend",
        "iceshard","frostspikes","blizzard","icelance","crystalarmor","frozentomb","absolutezero");
    /** The element an effect belongs to, for lineage affinities, elemental storms and the look of a dodge: earth, fire,
     *  water, air, ice, void, or "" for everything else. */
    public static String element(String effect){
        return switch(effect){
            case "rockthrow","earthwall","pillar","fissure","basaltskin","rockprison","earthquake" -> "earth";
            case "emberlance","flametorrent","magmaeruption","firedash","ashmantle","chaincombust","supernova","firebolt","meteor","flask","firepool","bigbomb" -> "fire";
            case "waterwhip","tidalwave","geyser","tidesurf","glacialprison","restoringtide","maelstrom" -> "water";
            case "windblade","gustdeflect","zephyrstep","tornado","vacuum","galebarrage","stormeye","updraft","cyclone" -> "air";
            case "iceshard","frostspikes","blizzard","icelance","crystalarmor","frozentomb","absolutezero","frostbolt","frostflask" -> "ice";
            case "riftslash","voidstep","gravitywell","shadowecho","drainblade","silenceveil","voidrend" -> "void";
            default -> "";
        };
    }
    public static int windupTicks(String effect) {
        return switch(effect){
            case "meteor","nova","wave","holywave","runeburst","curseburst","tempest" -> 14;
            case "earthquake","supernova","absolutezero" -> 12;
            case "anthem","ballad","lullaby","stasis","bigbomb","spearrain","maelstrom","blizzard" -> 10;
            case "thunder","balllightning","crescendo","elixir",
                 "rockthrow","rockprison","magmaeruption","tidalwave","restoringtide","tornado","stormeye","gravitywell","silenceveil","frozentomb" -> 8;
            case "cyclone","staticfield","paradox","delayedblast","flask","firepool","acidflask","frostflask","skydive","updraft",
                 "earthwall","pillar","fissure","chaincombust","geyser","glacialprison","vacuum","shadowecho","voidrend","frostspikes" -> 6;
            case "dissonance","jumpslam","flametorrent","gustdeflect","iceshard" -> 5;
            case "rewind","haste","recast","catalyst","impale","whirl","stormdash",
                 "basaltskin","firedash","ashmantle","waterwhip","tidesurf","windblade","zephyrstep","galebarrage","voidstep","drainblade","crystalarmor" -> 4;
            default -> isProjectile(effect)?6:3;
        };
    }
    public static int recoveryTicks() { return 12; }
    /** Delays after the initial execution, shared with server combo scheduling. */
    public static List<Integer> followUpTicks(String effect) {
        return switch(effect) {case "flurry" -> List.of(5,11);case "lunge","leap" -> List.of(7);case "whirl" -> List.of(6,12);case "crescendo" -> List.of(10,20);case "galebarrage" -> List.of(6,12);default -> List.of();};
    }
    public static int visualTicks(String effect) {
        var followUps=followUpTicks(effect);
        return windupTicks(effect)+(followUps.isEmpty()?0:followUps.getLast())+recoveryTicks();
    }
    public static double cost(double base, boolean flow) { return base * (flow ? .9 : 1); }
    public static int cooldown(int ticks, boolean flow) { return Math.max(20, (int)(ticks * (flow ? .92 : 1))); }
    public static double range(double base, boolean technique) { return base * (technique ? 1.15 : 1); }
    public static float power(float base, int affinity) { return Math.min(30, base + Math.max(0, affinity - 5) * .32F); }

    /** What an "Aprimorar" talent does to an ability is decided by what kind of ability it is. */
    public enum Augment {
        PROJECTILE("Fragmentação: dispara mais 2 projéteis laterais com 60% do poder."),
        MELEE("Ferida Aberta: os acertos causam Sangramento de 4 de dano ao longo de 4 s."),
        ZONE("Alcance Ampliado: raio +20% e um pulso extra nas zonas que pulsam."),
        MOBILITY("Rastro de Choque: ao chegar, onda de 2,5 m com 60% do poder e Velocidade I por 3 s."),
        BUFF("Persistência: efeitos em você duram 40% mais e você recebe 4 de absorção."),
        SUMMON("Elo Profundo: invocações duram 50% mais e causam +2 de dano."),
        HEAL("Bênção Plena: cura 40% maior e remove efeitos negativos dos aliados curados."),
        TARGETED("Propagação: atinge mais um hostil próximo (ou salta mais vezes) com 70% do poder.");
        public final String text;
        Augment(String text){this.text=text;}
    }
    public static Augment augment(String effect){
        return switch(effect){
            case "strike","sweep","smite","execute","smash","palm","flurry","impale","whirl","dissonance","riftslash","galebarrage","waterwhip" -> Augment.MELEE;
            case "dash","lunge","leap","blink","stormdash","rewind","paradox","jumpslam","skydive","firedash","tidesurf","zephyrstep","voidstep","voidrend" -> Augment.MOBILITY;
            case "guard","counter","fury","aspect","enchant","secondwind","meditate","haste","catalyst","anthem","updraft","recast","rally",
                 "basaltskin","ashmantle","stormeye","drainblade","crystalarmor" -> Augment.BUFF;
            case "familiar","companion","procession","turret","shadowecho" -> Augment.SUMMON;
            case "heal","ward","aura","ballad","elixir","restoringtide" -> Augment.HEAL;
            case "mark","curse","drain","chain","echonote","delayedblast","pillar","glacialprison","frozentomb" -> Augment.TARGETED;
            case "rockthrow" -> Augment.PROJECTILE;
            default -> isProjectile(effect)?Augment.PROJECTILE:Augment.ZONE;
        };
    }
    public static final float SPLIT_POWER=.6F,TARGET_EXTRA_POWER=.7F,MOBILITY_SHOCK_POWER=.6F,ZONE_RADIUS=1.2F,BUFF_DURATION=1.4F,SUMMON_DURATION=1.5F,HEAL_BONUS=1.4F,ECHO_POWER=.4F;
    public static final int ECHO_DELAY=12,BLEED_TICKS=80,SUMMON_BONUS_DAMAGE=2;
    /** Abilities whose damage a keystone "Eco" repeats: single executions, not zones, buffs or summons. */
    public static boolean echoable(String effect){
        var a=augment(effect);return a==Augment.PROJECTILE||a==Augment.MELEE&&followUpTicks(effect).isEmpty()||Set.of("mark","curse","drain","chain","thunder").contains(effect);
    }
    private AbilityMath() { }
}
