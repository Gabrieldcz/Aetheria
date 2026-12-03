package com.aetheria.util;

/**
 * Decisões puras por trás das criaturas, dragões e chefes do mod: a que distância ficar, quando circular, recuar ou fugir, qual
 * golpe combina com o momento, para onde a presa foge. Sem tipos do Minecraft, então toda regra tem teste unitário; as entidades só fornecem
 * distâncias e frações e agem sobre o resultado, algumas vezes por segundo em vez de a cada tick.
 */
public final class Tactics {
    // ---------------------------------------------------------------- arquétipos de criaturas
    /** Brigões mordem e arranham, saltadores pulam da média distância, conjuradores lançam projéteis, controladores de área golpeiam um círculo no alvo. */
    public enum Role { BRAWLER, POUNCER, CASTER, ZONER }
    public static Role role(String ability){
        return switch(ability){
            case "arcane","feathers","fire","frost" -> Role.CASTER;
            case "leap","charge","burrow" -> Role.POUNCER;
            case "quake","gaze","gust","mist","tide","roots" -> Role.ZONER;
            default -> Role.BRAWLER;
        };
    }
    /** A faixa de distância que um papel gosta de manter enquanto sua conjuração recarrega. */
    public static double minRange(Role r){return switch(r){case CASTER->7;case POUNCER->4.5;case ZONER->2.5;default->0;};}
    public static double maxRange(Role r){return switch(r){case CASTER->13;case POUNCER->8.5;case ZONER->6;default->2.5;};}
    /** Se vale lançar daqui uma conjuração pronta: um salto precisa de espaço para cair, projéteis precisam de alcance, um esmagamento precisa estar perto. */
    public static boolean castFits(Role r,double dist){
        return switch(r){case CASTER->dist>=3.5&&dist<=20;case POUNCER->dist>=3&&dist<=10;case ZONER->dist<=14;default->dist<=6;};
    }

    public enum Stance { PRESS, STRAFE, KITE, RETREAT }
    /**
     * O que uma criatura faz neste compasso. hp e targetHp são frações da vida máxima; allies conta companheiros de matilha no mesmo
     * alvo; meleeReady diz que a mordida já se recuperou (um brigão dança em volta da presa entre as mordidas em vez de
     * ficar parado na cara dela).
     */
    public static Stance stance(Role role,double dist,float hp,float targetHp,int allies,boolean elite,boolean meleeReady){
        return stance(role,dist,hp,targetHp,allies,elite,meleeReady,true);
    }
    /**
     * The same, knowing whether its leap is about to be ready ({@code castSoon}). A pouncer only keeps its distance
     * while a leap is coming: the rest of the time it is in its prey's face biting like any brawler, instead of
     * circling out of reach for the whole of its cooldown.
     */
    public static Stance stance(Role role,double dist,float hp,float targetHp,int allies,boolean elite,boolean meleeReady,boolean castSoon){
        if(!elite&&(hp<.15F||hp<.3F&&allies==0&&hp<targetHp))return Stance.RETREAT;
        if(targetHp<.25F&&hp>targetHp)return Stance.PRESS; // sente cheiro de sangue
        return switch(role){
            case CASTER -> dist<minRange(role)-2?Stance.KITE:dist>maxRange(role)?Stance.PRESS:Stance.STRAFE;
            case POUNCER -> dist>maxRange(role)||dist<3||!castSoon?Stance.PRESS:Stance.STRAFE;
            case ZONER -> dist>maxRange(role)||meleeReady?Stance.PRESS:Stance.STRAFE;
            default -> !meleeReady&&dist<3.5?Stance.STRAFE:Stance.PRESS;
        };
    }
    /** Depois de começar a fugir, continua fugindo até se recuperar ou até ter usado o esconderijo por tempo suficiente; aí volta a lutar. */
    public static boolean keepRetreating(int ticks,float hp){return ticks<60||ticks<200&&hp<.45F;}

    /** Ângulo de aproximação (radianos, a partir da linha reta) do membro da matilha {@code slot}: 0, +55°, -55°, +110°, -110°... */
    public static double flankAngle(int slot,int count){
        if(count<=1||slot<=0)return 0;
        int k=(slot+1)/2;double side=slot%2==1?1:-1;
        return side*Math.min(Math.PI*.8,k*Math.toRadians(55));
    }
    /** Um ponto {x,z} no raio r em volta de (tx,tz), girado {@code step} radianos a partir da direção de quem se move, para o lado +1 ou -1. */
    public static double[] orbit(double tx,double tz,double mx,double mz,double r,double step,int side){
        double a=Math.atan2(mz-tz,mx-tx)+step*side;
        return new double[]{tx+Math.cos(a)*r,tz+Math.sin(a)*r};
    }
    /** O ponto {x,z} à distância r de (tx,tz) ao longo da direção (alvo para quem se move) girada por {@code angle}: uma aproximação pelo flanco. */
    public static double[] around(double tx,double tz,double mx,double mz,double r,double angle){return orbit(tx,tz,mx,mz,r,angle,1);}

