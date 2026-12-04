package com.aetheria.util;

import java.util.*;

/** Compartilhado pelo combate e pela inspeção de habilidades; nada de fórmulas duplicadas só para exibição. */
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
            // As classes elementais: uma rocha arremessada atordoa, um tremor derruba, o gelo prende, o vazio drena a força.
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
    /** Quantos alvos um disparo deste efeito pode atravessar (1 = para no primeiro). Lanças de brasa e estilhaços de gelo
     *  só perfuram o que o seu elemento já domina (ClassCombat verifica a chama ou a geada no alvo). */
    /**
     * Com que força a câmera de quem está perto treme quando uma habilidade das classes mais antigas acerta (0: nada). Só golpes
     * com peso de verdade sacodem, na proporção dele; um ataque que se repete a cada segundo sacode bem menos do que um que
     * cai uma vez. As classes elementais controlam os próprios tremores e não estão listadas aqui.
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
    /** Disparos feitos de uma vez: uma rajada de cinco, um leque de três lanças de cristal. */
    public static int shotCount(String effect){return switch(effect){case "volley"->5;case "icelance"->3;default->1;};}
    /** Força de cada disparo de um efeito de múltiplos disparos em relação a um disparo único. */
    public static float shotScale(String effect){return switch(effect){case "volley"->.65F;case "icelance"->.6F;default->1F;};}
    /** Frascos arremessados: disparos em arco que se quebram num efeito onde caem. */
    private static final Set<String> FLASKS=Set.of("flask","firepool","acidflask","frostflask","bigbomb");
    public static boolean isProjectile(String effect) { return PROJECTILES.contains(effect); }
    public static boolean isFlask(String effect) { return FLASKS.contains(effect); }
    /** Gravidade de um frasco arremessado por tick, espelhada pelo cliente para que o arco desenhado seja o simulado. */
    public static final double FLASK_GRAVITY=.045;
    /** Todo efeito que ClassCombat executa. Uma habilidade do catálogo fora deste conjunto é erro de dados. */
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
    /** Os efeitos das seis classes elementais, executados por ElementalAbilities. */
    public static final Set<String> ELEMENTAL=Set.of("rockthrow","earthwall","pillar","fissure","basaltskin","rockprison","earthquake",
        "emberlance","flametorrent","magmaeruption","firedash","ashmantle","chaincombust","supernova",
        "waterwhip","tidalwave","geyser","tidesurf","glacialprison","restoringtide","maelstrom",
        "windblade","gustdeflect","zephyrstep","tornado","vacuum","galebarrage","stormeye",
        "riftslash","voidstep","gravitywell","shadowecho","drainblade","silenceveil","voidrend",
        "iceshard","frostspikes","blizzard","icelance","crystalarmor","frozentomb","absolutezero");
    /** O elemento a que um efeito pertence, para afinidades de linhagem, tempestades elementais e a aparência de uma esquiva: terra, fogo,
     *  água, ar, gelo, vazio, ou "" para todo o resto. */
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
    /** Atrasos depois da execução inicial, compartilhados com o agendamento de combos do servidor. */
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

    /** O que um talento "Aprimorar" faz a uma habilidade é decidido pelo tipo de habilidade que ela é. */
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
    /** Habilidades cujo dano um keystone "Eco" repete: execuções únicas, não zonas, buffs ou invocações. */
    public static boolean echoable(String effect){
        var a=augment(effect);return a==Augment.PROJECTILE||a==Augment.MELEE&&followUpTicks(effect).isEmpty()||Set.of("mark","curse","drain","chain","thunder").contains(effect);
    }
    private AbilityMath() { }
}
