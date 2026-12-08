package com.aetheria.puzzle;

/**
 * F10: the Lunar Archive's ring of moons. Five tiles in a ring each show a phase (0 new, 1 crescent, 2 half,
 * 3 full); touching one waxes it and its two neighbours by one phase, a full moon waning back to new. The archive opens
 * when every tile is full. The start comes from a few seeded touches away from "all full", so it is always solvable;
 * the ring's matrix is invertible modulo 4 (modulo 2, 1+x+x^4 shares no factor with x^5-1; with six tiles it would
 * not, as 1+w+w^2=0 for a cube root of unity), so every state can be solved, and {@link #solve} finds the fewest
 * touches by trying all 4^5 combinations.
 */
public final class MoonRing {
    public static final int TILES=5,PHASES=4,FULL=3,HINT_AFTER=12;
    private MoonRing(){}
    public static int[] touch(int[] ring,int i){
        int[] out=ring.clone();
        for(int d=-1;d<=1;d++){int k=Math.floorMod(i+d,TILES);out[k]=(out[k]+1)%PHASES;}
        return out;
    }
    public static boolean solved(int[] ring){for(int p:ring)if(p!=FULL)return false;return true;}
    /** A start two or three touches away from all full (different per seed and turn), never already solved. */
    public static int[] scramble(long seed,int turn){
        int[] ring=new int[TILES];java.util.Arrays.fill(ring,FULL);
        int[] order=EchoSequence.permutation(TILES,seed*0x9E3779B97F4A7C15L+turn);
        int touches=2+(int)Math.floorMod(seed+turn,2L);
        for(int k=0;k<touches;k++)ring=touch(ring,order[k]);
        return ring;
    }
    /** How many times to touch each tile (0..3) to fill every moon, with the fewest touches in all. */
    public static int[] solve(int[] ring){
        int[] best=null;int bestSum=Integer.MAX_VALUE;
        for(int code=0;code<1<<(2*TILES);code++){
            int[] n=new int[TILES];int sum=0;for(int i=0;i<TILES;i++){n[i]=code>>(2*i)&3;sum+=n[i];}
            if(sum>=bestSum)continue;
            boolean ok=true;for(int k=0;k<TILES&&ok;k++){int v=ring[k]+n[Math.floorMod(k-1,TILES)]+n[k]+n[(k+1)%TILES];ok=v%PHASES==FULL;}
            if(ok){best=n;bestSum=sum;}
        }
        return best;
    }
    /** The tile worth touching next, or -1 when every moon is already full. */
    public static int hint(int[] ring){int[] n=solve(ring);for(int i=0;i<TILES;i++)if(n[i]>0)return i;return -1;}
}
