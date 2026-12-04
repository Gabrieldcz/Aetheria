package com.aetheria.city;

/**
 * The day of a city's people, without the world: what a townsfolk or a merchant does at a given hour, which watch a
 * guard keeps, and how long the town remembers a player's misdeeds. Pure, so the rules are unit tested
 * (CitizenScheduleTest); city/CityStreetLife turns each answer into a place to walk to.
 * Time is the day's tick (0 = six in the morning, 6000 noon, 12000 dusk, 18000 midnight).
 */
public final class CitizenSchedule {
    public enum Activity {SLEEP,WAKE,WORK,LUNCH,ERRAND,SOCIAL,TEMPLE,EVENING,FESTA,HOME}
    /** TOWER: a sentinel archer on a watch tower's platform (CityDefense); never in the watch roster. */
    public enum Duty {GATE,PATROL_INNER,PATROL_OUTER,PLAZA,REST,TOWER}

    /**
     * A temperament from a citizen's seed: when they rise (up to half an hour either way, so a street empties and fills
     * over a while rather than in one tick), whether they spend evenings in the plaza, visit the temple, stay up late.
     */
    public record Persona(int offset,boolean sociable,boolean pious,boolean nightOwl){
        public static Persona of(long seed){
            long h=mix(seed);
            return new Persona((int)Math.floorMod(h,1201)-600,Math.floorMod(h>>>11,10)<7,Math.floorMod(h>>>17,3)==0,Math.floorMod(h>>>23,5)==0);
        }
    }
    static long mix(long z){z=(z^(z>>>33))*0xff51afd7ed558ccdL;z=(z^(z>>>33))*0xc4ceb9fe1a85ec53L;return z^(z>>>33);}

    public static boolean night(long time){long t=Math.floorMod(time,24000L);return t>=13000&&t<23000;}
    /** Every fourth evening the whole town turns out in the plaza. */
    public static boolean festa(long day){return Math.floorMod(day,4L)==2;}
    /** Trades that go about the streets in the afternoon instead of staying at their place. */
    static boolean roams(String trade){return trade==null||switch(trade){case "laborer","lamplighter","burgher","washer","farmer"->true;default->false;};}

    public static Activity townsfolk(long time,long day,Persona p,String trade){
        long t=Math.floorMod(time-p.offset(),24000L);
        if(t<1000)return Activity.WAKE;
        if(t<5000)return Activity.WORK;
        if(t<6500)return Activity.LUNCH;
        if(t<9500)return roams(trade)?Activity.ERRAND:Activity.WORK;
        if(t<12500)return p.pious()&&(t<11000||"priest".equals(trade))?Activity.TEMPLE:Activity.SOCIAL;
        if(t<18500)return festa(day)?Activity.FESTA:p.sociable()?Activity.EVENING:Activity.HOME;
        if(t<20000&&(p.nightOwl()||festa(day)))return Activity.EVENING;
        return Activity.SLEEP;
    }
    /** Merchants keep the stall from morning to dusk (a short lunch for half of them), then live like everyone else. */
    public static Activity merchant(long time,long day,Persona p){
        long t=Math.floorMod(time-p.offset()/2,24000L);
        if(t<500)return Activity.WAKE;
        if(t>=5500&&t<6500&&p.sociable()&&Math.floorMod(p.offset(),2)==0)return Activity.LUNCH;
        if(t<12000)return Activity.WORK;
        return townsfolk(time,day,p,null)==Activity.SOCIAL?Activity.EVENING:townsfolk(time,day,p,null);
    }

    /** Where a trade works: market, temple, special (the city's own landmark), park, tavern, plaza or streets. */
    public static String workplace(String trade){
        if(trade==null)return "plaza";
        return switch(trade){
            case "baker","weaver","burgher","washer"->"market";
            case "priest","scholar"->"temple";
            case "smith","foundryman","glassblower","fisher","sailor"->"special";
            case "farmer","herbalist"->"park";
            case "innkeeper"->"tavern";
            case "laborer","lamplighter"->"streets";
            default->"plaza";
        };
    }

    /** The day watch runs from dawn to dusk, the night watch from dusk to dawn. */
    public static int watch(long time){return Math.floorMod(time,24000L)<12000?0:1;}
    private static final Duty[][] WATCHES={
        {Duty.GATE,Duty.GATE,Duty.PATROL_INNER,Duty.PATROL_OUTER,Duty.PATROL_INNER,Duty.PLAZA,Duty.REST,Duty.PATROL_OUTER},
        {Duty.REST,Duty.PATROL_INNER,Duty.GATE,Duty.GATE,Duty.PATROL_OUTER,Duty.PATROL_INNER,Duty.GATE,Duty.PATROL_OUTER}};
    /** A guard's duty this watch by slot (0-7); the outer rounds only once a city has its outer wall. */
    public static Duty guard(int slot,long time,boolean grown){
        var d=WATCHES[watch(time)][Math.floorMod(slot,8)];
        return d==Duty.PATROL_OUTER&&!grown?Duty.PATROL_INNER:d;
    }
    /** Which gate a gate guard holds: the pairs share a gate, and the watches swap sides. */
    public static int gate(int slot,long time,int gates){return Math.floorMod(slot/2+watch(time)*(gates/2)+slot*3,gates);}

    // ---------------------------------------------------------------- crime and forgiveness

    /** What the town does about one more offence. */
    public enum Verdict {WARNING,LAST_WARNING,HOSTILE}
    /**
     * One player's record in one city: two warnings, then the guards turn on them for two minutes (longer for every
     * further blow); one offence is forgotten per minute of good behaviour; a fine clears everything.
     */
    public static final class Ledger {
        public static final int HOSTILE_TICKS=2400,FORGIVE_TICKS=1200,FINE=5;
        int offences;long last=Long.MIN_VALUE/2,hostileUntil;
        /** Set by street life while the guards are told to hunt the player, so the stand-down is announced once. */
        public boolean hunted;
        public Verdict offend(long now,int weight){
            decay(now);offences+=Math.max(1,weight);last=now;
            if(offences>=3){hostileUntil=Math.max(hostileUntil,now)+HOSTILE_TICKS/(hostile(now)?2:1);return Verdict.HOSTILE;}
            return offences==1?Verdict.WARNING:Verdict.LAST_WARNING;
        }
        public void decay(long now){if(hostile(now))return;while(offences>0&&now-last>=FORGIVE_TICKS){offences--;last+=FORGIVE_TICKS;}}
        public boolean hostile(long now){return now<hostileUntil;}
        public int offences(long now){decay(now);return offences;}
        /** True once nothing is held against the player any more (the ledger can be dropped). */
        public boolean clean(long now){decay(now);return offences==0&&!hostile(now);}
        public void pardon(){offences=0;hostileUntil=0;}
        /** Saved with the world (CityWorldState): offences, last offence, end of the hunt, whether the guards hunt. */
        public long[] save(){return new long[]{offences,last,hostileUntil,hunted?1:0};}
        public static Ledger load(long[] v){var l=new Ledger();if(v.length>=4){l.offences=(int)v[0];l.last=v[1];l.hostileUntil=v[2];l.hunted=v[3]!=0;}return l;}
    }
    private CitizenSchedule(){}
}
