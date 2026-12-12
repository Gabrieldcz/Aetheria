package com.aetheria.util;

/**
 * Regras puras por trás da guarda da cidade e do posicionamento dos chefes: o voo real de uma flecha (para que a "linha livre" de
 * um arqueiro seja a linha que a flecha percorre, não a linha de visão), quando um guarda cede uma porta ou desiste de um inimigo que
 * não alcança, como quem anda percebe que está entalado, e como um chefe que não sai do lugar é empurrado de volta ao meio da
 * arena. Sem tipos do Minecraft, então toda regra tem teste unitário; as entidades só fornecem números e agem sobre o resultado.
 */
public final class GuardTactics {
    // ---------------------------------------------------------------- arrows
    /** Uma flecha em voo, como o jogo a integra: a posição avança pela velocidade, depois se aplicam arrasto e gravidade. */
    public static final double ARROW_DRAG=.99,ARROW_GRAVITY=.05;
    /** Altura a somar à mira para que uma flecha desta velocidade caia num alvo a {@code h} blocos (15% acima da queda
     *  no vácuo compensa o arrasto e a velocidade horizontal menor de um tiro elevado). */
    public static double lift(double h,double speed){double ticks=h/Math.max(.1,speed);return .5*ARROW_GRAVITY*ticks*ticks*1.15;}
    /** Velocidade de lançamento {x,y,z} de uma flecha disparada num alvo a (dx,dy,dz) de distância, elevada para compensar a queda. */
    public static double[] launch(double dx,double dy,double dz,double speed){
        double ly=dy+lift(Math.hypot(dx,dz),speed),l=Math.sqrt(dx*dx+ly*ly+dz*dz);
        if(l<1e-6)return new double[]{0,0,0};
        double k=speed/l;return new double[]{dx*k,ly*k,dz*k};
    }
    /**
     * O voo de uma flecha lançada com velocidade {@code v}: seus deslocamentos {x,y,z} a partir da boca do arco, um a cada
     * {@code stride} ticks (o primeiro é a própria boca), até ter percorrido {@code h} blocos sobre o chão ou passarem 60
     * ticks. O arqueiro lança um raio ao longo de cada trecho: essa é a linha que precisa estar livre.
     */
    public static double[][] flight(double[] v,double h,int stride){
        stride=Math.max(1,stride);
        var out=new java.util.ArrayList<double[]>();out.add(new double[]{0,0,0});
        double x=0,y=0,z=0,vx=v[0],vy=v[1],vz=v[2];
        for(int tick=1;tick<=60;tick++){
            x+=vx;y+=vy;z+=vz;vx*=ARROW_DRAG;vy=vy*ARROW_DRAG-ARROW_GRAVITY;vz*=ARROW_DRAG;
            boolean there=Math.hypot(x,z)>=h;
            if(there||tick%stride==0)out.add(new double[]{x,y,z});
            if(there||Math.hypot(vx,vz)<1e-4)break;
        }
        return out.toArray(double[][]::new);
    }
    /** Onde o voo está na mesma distância do alvo: quanto acima (+) ou abaixo (-) do alvo a flecha passa. */
    public static double miss(double[] v,double h,double dy){
        double[][] f=flight(v,h,1);double[] a=f[Math.max(0,f.length-2)],b=f[f.length-1];
        double ha=Math.hypot(a[0],a[2]),hb=Math.hypot(b[0],b[2]);
        double k=hb-ha<1e-9?1:Math.clamp((h-ha)/(hb-ha),0,1);
        return a[1]+(b[1]-a[1])*k-dy;
    }
    /** Depois de tantos tiros sem linha livre, o arqueiro para de se esquivar para o lado e se aproxima para mudar o ângulo. */
    public static final int NO_LINE_CLOSE_IN=3;
    /** Para que lado se desviar em busca de uma linha: um lado, depois o outro, mais largo a cada vez. */
    public static int lineSide(int attempts,int handed){return (attempts&1)==0?handed:-handed;}