    // ---------------------------------------------------------------- dodging
    /** Aproximação máxima de um tiro em linha reta (p, velocidade v por tick) ao ponto m: {distância, ticks até lá}. */
    public static double[] closestApproach(double px,double py,double pz,double vx,double vy,double vz,double mx,double my,double mz){
        double rx=mx-px,ry=my-py,rz=mz-pz,vv=vx*vx+vy*vy+vz*vz;
        if(vv<1e-6)return new double[]{Math.sqrt(rx*rx+ry*ry+rz*rz),0};
        double t=Math.max(0,(rx*vx+ry*vy+rz*vz)/vv),dx=rx-vx*t,dy=ry-vy*t,dz=rz-vz*t;
        return new double[]{Math.sqrt(dx*dx+dy*dy+dz*dz),t};
    }
    /** A player's shot faster than this (blocks a tick) is not seen coming; one nearer than this many ticks leaves no time to move. */
    public static final double DODGE_SPEED=1.7;
    public static final int DODGE_REACT=5;
    /**
     * The one rule for getting out of the way of a player's shot, whatever the shot is (a thrown rock, an arrow, a bolt
     * of a spell): the chance that a mover of readiness {@code base} sidesteps a shot it has just noticed. Nothing is
     * dodged that the mover is not facing, that flies too fast to read, or that is already upon it; the farther off
     * the shot is noticed, the better the chance, up to {@code base} from thirteen ticks out. The roll is made once
     * for each shot, never once a tick.
     */
    public static double dodgeChance(double base,double speed,double ticksToArrive,boolean facing){
        if(!facing||speed>DODGE_SPEED||ticksToArrive<DODGE_REACT)return 0;
        return Math.clamp(base,0,1)*Math.min(1,(ticksToArrive-DODGE_REACT+1)/9.0);
    }
    /** Um tiro que vai passar a menos de {@code radius} em breve, mas não tão em breve que uma esquiva seja inútil. */
    public static boolean incoming(double[] approach,double radius){return approach[0]<radius&&approach[1]>=2&&approach[1]<=24;}
    /** Esquiva lateral unitária {x,z} cruzando um tiro que voa ao longo de (vx,vz), para o lado em que quem se move (deslocado rx,rz do atirador) já pende. */
    public static double[] sidestep(double vx,double vz,double rx,double rz){
        double l=Math.hypot(vx,vz);if(l<1e-6)return new double[]{1,0};
        double px=-vz/l,pz=vx/l;
        return px*rx+pz*rz>=0?new double[]{px,pz}:new double[]{-px,-pz};
    }
    /** Um arco, besta ou tridente puxado e apontado para o mob: vetor de visão · direção até ele, e há quanto tempo está puxado. */
    public static boolean aimedAt(double dot,int drawTicks){return dot>.965&&drawTicks>=8;}

    // ---------------------------------------------------------------- desentalar, vigiar o alvo
    /** Alimentado a cada poucos ticks enquanto um mob tenta se mover; avisa quando ele não saiu do lugar por {@code limit} amostras. */
    public static final class Stuck {
        private double x=Double.NaN,z;private int still;
        public boolean sample(double nx,double nz,boolean moving,int limit){
            if(!moving||Double.isNaN(x)||(nx-x)*(nx-x)+(nz-z)*(nz-z)>.36){still=0;x=nx;z=nz;return false;}
            return ++still>=limit;
        }
        public void reset(){still=0;x=Double.NaN;}
        public int samples(){return still;}
    }
    /** Há quanto tempo (em ticks alimentados) o alvo vigiado ficou a até um bloco e meio de um mesmo ponto. */
    public static final class Stillness {
        private double x=Double.NaN,y,z;private int ticks;
        public int update(double nx,double ny,double nz,int dt){
            if(Double.isNaN(x)||(nx-x)*(nx-x)+(ny-y)*(ny-y)+(nz-z)*(nz-z)>2.25){x=nx;y=ny;z=nz;ticks=0;}else ticks+=dt;
            return ticks;
        }
        public int ticks(){return ticks;}
        public void reset(){x=Double.NaN;ticks=0;}
    }
    /** Ficar parado num ponto por tanto tempo é um convite. */
    public static final int CAMPING=50;
    /** Amostras (uma a cada cinco ticks) que um mob perseguindo pode passar sem sair do lugar antes de tentar outra coisa: um segundo, não dois. */
    public static final int STUCK_SAMPLES=4;

