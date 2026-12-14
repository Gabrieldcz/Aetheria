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
    /**
     * The rule the catalog's weights ({@code "weight"} of each skill in aetheria_classes.json) were set by, from the powers
     * before the F2 tuning: {@link #LIGHT}, {@link #MEDIUM} or {@link #HEAVY}. The game reads the catalog's number, so a
     * later change of power keeps the feel; a new ability takes its weight from here.
     */
    public static final int LIGHT=1,MEDIUM=2,HEAVY=3;
    public static int impactWeight(String effect,double power){
        if(effect==null)return LIGHT;
        return switch(effect){
            // Finishers and falls: heavy whatever their number.
            case "execute","smash","jumpslam","skydive","meteor","bigbomb","paradox","delayedblast","curseburst","runeburst","crescendo",
                 "thunder","voidrend","supernova","earthquake","pillar","rockprison","magmaeruption","absolutezero","frozentomb","icelance" -> HEAVY;
            // Many small blows: light whatever their number.
            case "flurry","volley","whirl","galebarrage","palm","balllightning","staticfield","echonote" -> LIGHT;
            default -> power>=12?HEAVY:power>=8?MEDIUM:LIGHT;
        };
    }
    /**
     * Abilities whose sound belongs at the caster at the moment they are let go, because that is where and when they
     * happen: a guard or a ward rising, a heal, a song, a buff, a summon, a step. Everything else is a blow, heard where
     * and when it lands.
     */
    /** Abilities that play their own sound at the caster when they happen (the elemental engine's), or only when they do (a step a
     *  dungeon may refuse, a rewind with nowhere to go back to): the shared caster sound would repeat it, or sound for nothing (F2). */
    public static final Set<String> OWN_CASTER_SOUND=Set.of("basaltskin","firedash","tidesurf","ashmantle","zephyrstep","crystalarmor","restoringtide","gustdeflect","earthwall","drainblade",
        "voidstep","stormdash","rewind");
    public static boolean ownSoundAtCaster(String effect){return OWN_CASTER_SOUND.contains(effect);}
    public static boolean soundsAtCaster(String effect){
        // A leap that lands on someone, a turret set down over there, an echo left to burst: blows, heard when they land.
        if(Set.of("jumpslam","skydive","paradox","turret","shadowecho").contains(effect))return false;
        return switch(CastMotion.style(effect)){
            case GUARD,RESTORE,SUMMON,MOBILITY->true;
            default->Set.of("rally","fury","aspect","enchant","haste","recast","rewind","catalyst","elixir","anthem","ballad","meditate","secondwind").contains(effect);
        };
    }
    /** The ticks the caster's picture holds when a blow of that weight lands: none for a light one. */
    public static int hitStopTicks(int weight){return weight>=HEAVY?3:weight==MEDIUM?1:0;}
    public static float shake(String effect){
        if(effect==null||ELEMENTAL_ENGINE.contains(effect))return 0;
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
    /** Circles put down where the player points (the lock-on's foe, else the crosshair): {@code AimService.ground}. */
    public static final Set<String> GROUNDED=Set.of("meteor","trap","runetrap","thorns","poisoncloud","turret","thunder","tempest","stasis",
        "pillar","rockprison","magmaeruption","supernova","geyser","glacialprison","maelstrom","vacuum","gravitywell","blizzard","frozentomb","shadowecho");
    /** One foe picked where the player points: {@code AimService.single}. */
    public static final Set<String> SINGLE=Set.of("mark","curse","drain","chain","delayedblast","skydive");
    /**
     * The abilities the player points at a foe, every one through {@code AimService}: shots, thrown flasks, circles on the
     * ground and single targets. The aim sweep of front F2 holds each of them to 90% on a still foe within range.
     */
    public static boolean aimed(String effect){
        return PROJECTILES.contains(effect)||FLASKS.contains(effect)||effect.equals("bigbomb")||effect.equals("rockthrow")||effect.equals("balllightning")
            ||GROUNDED.contains(effect)||SINGLE.contains(effect);
    }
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
    /**
     * The element of each class that has one: the six casters of the "Elementais" tab, and the Cavaleiro do Vazio, a
     * martial class whose blade carries the void. Every ability of these classes has its class's element (and only
     * these abilities, plus the fire and ice spells of the mage and the alchemist, have one). The one table of it.
     */
    public static final Map<String,String> CLASS_ELEMENT=Map.of("geomancer","earth","pyromancer","fire","hydromancer","water",
        "aeromancer","air","cryomancer","ice","stormcaller","storm","voidblade","void");
    /** The seven elements, in the order the interface lists them. */
    public static final List<String> ELEMENTS=List.of("earth","fire","water","air","ice","storm","void");
    /**
     * The 42 effects executed by ElementalAbilities: the five element casters other than the stormcaller (whose storm
     * lives in ClassAbilities) and the voidblade. This is where the code runs, not a classification: what element an
     * ability has is {@link #element}, what class is elemental is {@link #CLASS_ELEMENT} and the creation screen's tabs.
     */
    public static final Set<String> ELEMENTAL_ENGINE=Set.of("rockthrow","earthwall","pillar","fissure","basaltskin","rockprison","earthquake",
        "emberlance","flametorrent","magmaeruption","firedash","ashmantle","chaincombust","supernova",
        "waterwhip","tidalwave","geyser","tidesurf","glacialprison","restoringtide","maelstrom",
        "windblade","gustdeflect","zephyrstep","tornado","vacuum","galebarrage","stormeye",
        "riftslash","voidstep","gravitywell","shadowecho","drainblade","silenceveil","voidrend",
        "iceshard","frostspikes","blizzard","icelance","crystalarmor","frozentomb","absolutezero");
    /**
     * Whether the elemental engine times the sound of this effect's blows itself (a geyser bursts, a tomb closes), so
     * {@code Impact} adds only the weight. Its bolts fly through the common shot loop and the rift's bites are plain
     * hits: those get their blow sound where they land, like every other class's.
     */
    public static boolean ownsHitSound(String effect){return ELEMENTAL_ENGINE.contains(effect)&&!PROJECTILES.contains(effect)&&!effect.equals("riftslash");}
    /** The element an effect belongs to, for lineage affinities, elemental storms, damage numbers and the look of a
     *  dodge: earth, fire, water, air, ice, storm, void, or "" for everything else. */
    public static String element(String effect){
        return switch(effect){
            case "rockthrow","earthwall","pillar","fissure","basaltskin","rockprison","earthquake" -> "earth";
            case "emberlance","flametorrent","magmaeruption","firedash","ashmantle","chaincombust","supernova","firebolt","meteor","flask","firepool","bigbomb" -> "fire";
            case "waterwhip","tidalwave","geyser","tidesurf","glacialprison","restoringtide","maelstrom" -> "water";
            case "windblade","gustdeflect","zephyrstep","tornado","vacuum","galebarrage","stormeye","updraft" -> "air";
            case "stormbolt","thunder","tempest","stormdash","cyclone","balllightning","staticfield" -> "storm";
            case "iceshard","frostspikes","blizzard","icelance","crystalarmor","frozentomb","absolutezero","frostbolt","frostflask" -> "ice";
            case "riftslash","voidstep","gravitywell","shadowecho","drainblade","silenceveil","voidrend" -> "void";
            default -> "";
        };
    }
    public static int windupTicks(String effect) {
        return switch(effect){
            case "meteor","nova","wave","holywave","runeburst","curseburst","harvest","tempest" -> 14;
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
    /** F2: abilities whose power number is never read (a shout that only weakens, pushes and shields): the screens show no power for them. */
    private static final Set<String> NO_POWER=Set.of("rally");
    public static boolean usesPower(String effect) { return !NO_POWER.contains(effect); }
    /**
     * How a thrown ability looks in flight. F2: the named ones look like what they are named: the Dawn Lance a spear, the
     * Glacial Lance an ice shard, the Living Thorn a thorn (the needle look), the Leaping Spark a crackle of lightning.
     */
    public static String orbLook(String effect) {
        return switch (effect) {
            case "balllightning", "stormbolt" -> "storm";
            case "harpoon", "holybolt" -> "spear";
            case "arrow", "pierce", "volley", "chronobolt", "poisonbolt", "thornbolt" -> "needle";
            case "windblade" -> "windblade";
            case "iceshard", "icelance", "frostbolt" -> "shard";
            case "emberlance" -> "ember";
            default -> "glow";
        };
    }
    /** F2: the zones that strike once, centred on the caster: Wider Reach can only widen them, it has no pulse to add. */
    private static final Set<String> SINGLE_PULSE=Set.of("wave","holywave","nova","harvest","roots","curseburst","runeburst");
    /** The text key that tells what an "Aprimorar" talent does to this ability. */
    public static String augmentKey(String effect) {
        var kind=augment(effect);
        return "ui.aetheria.augment."+(kind==Augment.ZONE&&SINGLE_PULSE.contains(effect)?"zone_single":kind.name().toLowerCase(java.util.Locale.ROOT));
    }
    /** F2: the waves that roll out from the caster as a ring: they strike each foe as the ring reaches it. */
    private static final Set<String> RING_WAVES=Set.of("wave","holywave","runeburst");
    public static boolean isRingWave(String effect) { return RING_WAVES.contains(effect); }
    /** How long the ring takes to reach its edge, the same as it is drawn. */
    public static final int RING_TICKS = 22;
    /** The share of its radius the ring has reached after {@code age} ticks: it starts fast and slows to the edge (as drawn: 1-(1-k)²). */
    public static double ringReach(long age) { double k=Math.min(1,Math.max(0,age/(double)RING_TICKS)); return 1-(1-k)*(1-k); }
    /** F2: the cooldown left after a cast that found nothing to strike (half its cost comes back too). */
    public static final int FAILED_COOLDOWN = 40;
    public static int recoveryTicks() { return 12; }
    /** F2: from the press, how long until another ability may start: a combo holds it until its last blow has landed. */
    public static int recoveryTicks(String effect) {
        var follow=followUpTicks(effect);
        return follow.isEmpty()?recoveryTicks():Math.max(recoveryTicks(),windupTicks(effect)+follow.getLast()+1);
    }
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
    /**
     * F2: the bursts raised around their caster stop at a fixed radius, whatever the range says (a bigger one would
     * reach past the screen's edge). The server reads this cap; the screens show the range already held to it, so
     * the Technique's range bonus no longer looks like it widens an area it cannot. 0 means no cap.
     */
    public static double areaCap(String effect) {
        return switch (effect) {
            case "wave", "holywave", "nova", "harvest", "roots", "curseburst", "runeburst", "ward", "aura", "rally" -> 7;
            case "earthquake", "chaincombust" -> 9;
            case "absolutezero" -> 8;
            default -> 0;
        };
    }
    /** F2: the most one cast heals before its blessing (the heals stop at 7 whatever the attribute adds); 0 where nothing holds it. */
    public static float healCap(String effect) { return switch (effect) { case "heal", "secondwind", "restoringtide" -> HEAL_CAP; default -> 0; }; }
    /** Balance 14/12: the heals' cap went from 7 to 10, so the attribute keeps paying past the first points. */
    public static final float HEAL_CAP = 10;
    /** Balance 14/12: the dot product a sweep's foes must pass (-0.1: about 190 degrees; the other blows keep 0.35, about 140). */
    public static final double SWEEP_CONE = -.1;
    /** Balance 14/12: what the Cadence Fists' opening blow gains by spending an Opening Palm's beat. */
    public static final float CADENCE_BONUS = 1.25F;
    /** Balance 14/12: the blow after a lunge carries the full power (it was 65%). */
    public static final float LUNGE_FOLLOW = 1F;
    /** Balance 14/12: each pulse of the Thorn Garden and the Toxic Mist deals 60% (it was 45%). */
    public static final float FIELD_PULSE = .6F;
    /** Balance 14/12: the Holy Wave pushes as a repelling wave should (it was 0.5, a nudge). */
    public static final double HOLYWAVE_PUSH = 1.0;
    /** Balance 14/12: the warding domes heal by the caster's power (two thirds of it a pulse), not a fixed 2. */
    public static float wardHeal(float power) { return Math.max(1, power * .67F); }
    /**
     * Balance 14/12: an area's radius, held to its cap, where the Technique's bonus (or a lineage's) still widens the cap
     * by the same share: before, the cap swallowed it and the talent did nothing on these areas.
     */
    public static double cappedArea(String effect, double range, double base) {
        double cap = areaCap(effect);if (cap <= 0) return range;
        double grow = base > 0 ? Math.max(1, range / base) : 1;
        return Math.min(cap * grow, range);
    }
    /** The power an ability really uses: its power, held to its heal cap. */
    public static float usedPower(String effect, float base, int affinity) { float p = power(base, affinity), cap = healCap(effect); return cap > 0 ? Math.min(cap, p) : p; }
    /** F2: abilities whose range drives nothing (Wind Step pushes with a fixed force, whatever its range says). */
    public static boolean usesRange(String effect) { return !effect.equals("dash"); }
    /** The reach an ability really has: its range, held to its area's cap. */
    public static double reach(String effect, double base, boolean technique) {
        return cappedArea(effect, range(base, technique), base);
    }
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
