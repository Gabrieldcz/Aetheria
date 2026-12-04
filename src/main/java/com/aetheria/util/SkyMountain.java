package com.aetheria.util;

/**
 * The shape of Mount Olympus in the sky dimension, as pure functions of a column (x, z) around the origin: a floating
 * mountain whose flat summit (where Zeus's temple stands) rises far above the clouds, ridged flanks falling to a
 * grassy foot, and a rocky underside hanging over the void. The builder only lays a crust a few blocks thick on each
 * face (plus whatever a steep neighbour exposes), so the mountain costs a fraction of a solid one.
 */
public final class SkyMountain {
    /** Summit floor, the foot of the flanks, the plateau radius and the base radius before the ridges. */
    public static final int TOP=250,BASE=72,PLATEAU=36,RADIUS=104,BOTTOM_MIN=6,CRUST=4;
    /** Outermost column the builder needs to visit. */
    public static final int EXTENT=(int)Math.ceil(RADIUS*1.27)+2;
    public static final int NONE=Integer.MIN_VALUE;

    /** Radius of the foot in the direction of (x, z): ridges and gullies so the mountain is no cone. */
    public static double footRadius(double x,double z){
        double a=Math.atan2(z,x);
        return RADIUS*(1+.14*Math.sin(5*a+1)+.07*Math.sin(9*a+2.3)+.04*Math.sin(17*a+.7));
    }
    /** Surface height of the column, or {@link #NONE} outside the mountain. */
    public static int top(int x,int z){
        double r=Math.sqrt((double)x*x+(double)z*z);
        if(r<=PLATEAU)return TOP;
        double foot=footRadius(x,z);if(r>=foot)return NONE;
        double t=(r-PLATEAU)/(foot-PLATEAU);
        // Steep under the summit, easing to a gentle foot: (1-t)^2 (1+0.8t).
        double f=(1-t)*(1-t)*(1+.8*t);
        double rough=2.2*Math.sin(x*.13+z*.05)*Math.cos(z*.11-x*.04)+1.2*Math.sin((x-z)*.31);
        int y=(int)Math.round(BASE+(TOP-BASE)*f+rough*(1-f));
        return Math.min(TOP-1,Math.max(BASE-2,y));
    }
    /** Underside of the column (the lowest block), or {@link #NONE} outside. */
    public static int bottom(int x,int z){
        double r=Math.sqrt((double)x*x+(double)z*z);double foot=footRadius(x,z);if(r>=foot)return NONE;
        double k=1-r/foot;
        int y=(int)Math.round(BASE-4-58*Math.pow(k,1.4)+2*Math.sin(x*.21)*Math.cos(z*.17));
        return Math.max(BOTTOM_MIN,Math.min(top(x,z)-1,y));
    }
    /** Lowest block of the upper crust: deep enough that no neighbour's face shows a hollow. */
    public static int crustFloor(int x,int z,int top){
        int low=top;
        for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){int n=top(x+d[0],z+d[1]);low=Math.min(low,n==NONE?top-CRUST:n);}
        return Math.min(top,low)-CRUST;
    }
    /** Highest block of the lower crust, by the same rule seen from below. */
    public static int crustCeiling(int x,int z,int bottom){
        int high=bottom;
        for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){int n=bottom(x+d[0],z+d[1]);high=Math.max(high,n==NONE?bottom+CRUST:n);}
        return Math.max(bottom,high)+CRUST;
    }
    /** Steepness of a column: the largest drop to a neighbour (cliffs get bare rock, not grass or snow). */
    public static int drop(int x,int z,int top){
        int d=0;for(int[] o:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){int n=top(x+o[0],z+o[1]);d=Math.max(d,n==NONE?top:top-n);}return d;
    }
    private SkyMountain(){}
}
