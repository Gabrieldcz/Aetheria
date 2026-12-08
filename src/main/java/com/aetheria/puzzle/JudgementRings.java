package com.aetheria.puzzle;

import java.util.Random;

/**
 * F10, the Judgement of the Three in the Cidadela de Asfódelo (bible: docs/renascimento/PUZZLES.md), pure so tests can
 * drive it: three rings of eight stones on the hall floor, one per judge (Minos, Radamanto, Éaco), each with a light
 * that sits on one stone and a gold stone, its sentence. Touching a judge's seal moves that judge's light one stone
 * clockwise and the next judge's two stones (Minos pushes Radamanto, Radamanto Éaco, Éaco Minos). Every light on its
 * gold is the verdict. The coupling has determinant 9, a unit mod 8, so every start has exactly one answer in counts.
 */
public final class JudgementRings {
    public static final int RINGS=3,STONES=8,HINT_AFTER=16;
    public record Deal(int[] start,int[] target){}

    /** The lights after touching a seal. */
    public static int[] touch(int[] lights,int seal){
        int[] out=lights.clone();out[seal]=(out[seal]+1)%STONES;int next=(seal+1)%RINGS;out[next]=(out[next]+2)%STONES;return out;
    }
    public static boolean solved(int[] lights,int[] target){for(int i=0;i<RINGS;i++)if(lights[i]!=target[i])return false;return true;}
    /** How many times to touch each seal (0..7) to bring the lights home. */
    public static int[] solve(int[] lights,int[] target){
        for(int a=0;a<STONES;a++)for(int b=0;b<STONES;b++)for(int c=0;c<STONES;c++){
            int[] p={a,b,c};int[] l=lights.clone();
            for(int s=0;s<RINGS;s++)for(int k=0;k<p[s];k++)l=touch(l,s);
            if(solved(l,target))return p;
        }
        throw new IllegalStateException("no answer: the coupling should always have one");
    }
    /** A seal worth touching next, or -1 when solved. */
    public static int hint(int[] lights,int[] target){int[] p=solve(lights,target);for(int s=0;s<RINGS;s++)if(p[s]>0)return s;return -1;}

    private static Random rng(long seed,int turn){
        long z=seed*0x9E3779B97F4A7C15L+turn*0xD1B54A32D192ED03L+29;
        z=(z^(z>>>30))*0xBF58476D1CE4E5B9L;z=(z^(z>>>27))*0x94D049BB133111EBL;return new Random(z^(z>>>31));
    }
    /** A new deal: lights and gold anywhere, as long as the answer takes 5 to 14 touches. */
    public static Deal deal(long seed,int turn){
        var r=rng(seed,turn);
        while(true){
            int[] start=new int[RINGS],target=new int[RINGS];
            for(int i=0;i<RINGS;i++){start[i]=r.nextInt(STONES);target[i]=r.nextInt(STONES);}
            int[] p=solve(start,target);int n=p[0]+p[1]+p[2];
            if(n>=5&&n<=14)return new Deal(start,target);
        }
    }
    private JudgementRings(){}
}
