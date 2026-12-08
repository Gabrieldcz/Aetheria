package com.aetheria.puzzle;

/**
 * F10, the Five Voices of the Convergence (bible: docs/renascimento/PUZZLES.md): five pedestals, one per seal
 * (1 Memória .. 5 Vazio), struck in this world's order. Each of the other five sanctuaries, when its trial is answered,
 * tells which place its own voice takes. The order is per world (not per turn), so clues stay true.
 */
public final class ConvergenceVoices {
    public static final int VOICES=5,HINT_AFTER=3;
    /** The seals (1..5) in the order they must be struck. */
    public static int[] order(long worldSeed){
        var r=SealMix.rng(worldSeed,0,6);int[] o={1,2,3,4,5};
        for(int i=o.length-1;i>0;i--){int j=r.nextInt(i+1);int t=o[i];o[i]=o[j];o[j]=t;}
        return o;
    }
    /** The place (1..5) a seal's voice takes. */
    public static int place(long worldSeed,int seal){int[] o=order(worldSeed);for(int i=0;i<VOICES;i++)if(o[i]==seal)return i+1;throw new IllegalArgumentException("seal "+seal);}
    /** The answer after striking a pedestal: one further, or -1 if wrong. */
    public static int strike(long worldSeed,int progress,int seal){int[] o=order(worldSeed);return progress<VOICES&&o[progress]==seal?progress+1:-1;}
    private ConvergenceVoices(){}
}
