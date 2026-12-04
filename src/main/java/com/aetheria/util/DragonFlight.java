package com.aetheria.util;

/**
 * Pure rules of dragon flight (no Minecraft types, so each one is unit-tested): how a ridden dragon turns, flares and
 * touches down; how a tame one keeps to its owner without drowning, entombing itself or bobbing for ever above a roof;
 * and how a wild one treats prey that has put stone between them. The entity feeds in what it measured in the world
 * (distances, clearances, whether a line of sight exists) and acts on what comes out.
 */
public final class DragonFlight {
    // ---------------------------------------------------------------- ridden
    /** The rider asks for the sky: looking up with the reins forward. */
    public static boolean wantsUp(float pitch,float forward){return pitch<-10&&forward>0;}
    /** Leaves the ground when asked, and is flying whether asked or not once there is no ground under it (a ledge, a cliff). */
    public static boolean takesOff(boolean onGround,float pitch,float forward){return !onGround||wantsUp(pitch,forward);}
    /** Touchdown: on the ground, not asking for the sky, and either nosing down or with the reins slack. Skimming the
     *  ground at speed with the reins forward and the head level is still flight. Both sides of the connection use this
     *  one rule, so the rider's client and the server agree on when the wings fold. */
    public static boolean lands(boolean onGround,float pitch,float forward){return onGround&&!wantsUp(pitch,forward)&&(pitch>20||forward<=0);}
    /** Degrees the body may swing toward where the rider looks in one tick: a wide banked curve at speed, a quick turn
     *  when hovering, quicker still on foot. The rider's own head (and the breath) is never slowed by this. */
    public static float turnRate(boolean flying,double speed){return flying?(float)Math.clamp(10-speed*4,4.5,10):16;}
    /** One tick of the body turning toward the rider's heading. */
    public static float turn(float bodyYaw,float riderYaw,boolean flying,double speed){return Tactics.turn(bodyYaw,riderYaw,turnRate(flying,speed));}
    /** Sink rate allowed with that many blocks of air under the belly: a dragon coming down flares before it touches,
     *  instead of hitting the ground at the speed it dived. Above four blocks the dive is the rider's. */
    public static double flare(double vy,double clearance){
        if(vy>=0||clearance>4)return vy;
        return Math.max(vy,-(.1+.16*Math.max(0,clearance)));
    }
    /** Target body roll (radians) when banking into a turn in flight, clamped to +/-0.48 rad (~27.5 deg). */
    public static float targetBank(float yawDeltaDeg,boolean flying,double horizontalSpeed){
        if(!flying||horizontalSpeed<0.08)return 0F;
        double speedFactor=Math.clamp(horizontalSpeed/0.55,0.25,1.0);
        return (float)Math.clamp(-yawDeltaDeg*0.055*speedFactor,-0.48,0.48);
    }
    /** Smoothly eases the current roll toward the target bank angle each tick. */
    public static float smoothBank(float current,float target){return current+(target-current)*0.22F;}
    /** True when the rider's vocation harmonizes with the dragon's element (-15% breath cooldown and harmonic particles). */
    public static boolean elementalSynergy(String vocationId,String dragonElement){
        if(vocationId==null||dragonElement==null)return false;
        return switch(dragonElement){
            case "fire"->"pyromancer".equals(vocationId);
            case "tide"->"hydromancer".equals(vocationId);
            case "storm"->"aeromancer".equals(vocationId)||"stormcaller".equals(vocationId);
            case "frost"->"cryomancer".equals(vocationId);
            case "sand","crystal"->"geomancer".equals(vocationId);
            case "shadow","bone"->"voidblade".equals(vocationId)||"necromancer".equals(vocationId);
            case "verdant","bog"->"druid".equals(vocationId)||"alchemist".equals(vocationId);
            default->false;
        };
    }
    /** Rider breath cooldown in ticks: 70 base, 60 (-15%) with elemental synergy. */
    public static int breathCooldown(boolean synergy){return synergy?60:70;}

    // ---------------------------------------------------------------- flying anywhere: stall, altitude
    /** Fed every few ticks while it flies toward something: reports once it has gone nowhere, in any direction, for
     *  {@code limit} samples. Three-dimensional on purpose: a dragon climbing a cliff face is making headway. */
    public static final class Stall {
        private double x=Double.NaN,y,z;private int still;
        public boolean sample(double nx,double ny,double nz,boolean trying,int limit){
            if(!trying||Double.isNaN(x)||(nx-x)*(nx-x)+(ny-y)*(ny-y)+(nz-z)*(nz-z)>1){still=0;x=nx;y=ny;z=nz;return false;}
            return ++still>=limit;
        }
        public int samples(){return still;}
        public void reset(){still=0;x=Double.NaN;}
    }
    /**
     * Height to fly at on the way to a point. In the open: the wanted height, kept {@code clearance} above the terrain
     * there. Under a roof (a cave, a hall, a canopy, the whole of the Nether, where "the top of the terrain" is the
     * ceiling) the heightmap means nothing: it flies at the wanted height, held between the floor and the roof it
     * measured, {@code body} blocks of room kept for itself. {@code floor}/{@code ceiling} may be NaN when not found.
     */
    public static double cruise(double wantY,double terrainTop,double clearance,boolean roofed,double floor,double ceiling,double body){
        if(!roofed)return Math.max(wantY,terrainTop+clearance);
        double y=wantY;
        if(!Double.isNaN(ceiling))y=Math.min(y,ceiling-body-.5);
        if(!Double.isNaN(floor))y=Math.max(y,floor+1);
        return y;
    }

