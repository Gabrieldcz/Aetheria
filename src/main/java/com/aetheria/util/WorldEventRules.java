package com.aetheria.util;

/**
 * The numbers and the clockwork of the dynamic world events (elemental storms, the Rift of Echoes, Orun's caravan):
 * how often one begins, how long each phase lasts, what a storm does to an ability and how a rift or a caravan is
 * won. Pure, so the unit tests pin all of it without a game.
 */
public final class WorldEventRules {
    public enum Kind {
        STORM_FIRE("storm_fire","fire"),STORM_WATER("storm_water","water"),STORM_AIR("storm_air","air"),STORM_EARTH("storm_earth","earth"),
        RIFT("rift",""),CARAVAN("caravan","");
        /** The id used by commands and translation keys, and the element a storm strengthens ("" for the others). */
        public final String id,element;
        Kind(String id,String element){this.id=id;this.element=element;}
        public boolean storm(){return !element.isEmpty();}
        public static Kind of(String id){for(var k:values())if(k.id.equals(id))return k;return null;}
    }
    public enum Phase { WARNING, ACTIVE, OVER }

    /** Every event opens with twenty seconds of warning; a storm then blows for three minutes. */
    public static final int WARNING_TICKS=400,STORM_TICKS=3600;
    /** A rift nobody answers closes after five minutes; an answered one has four more to be sealed. A raid lasts four at most. */
    public static final int RIFT_TICKS=6000,RIFT_FIGHT_TICKS=4800,CARAVAN_TICKS=4800;
    public static final double STORM_RADIUS=96,RIFT_RADIUS=64,CARAVAN_RADIUS=48,RIFT_WAKE=14;
    /** What a storm adds to abilities of its own element, and to the element that is kin to it (ice in a tide storm). */
    public static final double STORM_POWER=1.20,KIN_POWER=1.10;
    /** The first event waits ten minutes after the world starts; then eighteen to thirty minutes pass between events. */
    public static final int FIRST_DELAY=12000,MIN_GAP=21600,MAX_GAP=36000;
    public static final int RIFT_WAVES=3;
    /** A storm with players in it wakes its champion this often, a little over a third of the way through. */
    public static final double CHAMPION_CHANCE=.65;
    /**
     * Events that come on their own leave beginners alone: nothing starts around a character below level 6, and a
     * storm only wakes its champion (an elite of two hundred health and more) for someone of level 10 or above.
     * Events and champions called by command ignore both.
     */
    public static final int MIN_LEVEL=6,CHAMPION_LEVEL=10;
    public static boolean eventFor(int level){return level>=MIN_LEVEL;}
    public static boolean championFor(int level,boolean forced){return forced||level>=CHAMPION_LEVEL;}
    /** Cargo a raider standing at the wagon carries off each second, out of 100. */
    public static final int CARGO_LOSS=2;
    /**
     * The creatures of the catalogue the events use, by id: the species that is each champion's own body (element ->
     * species; they are in no biome's spawn plan), what climbs out of a rift (things of crypt, cave and void) and what
     * falls on a caravan. All of them walk or fly on land and none can be tamed; the unit tests hold these lists against
     * the catalogue itself.
     */
    public static final java.util.Map<String,String> CHAMPION_SPECIES=java.util.Map.of("earth",ChampionPoses.COLOSSUS,"fire",ChampionPoses.FLAME,"water",ChampionPoses.GUARDIAN,"air",ChampionPoses.GALE);
    public static final java.util.List<String> ECHOES=java.util.List.of("crypt_ghoul","skreecher","mimicube"),RAIDERS=java.util.List.of("thorn_cockatrice","komodo_dragon","root_scuttler","crypt_ghoul");

    public static Phase phase(long now,long start,int active){
        if(now<start+WARNING_TICKS)return Phase.WARNING;
        return now<start+WARNING_TICKS+active?Phase.ACTIVE:Phase.OVER;
    }
    /** How long the active part of an event may last. */
    public static int active(Kind kind){return kind.storm()?STORM_TICKS:kind==Kind.RIFT?RIFT_TICKS:CARAVAN_TICKS;}
    /** Fraction of the current phase still to run, 1 at its start and 0 at its end (the event's bar). */
    public static float remaining(long now,long start,int active){
        if(now<start)return 1F;
        if(now<start+WARNING_TICKS)return 1F-(now-start)/(float)WARNING_TICKS;
        long into=now-start-WARNING_TICKS;
        return into>=active?0F:1F-into/(float)active;
    }
    /** What an ability of {@code abilityElement} is multiplied by inside an active storm of {@code stormElement}. */
    public static double power(String stormElement,String abilityElement){
        if(stormElement==null||abilityElement==null||stormElement.isEmpty()||abilityElement.isEmpty())return 1;
        if(stormElement.equals(abilityElement))return STORM_POWER;
        return kin(stormElement,abilityElement)?KIN_POWER:1;
    }
    /** Ice is water that stopped moving: a tide storm carries it too. */
    public static boolean kin(String stormElement,String abilityElement){return "water".equals(stormElement)&&"ice".equals(abilityElement);}
    public static boolean inside(double dx,double dz,double radius){return dx*dx+dz*dz<=radius*radius;}
    /** Which event a roll in [0,1) starts: a storm six times in ten (the four elements alike), a rift, or the caravan. */
    public static Kind pick(double roll){
        double r=Math.max(0,Math.min(.999999,roll));
        if(r<.60)return new Kind[]{Kind.STORM_FIRE,Kind.STORM_WATER,Kind.STORM_AIR,Kind.STORM_EARTH}[(int)(r/.15)];
        return r<.85?Kind.RIFT:Kind.CARAVAN;
    }
    /** Ticks of quiet after an event ends, for a roll in [0,1]. */
    public static int gap(double roll){return MIN_GAP+(int)Math.round(Math.max(0,Math.min(1,roll))*(MAX_GAP-MIN_GAP));}
    /** The tick a storm that began at {@code start} may wake its champion. */
    public static long championAt(long start){return start+WARNING_TICKS+STORM_TICKS*35L/100;}
    /** Echoes in wave 1..3 of a rift: more each wave, one more for each extra player answering it, never a crowd. */
    public static int waveSize(int wave,int players){return Math.min(8,2+Math.max(1,wave)+Math.max(0,players-1));}
    /** Raiders that fall on a caravan. */
    public static int raiders(int players){return Math.min(7,3+Math.max(1,players));}
    public static int cargo(int cargo,int raidersAtWagon){return Math.max(0,cargo-Math.max(0,raidersAtWagon)*CARGO_LOSS);}
    /** Emeralds the caravaneer pays for what was saved: four for a nearly empty wagon, twelve for an untouched one. */
    public static int caravanEmeralds(int cargo){return 4+Math.max(0,Math.min(100,cargo))*8/100;}
    /** Essences a sealed rift leaves: two, or three when the roll in [0,1) is in its upper third. */
    public static int riftEssences(double roll){return roll>=2/3.0?3:2;}

    private WorldEventRules(){}
}
