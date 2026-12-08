package com.aetheria.puzzle;

/**
 * F10, the Embers of the Seal of Ash (bible: docs/renascimento/PUZZLES.md): eight braziers round the arena's rim.
 * Touching one turns it and its two neighbours (lit goes out, out lights). All eight lit answers it. With eight (not a
 * multiple of three) every start has exactly one answer, so the ring never locks. Bit i = brazier i lit.
 */
public final class RingEmbers {
    public static final int N=8,ALL=(1<<N)-1,HINT_AFTER=12;
    public static int touch(int lit,int i){int m=(1<<i)|(1<<((i+1)%N))|(1<<((i+N-1)%N));return (lit^m)&ALL;}
    /** The braziers to touch (a bit set) to light them all. */
    public static int solve(int lit){for(int s=0;s<=ALL;s++){int l=lit;for(int i=0;i<N;i++)if((s>>i&1)==1)l=touch(l,i);if(l==ALL)return s;}throw new IllegalStateException();}
    public static int hint(int lit){int s=solve(lit);return s==0?-1:Integer.numberOfTrailingZeros(s);}
    /** A start whose answer takes 3 to 5 touches. */
    public static int deal(long seed,int turn){var r=SealMix.rng(seed,turn,2);while(true){int l=r.nextInt(ALL+1);int n=Integer.bitCount(solve(l));if(n>=3&&n<=5)return l;}}
    private RingEmbers(){}
}
