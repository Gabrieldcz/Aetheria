package com.aetheria.util;

/**
 * A forma do Monte Olimpo na dimensão do céu, como funções puras de uma coluna (x, z) em torno da origem: uma montanha
 * flutuante cujo cume plano (onde fica o templo de Zeus) se ergue bem acima das nuvens, encostas com cristas descendo até um
 * sopé gramado, e uma face de baixo rochosa pendurada sobre o vazio. O construtor só assenta uma crosta de poucos blocos de espessura em cada
 * face (mais o que um vizinho íngreme expuser), então a montanha custa uma fração de uma maciça.
 */
public final class SkyMountain {
    /** Piso do cume, o pé das encostas, o raio do platô e o raio da base antes das cristas. */
    public static final int TOP=250,BASE=72,PLATEAU=36,RADIUS=104,BOTTOM_MIN=6,CRUST=4;
    /** A coluna mais externa que o construtor precisa visitar. */
    public static final int EXTENT=(int)Math.ceil(RADIUS*1.27)+2;
    public static final int NONE=Integer.MIN_VALUE;
    /** Width of a terrace ring and the share of it that stays level. */
    static final double BAND=12,LEDGE=.55;

    /** Raio do sopé na direção de (x, z): cristas e ravinas para que a montanha não seja um cone. */
    public static double footRadius(double x,double z){
        double a=Math.atan2(z,x);
        return RADIUS*(1+.14*Math.sin(5*a+1)+.07*Math.sin(9*a+2.3)+.04*Math.sin(17*a+.7));
    }
    /** Altura da superfície da coluna, ou {@link #NONE} fora da montanha. */
    public static int top(int x,int z){
        double r=Math.sqrt((double)x*x+(double)z*z);
        if(r<=PLATEAU)return TOP;
        double foot=footRadius(x,z);if(r>=foot)return NONE;
        double t=(r-PLATEAU)/(foot-PLATEAU);
        // F16, second pass (nota 3: "segue um cone íngreme"): the flank is cut in rings BAND blocks wide; the inner part
        // of each ring stays level at the ring's upper height, a wide terrace, and the outer part drops to the next as a
        // cliff (bare rock with its strata). Steps six blocks high every few blocks read as a cone from afar.
        double band=BAND/(foot-PLATEAU);int k=(int)(t/band);double u=t/band-k,t0=k*band,t1=Math.min(1,(k+1)*band);
        double tt=u<LEDGE?t0:t0+(t1-t0)*(u-LEDGE)/(1-LEDGE);
        // Íngreme sob o cume, suavizando até um sopé manso: (1-t)^2 (1+0.8t).
        double f=(1-tt)*(1-tt)*(1+.8*tt),fs=(1-t)*(1-t)*(1+.8*t);
        double rough=2.2*Math.sin(x*.13+z*.05)*Math.cos(z*.11-x*.04)+1.2*Math.sin((x-z)*.31);
        int y=(int)Math.round(BASE+(TOP-BASE)*f+rough*(1-fs)*.5);
        return Math.min(TOP-1,Math.max(BASE-2,y));
    }
    /** Face de baixo da coluna (o bloco mais baixo), ou {@link #NONE} fora dela. */
    public static int bottom(int x,int z){
        double r=Math.sqrt((double)x*x+(double)z*z);double foot=footRadius(x,z);if(r>=foot)return NONE;
        double k=1-r/foot;
        int y=(int)Math.round(BASE-4-58*Math.pow(k,1.4)+2*Math.sin(x*.21)*Math.cos(z*.17));
        return Math.max(BOTTOM_MIN,Math.min(top(x,z)-1,y));
    }
    /** Bloco mais baixo da crosta de cima: fundo o bastante para que a face de nenhum vizinho mostre um oco. */
    public static int crustFloor(int x,int z,int top){
        int low=top;
        for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){int n=top(x+d[0],z+d[1]);low=Math.min(low,n==NONE?top-CRUST:n);}
        return Math.min(top,low)-CRUST;
    }
    /** Bloco mais alto da crosta de baixo, pela mesma regra vista de baixo. */
    public static int crustCeiling(int x,int z,int bottom){
        int high=bottom;
        for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){int n=bottom(x+d[0],z+d[1]);high=Math.max(high,n==NONE?bottom+CRUST:n);}
        return Math.max(bottom,high)+CRUST;
    }
    /** Inclinação de uma coluna: a maior queda até um vizinho (penhascos ficam com rocha nua, não grama nem neve). */
    public static int drop(int x,int z,int top){
        int d=0;for(int[] o:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){int n=top(x+o[0],z+o[1]);d=Math.max(d,n==NONE?top:top-n);}return d;
    }
    private SkyMountain(){}
}