    // ---------------------------------------------------------------- a mordida: acompanhar, se comprometer, investir
    /** Um golpe em três atos: a primeira metade ainda segue a presa, a segunda metade se compromete com uma linha, e uma presa
     *  que escapou de vez encerra o golpe antes, em vez de deixar o mob mordendo o ar no lugar. */
    public enum Windup { TRACK, COMMIT, CANCEL }
    /** Blocos além do alcance a partir dos quais um mob já armado desiste do golpe e volta a perseguir. */
    public static final double WINDUP_ESCAPE=3.5;
    public static Windup windup(int elapsed,int total,double gap){
        if(gap>WINDUP_ESCAPE)return Windup.CANCEL;
        return elapsed*2<total?Windup.TRACK:Windup.COMMIT;
    }
    /** Alcance de um corpo além da própria caixa: pescoços longos, chifres e patas grandes crescem com o animal (o .83 do vanilla para um lobo). */
    public static double meleeReach(double width){return .83+Math.clamp((width-1)*.3,0,1.1);}
    /** The same gap for a body whose reach was measured on its own model (tools/renascimento_attacks.py). */
    public static double meleeGap(double centreDist,double width,double targetWidth,double reach){return centreDist-(width/2+targetWidth/2+reach);}
    // ---------------------------------------------------------------- casts that follow a walking target
    /** Blocks a tick: a cast is led no faster than this, so a walk is caught and a sprint or a turn still gets clear. */
    public static final double LEAD_WALK=.25;
    /** How far {x,z} a target moving at (vx,vz) blocks a tick is led over {@code ticks}, at most at a walk. */
    public static double[] lead(double vx,double vz,double ticks,double cap){
        double speed=Math.hypot(vx,vz);if(speed<.02||ticks<=0)return new double[]{0,0};
        double k=Math.min(1,cap/speed)*ticks;return new double[]{vx*k,vz*k};
    }
    public enum Cast { BOLT, LEAP, ZONE }
    /**
     * Ticks at the end of a cast's warning in which its mark no longer moves: what is drawn on the ground then is what
     * gets hit. Before that the caster is still taking aim and the mark follows its prey. A bolt has its flight on top
     * of this, a leap its time in the air; a circle is the whole blow, so it is held longest.
     */
    public static int commit(Cast kind){return switch(kind){case BOLT->10;case LEAP->12;default->18;};}
    /** How much of the prey's walk the mark is led by: a bolt all of it, a leap most, a circle a third (walking on is hit, sprinting through gets out). */
    public static double leadShare(Cast kind){return switch(kind){case BOLT->1;case LEAP->.7;default->.35;};}
    /**
     * The push a fin gets per tick. Out of a fight {@link #FIN_CALM}, the drift of a grazing fish. Hunting or fleeing
     * it gets {@link #FIN_PUSH}: with the game's drag of .9 in water a swimmer of ordinary speed settles near four
     * blocks a second, faster than a player swims and slower than one sprint-swims, instead of the one block a
     * second at which a shark could not reach somebody standing still in its own water.
     */
    public static final float FIN_CALM=.025F,FIN_PUSH=.08F;
    /** Blocos entre a borda do alcance de um mob e sua presa, negativo quando já está dentro. {@code centreDist} é horizontal. */
    public static double meleeGap(double centreDist,double width,double targetWidth){return centreDist-(width/2+targetWidth/2+meleeReach(width));}
    /** Quanto um mob se lança para a frente no tick do golpe para cobrir um vão pequeno: um passo para trás é pego, uma esquiva de verdade
     *  não. 0 quando já está no alcance, ou quando a presa está mais longe que a investida. */
    public static double lunge(double gap,double width,boolean pouncer){
        double max=Math.min(2.4,(pouncer?1.5:1)+width*.35);
        return gap<=0||gap>max?0:gap+.25;
    }
    /** Se o golpe acerta: dentro do alcance (com uma pequena tolerância), do lado com que o mob se comprometeu (ou colado
     *  nele), e nem numa borda acima da cabeça nem muito abaixo dos pés. {@code dot} é a direção comprometida · direção
     *  até a presa, ambas no plano; {@code dy} é pés da presa menos pés do mob. */
    public static boolean meleeLands(double gap,double dot,double dy,double height){
        if(dy>height+.6||dy<-(1.6+height*.25))return false;
        return gap<=.2&&(dot>=-.15||gap<-.7);
    }

    // ---------------------------------------------------------------- memória da presa que quebrou a linha de visão
    /**
     * O que um caçador sabe de uma presa que já não vê. Vai até o último lugar onde a viu, depois fareja ao longo
     * da direção em que a presa corria, e desiste quando o rastro esfriou por sete segundos: nunca lê a posição real.
     */
    public static final class Memory {
        public enum State { SEEN, TRACKING, SEARCHING, LOST }
        public static final int SEARCH_TICKS=140;
        private double x=Double.NaN,y,z,hx,hz;private int unseen;private boolean reached;
        public State update(boolean sees,double tx,double ty,double tz,int dt){
            if(sees){
                if(!Double.isNaN(x)&&unseen==0){double dx=tx-x,dz=tz-z,l=Math.hypot(dx,dz);if(l>.05){hx=hx*.5+dx/l*.5;hz=hz*.5+dz/l*.5;}}
                x=tx;y=ty;z=tz;unseen=0;reached=false;return State.SEEN;
            }
            if(Double.isNaN(x))return State.LOST;
            unseen+=Math.max(1,dt);return state();
        }
        public State state(){return Double.isNaN(x)?State.LOST:unseen==0?State.SEEN:unseen>SEARCH_TICKS?State.LOST:reached?State.SEARCHING:State.TRACKING;}
        /** O caçador está onde viu a presa pela última vez e continua sem ver nada: daqui em diante, ele procura. */
        public void arrived(){reached=true;}
        public boolean known(){return !Double.isNaN(x);}
        public int unseen(){return unseen;}
        /** Para onde ir: o último avistamento, ou (já lá) alguns blocos adiante na direção da presa, abertos em leque pela posição na matilha
         *  para que a matilha varra os dois lados da esquina em vez de fazer fila por ela. {x, y, z}. */
        public double[] goal(int slot){
            if(!reached)return new double[]{x,y,z};
            double l=Math.hypot(hx,hz),ax,az;
            if(l<.2){double a=slot*2.4+.6;ax=Math.cos(a);az=Math.sin(a);}else{ax=hx/l;az=hz/l;}
            double turn=flankAngle(slot,slot+2)*.7,c=Math.cos(turn),s=Math.sin(turn);
            return new double[]{x+(ax*c-az*s)*6,y,z+(ax*s+az*c)*6};
        }
        public void reset(){x=Double.NaN;unseen=0;reached=false;hx=hz=0;}
    }