    // ---------------------------------------------------------------- the tame dragon and its owner
    public enum Follow { STAY, WALK, FLY, LAND, HOVER, SETTLE, TELEPORT }
    /** Samples (one every five ticks) a tame dragon may hang in the air going nowhere before it stops trying: three seconds. */
    public static final int FLIGHT_STUCK=12;
    /** Beyond this, a dragon that cannot fly to its owner is brought to them instead of left behind. */
    public static final double STRANDED=24;
    /**
     * {@link Tactics#follow} with the three things that used to strand it: it never comes down where there is nothing to
     * stand on (over water, over a pit, over the owner's own head it HOVERs instead); a flight that has gone nowhere
     * for three seconds (a roof between them, a cave too tight) ends with it SETTLEd on the ground where it is, or
     * brought to its owner when they are far; and once settled like that it waits, instead of taking off into the same
     * roof again, until the entity sees the owner in the open or elsewhere and clears {@code waiting}.
     */
    public static Follow follow(double dist,double ownerAbove,boolean flying,boolean ownerAirborne,int walkStuck,int flightStuck,boolean landing,boolean waiting){
        var base=Tactics.follow(dist,ownerAbove,flying,ownerAirborne,walkStuck);
        if(base==Tactics.Follow.TELEPORT)return Follow.TELEPORT;
        if(flying){
            if(flightStuck>=FLIGHT_STUCK)return dist>STRANDED?Follow.TELEPORT:Follow.SETTLE;
            if(base==Tactics.Follow.LAND)return landing?Follow.LAND:Follow.HOVER;
            return Follow.FLY;
        }
        if(waiting)return Follow.STAY;
        return switch(base){case WALK->Follow.WALK;case FLY->Follow.FLY;default->Follow.STAY;};
    }
    /** A settled dragon stops waiting when its owner is back under open sky, has gone well away from where the wait
     *  began, or has come to it. */
    public static boolean stopsWaiting(boolean ownerUnderSky,double ownerMoved,double dist){return ownerUnderSky||ownerMoved>12||dist<7;}

    // ---------------------------------------------------------------- the wild dragon and prey under cover
    /** Ticks without a line to its prey after which a breath already begun is cut short: fire is not spent on a wall. */
    public static final int BREATH_BLIND=12;
    public static boolean abortsBreath(int blind){return blind>=BREATH_BLIND;}
    /** Circling radius around prey: wide while it has a line, drawing in as the seconds without one add up. */
    public static double orbitRadius(int blind){return 16-Math.min(7,blind/20.0);}
    /** Circling height above prey: high while it has a line, coming down to look under whatever hides them. */
    public static double orbitHeight(int blind){return 11-Math.min(6,blind/20.0);}
    /** On foot it gives the ground up when it has been down long enough, the prey got away or climbed out of reach, it
     *  was hurt enough, it cannot get any closer, or it has had no sight of them for three seconds (it does not sit on
     *  the roof of their hole waiting to be shot). */
    public static boolean leavesGround(int ticksDown,double dist,boolean climbedAway,boolean hurtEnough,boolean stuck,int blind){
        return ticksDown>240||dist>18||climbedAway||hurtEnough||stuck||blind>=60&&ticksDown>=60;
    }
    /** From the ground, prey in plain sight that it cannot get to (the mouth of a cave too small for a dragon) is
     *  breathed on: only once it has stopped making headway toward them, never at prey it is simply still running down,
     *  so a fight on open ground is exactly what it was. */
    public static boolean groundBreath(double dist,boolean sees,int cooldown,int stuckSamples){
        return sees&&cooldown<=0&&dist>=6.5&&dist<=14&&stuckSamples>=2;
    }
    /**
     * The move the situation table chose, checked against what the dragon can actually do from where it is. A breath
     * (1) is not begun at prey it has no line to. A landing (4) that found nothing to bite is not repeated at once, and
     * it does not land in water it would have to wade: either becomes a breath if it has a line. 0 means no attack this
     * turn: it keeps circling, lower and closer, and thinks again soon.
     */
    public static int wildMove(int chosen,boolean futileLanding,boolean sees,boolean dryLanding){
        if(chosen==1)return sees?1:0;
        if(chosen!=4)return chosen;
        return futileLanding||!dryLanding?(sees?1:0):4;
    }
    private DragonFlight(){}
}
