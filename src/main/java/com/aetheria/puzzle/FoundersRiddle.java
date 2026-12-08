package com.aetheria.puzzle;

import java.util.Random;

/**
 * F10, the city catacombs' Founders' Riddle (bible: docs/renascimento/PUZZLES.md), pure so tests can drive it. Four
 * founders lie in state, each with the sign of a craft at the head of the tomb (who ploughed, forged, wrote, charted);
 * a sign says in which order the crafts came to the city. Lighting the founders' candles in that order is the answer.
 * Which tomb holds which craft and the order of the crafts change per city and per turn.
 */
public final class FoundersRiddle {
    public static final int FOUNDERS=4,HINT_AFTER=3,WRONG=-1;
    /** The crafts: ploughed, forged, wrote, charted. */
    public static final int PLOUGH=0,FORGE=1,WRITE=2,CHART=3;

    private static Random rng(long seed,int turn,long salt){
        long z=seed*0x9E3779B97F4A7C15L+turn*0x632BE59BD9B4E019L+salt;
        z=(z^(z>>>30))*0xBF58476D1CE4E5B9L;z=(z^(z>>>27))*0x94D049BB133111EBL;return new Random(z^(z>>>31));
    }
    private static int[] shuffled(Random r){int[] p={0,1,2,3};for(int i=p.length-1;i>0;i--){int j=r.nextInt(i+1),t=p[i];p[i]=p[j];p[j]=t;}return p;}
    /** The craft shown at each tomb. */
    public static int[] crafts(long seed,int turn){return shuffled(rng(seed,turn,41));}
    /** The crafts in the order they came to the city (what the sign lists). */
    public static int[] arrival(long seed,int turn){return shuffled(rng(seed,turn,59));}
    /** The tombs in the order their candles must be lit. */
    public static int[] tombs(long seed,int turn){
        int[] c=crafts(seed,turn),a=arrival(seed,turn),t=new int[FOUNDERS];
        for(int k=0;k<FOUNDERS;k++)for(int i=0;i<FOUNDERS;i++)if(c[i]==a[k])t[k]=i;
        return t;
    }
    /** Lighting a tomb with `done` already right: the new count, FOUNDERS when solved, or WRONG. */
    public static int light(long seed,int turn,int done,int tomb){return done>=0&&done<FOUNDERS&&tombs(seed,turn)[done]==tomb?done+1:WRONG;}
    private FoundersRiddle(){}
}