    // ---------------------------------------------------------------- perigos sob os pés
    /** O ponto {x,z} logo fora de um círculo de perigo, direto para fora de onde o mob está; do centro exato ele sai
     *  em direção a (px,pz), em geral para longe de quem o conjurou. */
    public static double[] exitPoint(double mx,double mz,double cx,double cz,double radius,double margin,double px,double pz){
        double dx=mx-cx,dz=mz-cz,l=Math.hypot(dx,dz);
        if(l<.3){dx=cx-px;dz=cz-pz;l=Math.hypot(dx,dz);if(l<1e-6){dx=1;dz=0;l=1;}}
        double k=(radius+margin)/l;return new double[]{cx+dx*k,cz+dz*k};
    }
    /** Se deve sair agora de uma poça em chamas, de uma nuvem de ácido ou de um leito de espinhos. Nunca no meio de um
     *  golpe; os irracionais ficam; um chefe só se incomoda depois de ficar nela por um tempo. */
    public static boolean leavesHazard(boolean mindless,boolean committed,boolean boss,int ticksInside){
        if(mindless||committed)return false;
        return ticksInside>=(boss?40:5);
    }
    /** Um círculo avisado (a marca de um meteoro, um raio) é lido pelos espertos e por um em cada três dos demais. */
    public static boolean readsTelegraph(boolean elite,Role role,int id,int zone){return elite||role==Role.CASTER||Math.floorMod(id*31+zone,8)<3;}

    // ---------------------------------------------------------------- obstáculos, paredes conjuradas e o inalcançável
    /** Ângulos (radianos a partir da linha reta até o objetivo) tentados em ordem quando o caminho à frente está fechado: ±45°, ±90°, ±135°,
     *  o lado sugerido primeiro. */
    public static double[] detours(int side){
        double s=side>=0?1:-1;
        return new double[]{s*Math.PI/4,-s*Math.PI/4,s*Math.PI/2,-s*Math.PI/2,s*Math.PI*.75,-s*Math.PI*.75};
    }
    public enum WallMove { AROUND, VAULT, SMASH }
    /** Como um corpo lida com uma parede conjurada no caminho: asas passam por cima, os pesados a quebram, um saltador pula uma parede
     *  que tem espaço para pular, todo o resto contorna. */
    public static WallMove wallMove(boolean flying,boolean heavy,boolean leaper,int wallHeight,boolean headroom){
        if(flying)return WallMove.VAULT;
        if(heavy)return WallMove.SMASH;
        return leaper&&wallHeight<=3&&headroom?WallMove.VAULT:WallMove.AROUND;
    }
    /** Elites, chefes e qualquer coisa com porte de touro são pesados o bastante para quebrar pedra. */
    public static boolean heavy(double width,double height,float maxHealth,boolean elite){
        return elite||maxHealth>=AbilityMath.BOSS_HEALTH_THRESHOLD||maxHealth>=60||width>=1.4&&height>=1.3;
    }
    /** Ticks em que um mob pesado se empina, bem à vista, antes de derrubar uma parede conjurada. */
    public static final int SMASH_WINDUP=18;
    /** Velocidade para cima que vence uma parede com tantos blocos de altura (gravidade .08, arrasto .98), com uma pequena folga. */
    public static double vaultSpeed(int wallHeight){return Math.min(1.05,.45+.15*Math.max(0,wallHeight-1));}
    public enum Unreachable { KEEP, HOLD_RANGE, CIRCLE, DISENGAGE }
    /** Depois de três tentativas frustradas de contornar: um conjurador com linha continua atirando de onde está, os outros rondam embaixo
     *  por um tempo, e ninguém fica batendo a cabeça na parede para sempre. */
    public static Unreachable unreachable(Role role,int failures,boolean sees,int ticks){
        if(failures<3)return Unreachable.KEEP;
        if(role==Role.CASTER&&sees)return ticks>400?Unreachable.DISENGAGE:Unreachable.HOLD_RANGE;
        return ticks>200?Unreachable.DISENGAGE:Unreachable.CIRCLE;
    }
    /** Desviar de algo no caminho a partir de cinco sondagens curtas (true = bloqueado): {giro em radianos, + para a esquerda; subida
     *  em blocos}. Reto quando livre, por cima quando há céu, senão pelo lado mais livre, senão por baixo, senão para trás. */
    public static double[] steer(boolean ahead,boolean left,boolean right,boolean up,boolean down,int side){
        if(!ahead)return new double[]{0,0};
        if(!up)return new double[]{0,2.5};
        if(!left||!right){boolean goLeft=!left&&(right||side>=0);return new double[]{goLeft?1.05:-1.05,0};}
        if(!down)return new double[]{0,-2};
        return new double[]{Math.PI*.9*(side>=0?1:-1),0};
    }

