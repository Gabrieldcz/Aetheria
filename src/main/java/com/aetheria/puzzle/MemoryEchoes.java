package com.aetheria.puzzle;

/**
 * F10, the Echoes of the Seal of Memory (bible: docs/renascimento/PUZZLES.md): six stones in the floor sing a sequence
 * of five; stepping on them in the same order answers it. A wrong stone silences the answer and the stones sing again.
 */
public final class MemoryEchoes {
    public static final int STONES=6,LENGTH=5;
    /** Five stones, never the same one twice in a row. */
    public static int[] sequence(long seed,int turn){
        var r=SealMix.rng(seed,turn,1);int[] s=new int[LENGTH];
        for(int i=0;i<LENGTH;i++){int v;do v=r.nextInt(STONES);while(i>0&&v==s[i-1]);s[i]=v;}
        return s;
    }
    /** The answer after stepping on a stone: one further, or -1 if that was the wrong stone. */
    public static int step(int[] seq,int progress,int stone){return progress<seq.length&&seq[progress]==stone?progress+1:-1;}
    public static boolean done(int[] seq,int progress){return progress>=seq.length;}
    private MemoryEchoes(){}
}
