package com.aetheria.puzzle;

import java.util.Random;

/**
 * F10, the Minotaur arena's Bull's Floor (bible: docs/renascimento/PUZZLES.md), pure so tests can drive it: nine copper
 * stones in a 3x3 grid; stepping on one turns it and its four neighbours (lit to dark, dark to lit); the goal is every
 * stone lit. The 3x3 game has exactly one set of stones that solves any state, so nothing ever gets stuck.
 */
public final class GridLights {
    public static final int SIDE=3,STONES=SIDE*SIDE,ALL=(1<<STONES)-1,HINT_AFTER=14;

    /** The mask of stones one step turns. */
    public static int pattern(int i){
        int x=i%SIDE,z=i/SIDE,m=1<<i;
        if(x>0)m|=1<<(i-1);if(x<SIDE-1)m|=1<<(i+1);if(z>0)m|=1<<(i-SIDE);if(z<SIDE-1)m|=1<<(i+SIDE);
        return m;
    }
    public static int step(int lit,int i){return lit^pattern(i);}
    public static boolean solved(int lit){return lit==ALL;}
    /** The fewest stones to step on (each at most once, any order) to light everything, as a mask. */
    public static int solve(int lit){
        int best=-1;
        for(int s=0;s<=ALL;s++){int l=lit;for(int i=0;i<STONES;i++)if((s>>i&1)!=0)l=step(l,i);
            if(l==ALL&&(best<0||Integer.bitCount(s)<Integer.bitCount(best)))best=s;}
        return best;
    }
    /** A stone worth stepping on next, or -1 when solved. */
    public static int hint(int lit){int s=solve(lit);return s<=0?-1:Integer.numberOfTrailingZeros(s);}
    /** A starting floor three or four steps from all lit, different per arena and turn. */
    public static int scramble(long seed,int turn){
        long z=seed*0x9E3779B97F4A7C15L+turn*0x632BE59BD9B4E019L+71;
        z=(z^(z>>>30))*0xBF58476D1CE4E5B9L;z=(z^(z>>>27))*0x94D049BB133111EBL;var r=new Random(z^(z>>>31));
        int lit=ALL,steps=3+r.nextInt(2),done=0;
        while(Integer.bitCount(done)<steps){int i=r.nextInt(STONES);if((done>>i&1)!=0)continue;done|=1<<i;lit=step(lit,i);}
        return lit;
    }
    private GridLights(){}
}
