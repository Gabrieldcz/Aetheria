package com.aetheria.puzzle;

/**
 * F10: the Pressure Gate of the abyssal sanctuary. Two glass tanks hold water from 0 to {@link #TOP} blocks; two valves
 * move water into both at once (the left one one block left and two right, the right one the reverse), wrapping
 * past the top back to empty, and a drain empties both. The gate opens when each tank stands at the line marked
 * by sea lanterns in the pillars beside it. Pure, so tests can drive it; the block entity only shows the levels.
 * The valves form an invertible matrix modulo {@link #LEVELS}, so every target is reachable from every state:
 * nobody can lock the gate for good, and the drain is always a safe start over.
 */
public final class PressureBalance {
    public static final int LEVELS=5,TOP=LEVELS-1,HINT_AFTER=10;
    static final int[][] VALVE={{1,2},{2,1}};
    private PressureBalance(){}
    /** The levels after turning a valve (0 or 1); 2 is the drain. */
    public static int[] turn(int[] levels,int valve){
        if(valve==2)return new int[]{0,0};
        return new int[]{Math.floorMod(levels[0]+VALVE[valve][0],LEVELS),Math.floorMod(levels[1]+VALVE[valve][1],LEVELS)};
    }
    /** The marked lines for a seed: each from 1 to TOP, so the empty start is never already right. */
    public static int[] target(long seed){
        long s=seed*0x9E3779B97F4A7C15L+0x632BE59BD9B4E019L;s^=s>>>31;s*=0xBF58476D1CE4E5B9L;s^=s>>>29;
        return new int[]{1+(int)Math.floorMod(s,(long)TOP),1+(int)Math.floorMod(s>>>17,(long)TOP)};
    }
    public static boolean open(int[] levels,int[] target){return levels[0]==target[0]&&levels[1]==target[1];}
    /** The fewest turns of each valve that bring these levels to the target: {left, right}. */
    public static int[] solve(int[] levels,int[] target){
        int[] best=null;
        for(int a=0;a<LEVELS;a++)for(int b=0;b<LEVELS;b++){
            int w=Math.floorMod(levels[0]+a*VALVE[0][0]+b*VALVE[1][0],LEVELS),e=Math.floorMod(levels[1]+a*VALVE[0][1]+b*VALVE[1][1],LEVELS);
            if(w==target[0]&&e==target[1]&&(best==null||a+b<best[0]+best[1]))best=new int[]{a,b};
        }
        return best;
    }
    /** The valve worth turning next (0 or 1), or -1 when the gate is already open. */
    public static int hint(int[] levels,int[] target){int[] s=solve(levels,target);return s[0]>0?0:s[1]>0?1:-1;}
}