    // ---------------------------------------------------------------- asas: circular, mergulhar, recuperar
    public enum Flight { CIRCLE, DIVE, RECOVER }
    /** A ronda de um caçador voador: circula no alto até a mordida estar pronta, mergulha sobre a presa e sobe de novo
     *  tendo acertado ou errado, em vez de pairar na cara da vítima. */
    /**
     * O impulso que uma asa recebe por tick enquanto luta. O jogo dá a todo mob no ar o mesmo fraco 0.02, o que
     * limita um caçador voador a cerca de meio passo de caminhada, diga a espécie o que disser: ele conseguiria circular um jogador parado
     * e nunca alcançar um andando. Voando em combate ele recebe o bastante para acompanhar alguém andando, e no
     * mergulho o bastante para alcançar alguém correndo; fora de combate nada muda.
     */
    public static final float WING_PUSH=.045F,STOOP_PUSH=.085F,AIR_DRAG=.91F;
    /** Blocos por tick em que uma asa se estabiliza para um impulso e a entrada para a frente que seu controle de movimento pede (a entrada vai até 1). */
    public static double wingSpeed(float push,double input){return push*Math.max(0,Math.min(1,input))/(1-AIR_DRAG);}
    /**
     * Para onde um nadador (ou uma asa) assustado por algo tenta disparar, como deslocamentos a partir de onde está: direto para longe
     * primeiro, depois caminhos mais curtos e inclinados, para que um numa lagoa, num rio ou junto a um recife ainda ache água para onde fugir
     * em vez de congelar porque o único ponto distante era rocha. Cada entrada é {x, z}; quem chama pega a primeira que estiver livre.
     */
    public static double[][] escapes(double awayX,double awayZ){
        double l=Math.hypot(awayX,awayZ);if(l<1e-6){awayX=1;awayZ=0;l=1;}
        double ux=awayX/l,uz=awayZ/l;double[] far={12,7,4},turn={0,.8,-.8,1.6,-1.6};
        var out=new double[far.length*turn.length][];int i=0;
        for(double d:far)for(double a:turn){double c=Math.cos(a),s=Math.sin(a);out[i++]=new double[]{(ux*c-uz*s)*d,(ux*s+uz*c)*d};}
        return out;
    }
    /**
     * Quão perto um nadador precisa chegar de um nó do seu caminho na água para o jogo contar como alcançado: metade da largura para um
     * corpo largo, um pouco mais que isso para um pequeno (os números do próprio jogo).
     */
    public static double nodeReach(float width){return width>.75F?width/2F:.75F-width/2F;}
    /**
     * Se um corpo dessa largura nunca consegue alcançar nadando um nó de um caminho na água. O jogo manda o corpo para
     * o meio da área do nó (tantos blocos de lado quanto a largura arredondada para cima acima de um) e mede a chegada
     * no meio do bloco do canto do nó; a partir de um bloco de largura esses dois pontos ficam mais distantes do que
     * {@link #nodeReach} permite.
     */
    public static boolean wideBodyMissesNodes(float width){
        double off=(int)(width+1F)*.5-.5;
        return Math.hypot(off,off)>=nodeReach(width);
    }
    /** Uma chance em tantas, a cada vez que pensa, de um nadador ocioso partir de novo (um segundo ou pouco mais à deriva; quem anda leva 35). */
    public static final int SWIM_PAUSE=12;
    /** Pensamentos (dois ticks cada) que um nadador errante segue sem chegar um bloco mais perto antes de escolher outro lugar: três segundos. */
    public static final int SWIM_STUCK=30;
    /** Até onde, na primeira ideia, um nadador errante se contenta quando o ponto distante não é água: tudo, depois cada vez menos. */
    public static final double[] SWIM_SHORTER={1,.6,.35,.2};
    public static Flight flight(Flight now,int ticks,double hDist,double above,boolean biteReady,boolean struck){
        return switch(now){
            case CIRCLE -> biteReady&&ticks>=30&&hDist<14?Flight.DIVE:Flight.CIRCLE;
            case DIVE -> struck||ticks>=50||hDist<1.2&&above<.8?Flight.RECOVER:Flight.DIVE;
            default -> ticks>=30||above>=4.5&&ticks>=12?Flight.CIRCLE:Flight.RECOVER;
        };
    }

    // ---------------------------------------------------------------- a matilha: quem fica onde
    /** Um brigão com conjuradores atrás prende a atenção da presa em vez de dançar para longe entre as mordidas, para que a linha
     *  atrás dele fique livre; nada mais muda o que a regra do lobo solitário decidiu. */
    public static Stance packStance(Role role,Stance base,int front,int back){
        if(base==Stance.RETREAT)return base;
        if(role==Role.BRAWLER&&back>0&&base==Stance.STRAFE)return Stance.PRESS;
        if(role==Role.CASTER&&front>0&&base==Stance.KITE)return Stance.STRAFE; // a linha de frente é seu escudo
        return base;
    }
    /** Raio que um mob de longo alcance mantém: mais para trás quando outro está levando as mordidas. */
    public static double holdRange(Role role,int front){
        double mid=(minRange(role)+maxRange(role))/2;
        return front>0?Math.min(maxRange(role)-1,mid+2):mid;
    }
    /** Para que lado um conjurador deve deslizar em volta da presa (+1/-1) para abrir o ângulo sobre a linha de frente da matilha, ou 0 quando sua
     *  linha já está livre das costas deles. Direções em radianos, do alvo para o mob. */
    public static int openAngle(double mine,double front){
        double diff=Math.atan2(Math.sin(mine-front),Math.cos(mine-front));
        return Math.abs(diff)>Math.toRadians(35)?0:diff>=0?1:-1;
    }

