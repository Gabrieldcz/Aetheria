package com.aetheria.puzzle;

/**
 * F10: a listening puzzle. Each of N controls sounds its own note when touched; the place "echoes" a hidden order of
 * those notes and the players repeat it by ear. The order comes from a seed (the world's and the place's), so it
 * differs between worlds and is never written anywhere. Pure state, so tests can drive it:
 * <ul>
 * <li>a right press advances; the last one solves; a wrong press starts over and counts a failure;</li>
 * <li>a pause longer than {@link #TIMEOUT} ticks also starts over (without counting a failure);</li>
 * <li>escalating help: after {@link #HINT_AFTER} failures the echo also shows which control comes next;</li>
 * <li>never stuck: the order is a full permutation, every control stays usable, and {@link #reset()} is always safe.</li>
 * </ul>
 * Shared by everyone in the room: any player's press counts, so two players solve it together.
 */
public final class EchoSequence {
    public enum Result{PROGRESS,WRONG,SOLVED}
    public static final int TIMEOUT=1200,HINT_AFTER=3;
    private final int[] order;
    private int step,failures;
    private long last=Long.MIN_VALUE/2;

    public EchoSequence(int controls,long seed){order=permutation(controls,seed);}
    /** The hidden order for a seed: a shuffle of 0..n-1 (splitmix-driven Fisher-Yates). */
    public static int[] permutation(int n,long seed){
        int[] p=new int[n];for(int i=0;i<n;i++)p[i]=i;
        long s=seed;
        for(int i=n-1;i>0;i--){s=mix(s+0x9E3779B97F4A7C15L);int j=(int)Math.floorMod(s,(long)(i+1));int t=p[i];p[i]=p[j];p[j]=t;}
        return p;
    }
    private static long mix(long z){z=(z^(z>>>30))*0xBF58476D1CE4E5B9L;z=(z^(z>>>27))*0x94D049BB133111EBL;return z^(z>>>31);}

    public Result press(int control,long now){
        if(now-last>TIMEOUT)step=0;
        last=now;
        if(control==order[step]){
            step++;
            if(step==order.length){step=0;failures=0;return Result.SOLVED;}
            return Result.PROGRESS;
        }
        step=0;failures++;return Result.WRONG;
    }
    public void reset(){step=0;}
    public int step(){return step;}
    public int length(){return order.length;}
    public int failures(){return failures;}
    /** The note the echo plays at position i of the order. */
    public int noteAt(int i){return order[i];}
    /** The control to show during the echo once players have failed enough, or -1 while they have not. */
    public int hint(int i){return failures>=HINT_AFTER?order[i]:-1;}
    /** Pitch of a control's note (four steps of a pentatonic-like scale), for the game's sound pitch. */
    public static float pitch(int control){return new float[]{.6F,.75F,.9F,1.2F,1.5F,1.8F}[Math.floorMod(control,6)];}
    public void restore(int failures){this.failures=Math.max(0,failures);}
}
