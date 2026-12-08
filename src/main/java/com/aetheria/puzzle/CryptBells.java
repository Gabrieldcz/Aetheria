package com.aetheria.puzzle;

import java.util.Random;

/**
 * F10, the Forgotten Crypt's two bell puzzles (bible: docs/renascimento/PUZZLES.md), pure so tests can drive them.
 *
 * The Bellringer's Count: the great bell tolls a number of times; four tombs carry 1 to 4 candles; lighting the tomb
 * with as many candles as tolls is the answer. The Tuned Bells: four small bells sing four notes at least three
 * semitones apart; ringing them from the deepest to the highest is the answer.
 */
public final class CryptBells {
    public static final int TOMBS=4,BELLS=4,HINT_AFTER=3,MIN_GAP=3;
    /** Ring result: the bell was wrong and the scale starts over. */
    public static final int WRONG=-1;

    /** java.util.Random's first draw barely moves between nearby seeds, so the seed is stirred first (SplitMix64). */
    private static Random rng(long seed,int turn,long salt){
        long z=seed*0x9E3779B97F4A7C15L+turn*0x632BE59BD9B4E019L+salt;
        z=(z^(z>>>30))*0xBF58476D1CE4E5B9L;z=(z^(z>>>27))*0x94D049BB133111EBL;return new Random(z^(z>>>31));
    }
    /** How many times the great bell tolls: 1 to 4. */
    public static int tolls(long seed,int turn){return 1+rng(seed,turn,11).nextInt(TOMBS);}
    /** Candles on each of the four tombs: 1 to 4, each count once. */
    public static int[] candles(long seed,int turn){
        int[] c={1,2,3,4};var r=rng(seed,turn,23);
        for(int i=c.length-1;i>0;i--){int j=r.nextInt(i+1),t=c[i];c[i]=c[j];c[j]=t;}
        return c;
    }
    /** The tomb that holds as many candles as the bell tolls. */
    public static int rightTomb(long seed,int turn){int[] c=candles(seed,turn);int k=tolls(seed,turn);for(int i=0;i<c.length;i++)if(c[i]==k)return i;throw new IllegalStateException();}

    /** Semitones (0..24, 12 = the bell's own pitch) each bell sings: distinct, at least MIN_GAP apart, shuffled. */
    public static int[] notes(long seed,int turn){
        var r=rng(seed,turn,37);int[] n=new int[BELLS];n[0]=r.nextInt(7);
        for(int i=1;i<BELLS;i++)n[i]=n[i-1]+MIN_GAP+r.nextInt(3);
        for(int i=n.length-1;i>0;i--){int j=r.nextInt(i+1),t=n[i];n[i]=n[j];n[j]=t;}
        return n;
    }
    /** The pitch Minecraft plays a note at. */
    public static float pitch(int semitone){return (float)Math.pow(2,(semitone-12)/12.0);}
    /** The bells from the deepest note to the highest. */
    public static int[] order(int[] notes){
        Integer[] idx=new Integer[notes.length];for(int i=0;i<idx.length;i++)idx[i]=i;
        java.util.Arrays.sort(idx,(a,b)->Integer.compare(notes[a],notes[b]));
        int[] o=new int[idx.length];for(int i=0;i<o.length;i++)o[i]=idx[i];return o;
    }
    /** Ringing a bell with `done` bells already right: the new count, BELLS when solved, or WRONG. */
    public static int ring(int[] notes,int done,int bell){return done>=0&&done<BELLS&&order(notes)[done]==bell?done+1:WRONG;}
    private CryptBells(){}
}