    // ---------------------------------------------------------------- companheiros invocados
    /** Maior é melhor para um companheiro atacar; negativo significa nunca. O que o dono está atacando vem primeiro,
     *  depois quem feriu o dono, depois quem está atrás do dono, depois o hostil mais próximo que ele consegue de fato alcançar. */
    public static double companionScore(boolean ownerStruckIt,boolean itStruckOwner,boolean itHuntsOwner,boolean hostile,double distToCompanion,double distToOwner,boolean reachable){
        if(!reachable||distToOwner>20)return -1;
        // Os níveis ficam mais afastados entre si do que os três pontos que a proximidade pode somar, então estar perto nunca vence ser o alvo certo.
        double s=(ownerStruckIt?12:0)+(itStruckOwner?8:0)+(itHuntsOwner?4:0)+(hostile?1:0);
        return s<=0?-1:s+Math.max(0,3-distToCompanion*.25);
    }
    public enum Heel { STAY, FOLLOW, ASIDE, TELEPORT }
    /** Fora de combate, um companheiro anda nos calcanhares do dono, sai de baixo dos pés e da mira dele, e é
     *  trazido de volta em segurança quando fica ilhado a mais de 22 blocos (ou entalado no meio do caminho). */
    public static Heel heel(double distToOwner,boolean fighting,boolean inTheWay,int stuck){
        if(distToOwner>22||stuck>=6&&distToOwner>8)return Heel.TELEPORT;
        if(fighting)return Heel.STAY;
        if(inTheWay)return Heel.ASIDE;
        return distToOwner>5?Heel.FOLLOW:Heel.STAY;
    }
    /** Parado bem onde o dono está olhando ou andando: perto e dentro de um cone de 40°. */
    public static boolean inTheWay(double dist,double dot){return dist<2.6&&dot>.76;}

    // ---------------------------------------------------------------- presas, rebanhos e o dia
    /** Distância a partir da qual um animal calmo foge de um jogador: quem corre é visto de longe, quem anda só assusta os pequenos
     *  e ariscos, quem anda agachado ou segura a comida dele passa despercebido. */
    public static double wariness(boolean sprinting,boolean sneaking,boolean holdsFood,boolean skittish){
        if(holdsFood||sneaking&&!sprinting)return 0;
        return sprinting?skittish?16:12:skittish?3.5:0;
    }
    /** {x,z} unitário ao longo do qual um animal em fuga corre: para longe da ameaça, curvado em direção ao rebanho para que o rebanho fique junto
     *  (a menos que o rebanho esteja do lado da ameaça). */
    public static double[] fleeDirection(double mx,double mz,double tx,double tz,double hx,double hz,boolean herd){
        double ax=mx-tx,az=mz-tz,l=Math.hypot(ax,az);
        if(l<1e-6){ax=1;az=0;}else{ax/=l;az/=l;}
        if(herd){
            double bx=hx-mx,bz=hz-mz,hl=Math.hypot(bx,bz);
            if(hl>1.5){bx/=hl;bz/=hl;if(bx*ax+bz*az>-.2){ax=ax*.65+bx*.35;az=az*.65+bz*.35;double n=Math.hypot(ax,az);ax/=n;az/=n;}}
        }
        return new double[]{ax,az};
    }
    public enum Routine { ACTIVE, DRINK, GATHER }
    /** Dentro das horas em que fica acordado, um animal bebe ao acordar e antes de se acomodar, e volta aos poucos para o rebanho pouco
     *  antes de descansar. timeOfDay é o relógio do dia (0 nascer do sol, 13000 anoitecer). */
    public static Routine routine(long timeOfDay,String activity,boolean fixedTime){
        if(fixedTime)return Routine.ACTIVE;
        int t=(int)Math.floorMod(timeOfDay,24000L);
        return switch(activity){
            case "day" -> t<1200||t>=10800&&t<11800?Routine.DRINK:t>=11800&&t<13000?Routine.GATHER:Routine.ACTIVE;
            case "night" -> t>=13000&&t<14200||t>=21000&&t<22000?Routine.DRINK:t>=22000&&t<23200?Routine.GATHER:Routine.ACTIVE;
            default -> t<900?Routine.DRINK:Routine.ACTIVE;
        };
    }
    /** Multiplicador de passo para um caçador se aproximando: um emboscador fica imóvel enquanto não é visto, um espreitador se esgueira, depois os dois disparam. */
    public static double stalkSpeed(double dist,boolean seen,boolean ambusher,int lurked){
        if(dist<5)return 1.35;
        if(ambusher&&!seen&&dist<16&&lurked<160)return 0;
        if(!seen&&dist>8)return .65;
        return 1.12;
    }