    // ---------------------------------------------------------------- um inimigo que não pode ser alcançado
    /** Tentativas (cada uma um segundo sem sair do lugar, com um desvio tentado) antes de um guarda deixar um inimigo para quem
     *  possa alcançá-lo: um espadachim no adarve não fica para sempre no canto olhando um zumbi lá embaixo. */
    public static boolean givesUp(int failures){return failures>=4;}
    /** Ticks em que esse guarda deixa tal inimigo em paz (ele é retomado na hora se atacar o guarda). */
    public static final int SHUN_TICKS=200;
    /**
     * Ticks between a guard starting its swing and the blow landing. The game moves a swung arm over six ticks and
     * deals the damage on the first; a guard's blade lands when the arm is half way through, where it is seen to.
     */
    public static final int BLOW_DELAY=3;
    /**
     * Blocks between the two boxes a blow already swung still reaches: a foe that only leaned back is struck, one that
     * stepped away is not. At 1.4 (measured from the corners of a widened box) a foe walking straight back was struck 14
     * times in 14 (character/DelayedBlowTest, 12/12/2026): a swing starts some .6 apart and three ticks of walking add .65.
     */
    public static final double BLOW_REACH=1;
    /** Horizontal space between two boxes, 0 when they overlap: a reach measured the same way along every bearing. */
    public static double gap(double aMinX,double aMinZ,double aMaxX,double aMaxZ,double bMinX,double bMinZ,double bMaxX,double bMaxZ){
        double dx=Math.max(0,Math.max(aMinX-bMaxX,bMinX-aMaxX)),dz=Math.max(0,Math.max(aMinZ-bMaxZ,bMinZ-aMaxZ));
        return Math.hypot(dx,dz);
    }
    /** Whether a blow reaching {@code reach} blocks from {@code a}'s box (and {@code up} above or below it) meets {@code b}'s. */
    public static boolean reaches(net.minecraft.util.math.Box a,net.minecraft.util.math.Box b,double reach,double up){
        return a.minY-up<b.maxY&&b.minY<a.maxY+up&&gap(a.minX,a.minZ,a.maxX,a.maxZ,b.minX,b.minZ,b.maxX,b.maxZ)<=reach;
    }

    // ---------------------------------------------------------------- andando pelas ruas
    public enum Wedge { NONE, READ, REPATH, JUMP_AHEAD, ABANDON }
    /**
     * O que um cidadão num trecho faz depois de {@code stuck} verificações (uma por segundo) sem progresso: primeiro vê o que está
     * no caminho e contorna ou pula, depois planeja o trecho de novo, depois, sem ninguém olhando, é simplesmente colocado no
     * fim do trecho; se observado, desiste do trecho depois de oito segundos em vez de ficar empurrando a parede.
     */
    public static Wedge wedge(int stuck,boolean unseen){
        if(stuck<=0)return Wedge.NONE;
        if(stuck==1)return Wedge.READ;
        if(stuck==3)return Wedge.REPATH;
        if(stuck>=6&&unseen)return Wedge.JUMP_AHEAD;
        return stuck>=8?Wedge.ABANDON:Wedge.NONE;
    }
    /** Trechos abandonados em sequência do (quase) mesmo ponto antes de um cidadão entalado ser erguido para o chão livre mais próximo. */
    public static final int WEDGED_LEGS=2;
    /** Dois da cidade frente a frente numa passagem estreita: o de id maior espera um instante e deixa o outro passar. */
    public static boolean yields(int mine,int theirs){return mine>theirs;}
    /** Ticks, no máximo, que uma porta fica aberta para quem vem atrás passar (o goal da porta roda a cada tick). */
    public static final int DOOR_HOLD=60;
    /** Ângulos (radianos a partir de "direto para trás", espelhados conforme a mão dominante do guarda) tentados ao recuar de um inimigo. */
    public static final double[] BACK_OFF={0,Math.PI/4,-Math.PI/4,Math.PI/2,-Math.PI/2};

    // ---------------------------------------------------------------- chefes: presos contra um pilar ou num canto
    /**
     * Um passo para um chefe que quer se mover e não sai do lugar: em geral de volta ao meio da arena, desviado um
     * pouco para um lado para que ele saia do pilar ou do canto em vez de deslizar ao longo dele. {x,z} unitário.
     * (hx,hz) é o centro da arena (seu ponto de coleira), (mx,mz) onde o chefe está, (tx,tz) seu alvo.
     */
    public static double[] unwedge(double mx,double mz,double hx,double hz,double tx,double tz,int side){
        double cx=hx-mx,cz=hz-mz,cl=Math.hypot(cx,cz);
        if(cl<1){cx=tx-mx;cz=tz-mz;cl=Math.hypot(cx,cz);} // já está no meio: direto para o alvo então
        if(cl<1e-6){cx=1;cz=0;cl=1;}
        cx/=cl;cz/=cl;
        double a=Math.toRadians(35)*(side>=0?1:-1),c=Math.cos(a),s=Math.sin(a);
        return new double[]{cx*c-cz*s,cx*s+cz*c};
    }
    /** Amostras (uma a cada cinco ticks) de querer se mover e não se mover antes de o chefe ser tratado como entalado: um segundo e meio. */
    public static final int BOSS_STUCK_SAMPLES=6;
    /** Ticks sem linha de visão durante os quais um chefe ainda mantém o alvo com que lutava, em vez de largá-lo
     *  no momento em que ele passa por trás de um pilar. */
    public static final int BOSS_GRUDGE_TICKS=100;
    /** Se um chefe mantém um alvo que no momento não vê: por alguns segundos, enquanto o alvo está vivo e na arena. */
    public static boolean holdsTarget(int unseenTicks,boolean alive,boolean inArena){return alive&&inArena&&unseenTicks<=BOSS_GRUDGE_TICKS;}
    private GuardTactics(){}
}
