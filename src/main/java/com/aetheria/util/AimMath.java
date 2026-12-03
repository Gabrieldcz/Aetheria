package com.aetheria.util;

/**
 * The arithmetic of throwing something at what the player is looking at: how long the flight takes, the velocity to
 * leave the hand with so that the arc passes through the very point under the crosshair, and where a moving foe will
 * be when the shot gets there. Plain numbers only, so it is tested without the game.
 *
 * <p>A thrown thing moves one step a tick: {@code position += velocity}, then {@code velocity = velocity * drag} and
 * the pull of gravity is taken from its height. {@link #launch} is the exact inverse of that stepping.</p>
 */
public final class AimMath {
    /**
     * The Geomancer's rock in the air: blocks a tick out of the hand, the light pull while it is on its way to the mark
     * (a slight arc, not a lob), the drag, and the heavy pull once it has gone past the mark without striking anything.
     */
    public static final double ROCK_SPEED=1.5,ROCK_GRAVITY=.02,ROCK_DRAG=.99,ROCK_FALL=.09;
    /** Ticks the rock takes to come out of the ground and reach the hand. */
    public static final int ROCK_LIFT=7;
    /** The cone of the light aim assist, and how far from the view a locked foe may be and still be the mark. */
    public static final double ASSIST_DEGREES=4,LOCK_DEGREES=40;
    /** A foe is led by no more than this many blocks a tick: a dash or a teleport is not a walk to be predicted. */
    public static final double LEAD_LIMIT=.8;

    public static int flightTicks(double distance,double speed){return Math.clamp((int)Math.ceil(distance/Math.max(.05,speed)),1,80);}
    /** How far one block a tick of launch speed carries in {@code ticks} steps under the drag. */
    public static double reach(int ticks,double drag){return drag>=1?ticks:(1-Math.pow(drag,ticks))/(1-drag);}
    /** How far gravity has pulled the thing down after {@code ticks} steps. */
    public static double sag(int ticks,double gravity,double drag){return drag>=1?gravity*ticks*(ticks-1)/2.0:gravity*(ticks-reach(ticks,drag))/(1-drag);}
    /** The velocity to leave with so that the thing is exactly {@code (dx,dy,dz)} away after {@code ticks} steps. */
    public static double[] launch(double dx,double dy,double dz,int ticks,double gravity,double drag){
        double s=reach(ticks,drag);
        return new double[]{dx/s,(dy+sag(ticks,gravity,drag))/s,dz/s};
    }
    /** Where the stepping puts a thing launched at {@code v} after {@code ticks} steps (what the entity itself does). */
    public static double[] fly(double vx,double vy,double vz,int ticks,double gravity,double drag){
        double x=0,y=0,z=0;
        for(int i=0;i<ticks;i++){x+=vx;y+=vy;z+=vz;vx*=drag;vy=vy*drag-gravity;vz*=drag;}
        return new double[]{x,y,z};
    }
    /**
     * Where a foe now at {@code (dx,dy,dz)} from the hand and moving {@code (vx,vz)} blocks a tick over the ground will
     * be when a shot of this speed arrives: {@code {x,y,z,ticks}}. Height is never led: a jump is over before the shot lands.
     */
    public static double[] intercept(double dx,double dy,double dz,double vx,double vz,double speed){
        double v=Math.sqrt(vx*vx+vz*vz);
        if(v>LEAD_LIMIT){vx*=LEAD_LIMIT/v;vz*=LEAD_LIMIT/v;}
        int n=flightTicks(Math.sqrt(dx*dx+dy*dy+dz*dz),speed);
        for(int i=0;i<5;i++){
            double x=dx+vx*n,z=dz+vz*n;int m=flightTicks(Math.sqrt(x*x+dy*dy+z*z),speed);
            if(m==n)break;
            n=m;
        }
        return new double[]{dx+vx*n,dy,dz+vz*n,n};
    }
    /** Horizontal blocks a tick of a lobbed flask: the arc's length sets its time in the air. */
    public static final double LOB_SPEED=.85;
    /**
     * The throw of a flask that lands on a point {@code (dx,dy,dz)} away under {@code gravity} a tick:
     * {@code {vx,vy,vz,ticks}}. The flight is stepped as the server steps it (move, then lose {@code gravity}), so after
     * {@code ticks} steps it is exactly at the point: a flask goes where the crosshair is, near or far, up or down.
     */
    public static double[] lob(double dx,double dy,double dz,double gravity){
        double flat=Math.sqrt(dx*dx+dz*dz);int t=Math.clamp((int)Math.round(flat/LOB_SPEED),6,40);
        return new double[]{dx/t,(dy+gravity*t*(t-1)/2.0)/t,dz/t,t};
    }
    /** The angle between two directions, in degrees (180 when either has no length). */
    public static double degrees(double ax,double ay,double az,double bx,double by,double bz){
        double a=Math.sqrt(ax*ax+ay*ay+az*az),b=Math.sqrt(bx*bx+by*by+bz*bz);
        if(a<1e-9||b<1e-9)return 180;
        return Math.toDegrees(Math.acos(Math.clamp((ax*bx+ay*by+az*bz)/(a*b),-1,1)));
    }
    /** Slow out of the ground, quick through the middle, slow into the hand: 0 to 1 over 0 to 1. */
    public static double ease(double t){t=Math.clamp(t,0,1);return t*t*(3-2*t);}
    private AimMath(){}
}