    // ---------------------------------------------------------------- feras de covil
    /**
     * O próximo golpe das feras de covil, pontuado pela situação em vez de um lance de dados. kind 0 Minotauro (1 investida, 2 varredura,
     * 3 pisão), 1 Naja (1 cuspe, 2 bote, 3 cauda), 2 Bellringer (1 badalada, 2 marreta, 3 corrente, 4 erguer), 3 Vigia (1 atrair,
     * 2 esmagar, 3 torrente, 4 chamar). still = ticks que o alvo ficou acampado; helpers = invocações vivas; repeats = quantas
     * vezes {@code last} já rodou em sequência. roll em [0,1) acrescenta um pouco de variedade (0 é determinístico).
     */
    public static int beastAttack(int kind,double d,float hp,int still,boolean sees,int helpers,int last,int repeats,double roll){
        boolean camp=still>=CAMPING;
        double[] s=new double[5];
        switch(kind){
            case 0 -> {
                s[1]=(d>8?3:d>5?1.4:0)+(camp&&d>4?2:0);if(!sees)s[1]*=.3;
                s[2]=d<4.5?3:d<6?1:0;
                s[3]=(d<4.5?2:d<9?1.2:.2)+(camp&&d<12?1.2:0)+(hp<.5F?.6:0);
            }
            case 1 -> {
                s[1]=sees?(d>=5&&d<=13?3:d>13?2:.8)+(camp?1:0):0;
                s[2]=(d>=3&&d<=9?2.5:d<3?1:.3)+(camp&&d<=9?1.2:0);
                s[3]=d<5?3:0;
            }
            case 2 -> {
                s[1]=(d<10?2:.5)+(camp?1.5:0);
                s[2]=d<4.5?3:.2;
                s[3]=sees&&d>5&&d<15?3:.2;
                s[4]=hp<.6F&&helpers<3?2.5+(hp<.35F?1:0):0;
            }
            default -> {
                s[1]=sees&&d<16?1.6+(d>9?1:0):0;
                s[2]=d<4.6?3:.2;
                s[3]=(sees&&d>4&&d<13?2.6:0)+(camp&&sees?1:0);
                s[4]=hp<.5F&&helpers<2?2.5:0;
            }
        }
        return best(s,last,repeats,roll,2);
    }
    /** Maior pontuação depois de penalizar uma repetição e somar a rolagem de variedade; {@code fallback} quando nada pontua. */
    static int best(double[] s,int last,int repeats,double roll,int fallback){
        int pick=fallback;double top=0;
        for(int i=1;i<s.length;i++){
            double v=s[i];if(v<=0)continue;
            if(i==last)v*=repeats>=1?.15:.5;
            v+=roll<=0?0:frac(roll*(i+1)*7.31)*.9;
            if(v>top){top=v;pick=i;}
        }
        return pick;
    }
    private static double frac(double v){return v-Math.floor(v);}
    /** Fases iniciais deixam um intervalo entre golpes; o último terço emenda de vez em quando um golpe rápido em seguida. */
    public static int beastRecovery(float hp,boolean camp){int base=hp<.33F?24:hp<.5F?30:45;return camp?base*2/3:base;}

    // ---------------------------------------------------------------- outros chefes
    /** Feitiços do Root Warden: 0 raízes sob a marca, 1 rajada, 2 esmagamento em volta de si, 3 esporos (fase 2+). */
    public static int wardenSpell(int phase,double d,int still,int last,int repeats,double roll){
        boolean camp=still>=CAMPING;
        double[] s=new double[5];
        // índice deslocado em um para que o 0 possa ser pontuado; convertido de volta abaixo
        s[1]=(d>3&&d<16?2:1)+(camp?1.5:0);
        s[2]=d>7?2.6:d>4?1.2:.3;
        s[3]=d<5.5?3.2:0;
        s[4]=phase>=2?(d<10?2.2:.6)+(camp?.6:0):0;
        return best(s,last+1,repeats,roll,1)-1;
    }
    /** Leviatã: 1 jato ao longo de uma faixa travada, 2 investida pela água, 3 redemoinho na marca. */
    public static int leviathanAttack(double d,boolean targetInWater,int still,boolean sees,int last,int repeats,double roll){
        boolean camp=still>=CAMPING;
        double[] s=new double[4];
        s[1]=sees?(d>6?2.6:1.2):0;
        s[2]=targetInWater&&d<14?(d>4?2.8:1.5):.3;
        s[3]=(d<11?2:.6)+(camp?1.6:0);
        return best(s,last,repeats,roll,3);
    }
    /** Os guardiões do selo sorteiam de um saco que garante todos os padrões; isto diz quais sorteios combinam com o momento. */
    public static boolean guardianFits(int attack,double d,boolean sees,int still){
        return switch(attack){
            case 2 -> sees&&d<28; // as faixas de raio precisam de uma linha
            case 3 -> d<11;       // a onda só alcança 11
            case 5 -> d<7;        // os arcos de combo têm 6 de comprimento
            case 1 -> true;
            default -> still<CAMPING; // projéteis teleguiados e invocações são para um alvo em movimento; quem acampa leva o meteoro
        };
    }

