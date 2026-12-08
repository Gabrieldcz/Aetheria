package com.aetheria.puzzle;

/**
 * F10, the Vault Lock of the regional vaults (bible: docs/renascimento/PUZZLES.md): four bronze dials by the sealed
 * cellar, six symbols each. In each corner of the hall a stone mark shows a symbol, and the candles on it tell which
 * dial (one candle for the first, from the left). Turning each dial to its corner's symbol opens the cellar.
 */
public final class VaultCombination {
    public static final int DIALS=4,SYMBOLS=6,HINT_AFTER=24;
    public record Deal(int[] answer,int[] start){}
    /** The answer (repeats allowed) and a start with at least two dials off. */
    public static Deal deal(long seed,int turn){
        var r=SealMix.rng(seed,turn,11);int[] a=new int[DIALS],s=new int[DIALS];
        for(int i=0;i<DIALS;i++)a[i]=r.nextInt(SYMBOLS);
        do{for(int i=0;i<DIALS;i++)s[i]=r.nextInt(SYMBOLS);}while(wrong(s,a)<2);
        return new Deal(a,s);
    }
    public static int wrong(int[] dials,int[] answer){int n=0;for(int i=0;i<DIALS;i++)if(dials[i]!=answer[i])n++;return n;}
    /** The first dial still off, or -1. */
    public static int hint(int[] dials,int[] answer){for(int i=0;i<DIALS;i++)if(dials[i]!=answer[i])return i;return -1;}
    /** Turns needed from a dial's symbol to another (dials only turn forward). */
    public static int turns(int from,int to){return ((to-from)%SYMBOLS+SYMBOLS)%SYMBOLS;}
    private VaultCombination(){}
}
