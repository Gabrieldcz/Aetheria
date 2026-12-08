package com.aetheria.puzzle;

/**
 * F10: the two puzzles of the Tártaro's clock floor (underworld/TartarusDial). Pure geometry and rules:
 * <ul>
 * <li>the twelve hour stones stand at radius {@link #STONE_RADIUS} at angles of 30°; {@link #stone} tells which one a
 *     block belongs to;</li>
 * <li>"the hours Cronos hears": two hands drawn on the floor (seeded, never the same hour) point at two stones; strike
 *     the short hand's stone, then the long hand's;</li>
 * <li>"the fires of the hourglass": four stones ({@link #FIRES}) lose their fire one by one in an order
 *     that changes with every turn of the hourglass; strike them again in that order before the sand runs out.</li>
 * </ul>
 */
public final class DialRules {
    public static final int STONE_RADIUS=17,SHORT_HAND=8,LONG_HAND=15,HOURGLASS=3;
    /** The stones whose fires the hourglass puts out: the four between the cardinal hours (hour 3 lies inside the hourglass). */
    public static final int[] FIRES={1,5,7,11};
    public static boolean isFire(int hour){for(int f:FIRES)if(f==hour)return true;return false;}
    private DialRules(){}
    public static int[] stoneXZ(int hour){double a=hour*Math.PI/6;return new int[]{(int)Math.round(Math.cos(a)*STONE_RADIUS),(int)Math.round(Math.sin(a)*STONE_RADIUS)};}
    /** Height of an hour stone's top (the campfire sits one above): the four cardinal ones are taller. */
    public static int top(int hour){return hour%3==0?6:4;}
    /** The hour stone a block at (dx, dz) from the dial's centre belongs to, or -1. */
    public static int stone(int dx,int dz){
        for(int h=0;h<12;h++){int[] s=stoneXZ(h);if(s[0]==dx&&s[1]==dz)return h;}
        return -1;
    }
    /** The hours the two hands point at: {short, long}, distinct, never the hourglass's hour. */
    public static int[] hands(long seed){
        int[] p=EchoSequence.permutation(12,seed);int[] out=new int[2];int k=0;
        for(int h:p){if(h==HOURGLASS)continue;out[k++]=h;if(k==2)break;}
        return out;
    }
    /** Floor cells of a hand pointing at an hour, from just outside the centre to its length. */
    public static java.util.List<int[]> hand(int hour,int length){
        var out=new java.util.ArrayList<int[]>();double a=hour*Math.PI/6;
        for(double t=2.5;t<=length;t+=.5){int x=(int)Math.round(Math.cos(a)*t),z=(int)Math.round(Math.sin(a)*t);
            if(out.isEmpty()||out.get(out.size()-1)[0]!=x||out.get(out.size()-1)[1]!=z)out.add(new int[]{x,z});}
        return out;
    }
    /** The order the four fire stones lose their fire on the n-th turn of the hourglass. */
    public static int[] fireOrder(long seed,int turn){
        int[] p=EchoSequence.permutation(4,seed*31+turn*0x9E3779B97F4A7C15L);for(int i=0;i<4;i++)p[i]=FIRES[p[i]];return p;
    }
}