    // ---------------------------------------------------------------- Herobrine
    /**
     * Herobrine lê a luta em vez de sortear. Padrões: 1 meteoro na marca, 2 faixas de raio, 3 onda
     * em volta dele (11), 4 projéteis teleguiados, 5 combo de perto (6), 6 vex, 7 cruz passando pela marca, 8 silêncio ecoante.
     * d é a distância horizontal; still = ticks que o alvo ficou acampado; ranged = ele segura um arco, besta ou tridente;
     * hidden = ticks fora da visão dele; hp/targetHp frações; minions vivos; signature = o padrão próprio desta fase,
     * favorecido a cada terceira conjuração. Fecha o cerco sobre quem acampa e quem se esconde, pune arqueiros à distância, acaba com os fracos.
     */
    public static int herobrineAttack(double d,int still,boolean ranged,int hidden,float hp,float targetHp,int minions,int phase,int signature,boolean signatureTurn,int last,int repeats,double roll){
        boolean camp=still>=CAMPING,sees=hidden==0;
        double[] s=new double[9];
        s[1]=1.4+(camp?1.8:0)+(d>10?.6:0)+(targetHp<.35F?.5:0);
        s[2]=sees?(d>6?2.4:1.1)+(ranged?1.2:0):0;
        s[3]=d<9?3:d<11?1:0;
        s[4]=(sees?(d>8?1.8:.8):2.6)+(hidden>40?1:0)+(ranged&&d>12?.8:0);
        s[5]=d<6?3.4:0;
        s[6]=minions==0?(hp<.75F?1.6:.9)+(hidden>0?1.2:0):0;
        s[7]=d<14?(camp?2.8:1.2)+(ranged?.6:0):0;
        s[8]=(camp?2.2:1)+(phase>=3?.8:0)+(targetHp<.35F?.6:0);
        if(signatureTurn&&signature>0&&signature<s.length&&s[signature]>0)s[signature]+=2.5;
        return best(s,last,repeats,roll,1);
    }
    /** Golpes sofridos no chão dentro da janela de contagem que o fazem responder na hora em vez de esperar. */
    public static final int HEROBRINE_PUNISH_HITS=3;
    /** Onde ele quer estar no ar: a {@code radius} do alvo, girado no máximo {@code maxTurn} radianos por compasso a partir
     *  de onde já está (para que deslize em volta em vez de atravessar a arena de um lado a outro), {x, z}. */
    public static double[] hoverPoint(double tx,double tz,double mx,double mz,double radius,double wantAngle,double maxTurn){
        double now=Math.atan2(mz-tz,mx-tx),diff=Math.atan2(Math.sin(wantAngle-now),Math.cos(wantAngle-now));
        double a=now+Math.clamp(diff,-maxTurn,maxTurn);
        return new double[]{tx+Math.cos(a)*radius,tz+Math.sin(a)*radius};
    }
    /** Um passo de {@code from} em direção a {@code to}, não maior que {@code max}: voo constante em vez de um lerp que dispara e depois rasteja. */
    public static double[] stepToward(double fx,double fy,double fz,double tx,double ty,double tz,double max){
        double dx=tx-fx,dy=ty-fy,dz=tz-fz,l=Math.sqrt(dx*dx+dy*dy+dz*dz);
        if(l<=max||l<1e-9)return new double[]{tx,ty,tz};
        double k=max/l;return new double[]{fx+dx*k,fy+dy*k,fz+dz*k};
    }
    /** Gira {@code from} graus em direção a {@code to} em no máximo {@code max} graus (pelo caminho mais curto). */
    public static float turn(float from,float to,float max){
        float diff=((to-from)%360+540)%360-180;
        return from+Math.clamp(diff,-max,max);
    }

    // ---------------------------------------------------------------- dragons
    /** Golpes aéreos do dragão selvagem: 1 sopro pairando, 2 mergulho e mordida, 3 passada de sopro rasante, 4 pousar e lutar a pé. */
    public static int dragonAttack(double hDist,double above,boolean grounded,boolean sheltered,float hp,int airTicks,int last,double roll){
        double[] s=new double[5];
        if(!grounded){s[1]=3;s[2]=1.5;}
        else{
            s[1]=sheltered?0:hDist>=8&&hDist<=20?2.5:1.2;
            s[2]=above>5?(sheltered?.3:2.2)+(last==1?1:0):.4;
            s[3]=sheltered?0:hDist>10?2.4:1;
            s[4]=hp<.35F?0:sheltered?3.5:airTicks>320?2:0;
        }
        return best(s,last,0,roll,1);
    }
    /** Ferido gravemente uma vez, um dragão selvagem recua até o ninho e se recompõe antes de voltar. */
    public static boolean dragonFlees(float hp,boolean fled){return !fled&&hp<.22F;}
    public enum Follow { STAY, WALK, FLY, LAND, TELEPORT }
    /** O caminho de volta de um dragão domado até o dono: anda quando perto, alça voo quando longe, no alto ou entalado, pousa ao lado dele. */
    public static Follow follow(double dist,double ownerAbove,boolean flying,boolean ownerAirborne,int stuck){
        if(dist>64)return Follow.TELEPORT;
        if(flying)return dist<10&&!ownerAirborne&&ownerAbove<4?Follow.LAND:Follow.FLY;
        if(dist>22||ownerAirborne||ownerAbove>5||stuck>=8)return Follow.FLY;
        return dist>7?Follow.WALK:Follow.STAY;
    }
    private Tactics(){}
}
