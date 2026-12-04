package com.aetheria.util;

/**
 * Pure rules behind the city watch and the bosses' footing: an arrow's real flight (so an archer's "clear line" is the
 * line the arrow takes, not the line of sight), when a guard yields a doorway or gives up a foe it cannot reach, how a
 * walker reads being wedged, and how a boss that has gone nowhere is nudged back toward the middle of its arena. No
 * Minecraft types, so every rule is unit-tested; the entities only feed numbers in and act on what comes out.
 */
public final class GuardTactics {
    // ---------------------------------------------------------------- arrows
    /** An arrow in flight, as the game integrates it: the position steps by the velocity, then drag and gravity apply. */
    public static final double ARROW_DRAG=.99,ARROW_GRAVITY=.05;
    /** Height to add to the aim so an arrow of this speed drops onto a mark {@code h} blocks away (15% over the vacuum
     *  drop pays for the drag and for the slower horizontal speed of a raised shot). */
    public static double lift(double h,double speed){double ticks=h/Math.max(.1,speed);return .5*ARROW_GRAVITY*ticks*ticks*1.15;}
    /** Launch velocity {x,y,z} of an arrow loosed at a mark (dx,dy,dz) away, raised for the drop. */
    public static double[] launch(double dx,double dy,double dz,double speed){
        double ly=dy+lift(Math.hypot(dx,dz),speed),l=Math.sqrt(dx*dx+ly*ly+dz*dz);
        if(l<1e-6)return new double[]{0,0,0};
        double k=speed/l;return new double[]{dx*k,ly*k,dz*k};
    }
    /**
     * The flight of an arrow launched with velocity {@code v}: its offsets {x,y,z} from the muzzle, one every
     * {@code stride} ticks (the first is the muzzle itself), until it has covered {@code h} blocks over the ground or 60
     * ticks have passed. The archer casts a ray along each leg: that is the line that must be clear.
     */
    public static double[][] flight(double[] v,double h,int stride){
        stride=Math.max(1,stride);
        var out=new java.util.ArrayList<double[]>();out.add(new double[]{0,0,0});
        double x=0,y=0,z=0,vx=v[0],vy=v[1],vz=v[2];
        for(int tick=1;tick<=60;tick++){
            x+=vx;y+=vy;z+=vz;vx*=ARROW_DRAG;vy=vy*ARROW_DRAG-ARROW_GRAVITY;vz*=ARROW_DRAG;
            boolean there=Math.hypot(x,z)>=h;
            if(there||tick%stride==0)out.add(new double[]{x,y,z});
            if(there||Math.hypot(vx,vz)<1e-4)break;
        }
        return out.toArray(double[][]::new);
    }
    /** Where the flight is level with the mark's distance: how far above (+) or below (-) the mark the arrow passes. */
    public static double miss(double[] v,double h,double dy){
        double[][] f=flight(v,h,1);double[] a=f[Math.max(0,f.length-2)],b=f[f.length-1];
        double ha=Math.hypot(a[0],a[2]),hb=Math.hypot(b[0],b[2]);
        double k=hb-ha<1e-9?1:Math.clamp((h-ha)/(hb-ha),0,1);
        return a[1]+(b[1]-a[1])*k-dy;
    }
    /** After this many shots with no clear line an archer stops sidestepping and closes in to change the angle. */
    public static final int NO_LINE_CLOSE_IN=3;
    /** Which way to sidestep for a line: one side, then the other, wider each time. */
    public static int lineSide(int attempts,int handed){return (attempts&1)==0?handed:-handed;}

    // ---------------------------------------------------------------- a foe that cannot be reached
    /** Tries (each a second of going nowhere, with a way round attempted) before a guard leaves a foe to someone who can
     *  reach it: a swordsman on the wall-walk does not stand in the corner staring down at a zombie for ever. */
    public static boolean givesUp(int failures){return failures>=4;}
    /** Ticks such a foe is left alone by that guard (it is picked up again at once if it strikes the guard). */
    public static final int SHUN_TICKS=200;

    // ---------------------------------------------------------------- walking the streets
    public enum Wedge { NONE, READ, REPATH, JUMP_AHEAD, ABANDON }
    /**
     * What a citizen on a leg does after {@code stuck} checks (one a second) without progress: first it reads what is in
     * the way and goes round or hops it, then it plans the leg again, then, with nobody watching, it is simply put at the
     * end of the leg; watched, it gives the leg up after eight seconds instead of pushing at the wall.
     */
    public static Wedge wedge(int stuck,boolean unseen){
        if(stuck<=0)return Wedge.NONE;
        if(stuck==1)return Wedge.READ;
        if(stuck==3)return Wedge.REPATH;
        if(stuck>=6&&unseen)return Wedge.JUMP_AHEAD;
        return stuck>=8?Wedge.ABANDON:Wedge.NONE;
    }
    /** Legs given up in a row from (almost) the same spot before a wedged citizen is lifted onto the nearest free floor. */
    public static final int WEDGED_LEGS=2;
    /** Two of the town face to face in a narrow way: the one with the higher id waits a moment and lets the other by. */
    public static boolean yields(int mine,int theirs){return mine>theirs;}
    /** Ticks a door is held open, at the most, for the people following through it (the door goal runs every tick). */
    public static final int DOOR_HOLD=60;
    /** Angles (radians off straight back, to be mirrored by the guard's handedness) tried when backing away from a foe. */
    public static final double[] BACK_OFF={0,Math.PI/4,-Math.PI/4,Math.PI/2,-Math.PI/2};

    // ---------------------------------------------------------------- bosses: wedged against a pillar or in a corner
    /**
     * A step for a boss that wants to move and has gone nowhere: mostly back toward the middle of its arena, swung a
     * little to one side so it comes off the pillar or out of the corner instead of sliding along it. Unit {x,z}.
     * (hx,hz) is the arena's centre (its leash point), (mx,mz) where the boss stands, (tx,tz) its target.
     */
    public static double[] unwedge(double mx,double mz,double hx,double hz,double tx,double tz,int side){
        double cx=hx-mx,cz=hz-mz,cl=Math.hypot(cx,cz);
        if(cl<1){cx=tx-mx;cz=tz-mz;cl=Math.hypot(cx,cz);} // already at the middle: straight at the target instead
        if(cl<1e-6){cx=1;cz=0;cl=1;}
        cx/=cl;cz/=cl;
        double a=Math.toRadians(35)*(side>=0?1:-1),c=Math.cos(a),s=Math.sin(a);
        return new double[]{cx*c-cz*s,cx*s+cz*c};
    }
    /** Samples (one every five ticks) of wanting to move and not moving before a boss is treated as wedged: a second and a half. */
    public static final int BOSS_STUCK_SAMPLES=6;
    /** Ticks without a line of sight for which a boss still holds on to the target it was fighting, instead of dropping
     *  it the moment it steps behind a pillar. */
    public static final int BOSS_GRUDGE_TICKS=100;
    /** Whether a boss keeps a target it cannot currently see: for a few seconds, while it is still alive and in the arena. */
    public static boolean holdsTarget(int unseenTicks,boolean alive,boolean inArena){return alive&&inArena&&unseenTicks<=BOSS_GRUDGE_TICKS;}
    private GuardTactics(){}
}
