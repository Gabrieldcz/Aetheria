package com.aetheria.util;

/**
 * Regras puras do voo de dragão (sem tipos do Minecraft, para que cada uma tenha teste de unidade): como um dragão montado vira, freia no ar e
 * pousa; como um domado acompanha o dono sem se afogar, se emparedar ou ficar oscilando para sempre acima de um telhado;
 * e como um selvagem trata uma presa que pôs pedra entre os dois. A entidade fornece o que mediu no mundo
 * (distâncias, folgas, se existe linha de visão) e age sobre o resultado.
 */
public final class DragonFlight {
    // ---------------------------------------------------------------- ridden
    /** O cavaleiro pede o céu: olhando para cima com as rédeas para a frente. */
    public static boolean wantsUp(float pitch,float forward){return pitch<-10&&forward>0;}
    /** Sai do chão quando pedido, e está voando, pedido ou não, assim que não há chão embaixo (uma beirada, um penhasco). */
    public static boolean takesOff(boolean onGround,float pitch,float forward){return !onGround||wantsUp(pitch,forward);}
    /** Pouso: no chão, sem pedir o céu, e de nariz para baixo ou com as rédeas soltas. Rasar o
     *  chão em velocidade com as rédeas para a frente e a cabeça nivelada ainda é voo. Os dois lados da conexão usam esta
     *  mesma regra, para que o cliente do cavaleiro e o servidor concordem sobre quando as asas se fecham. */
    public static boolean lands(boolean onGround,float pitch,float forward){return onGround&&!wantsUp(pitch,forward)&&(pitch>20||forward<=0);}
    /** Graus que o corpo pode girar num tick em direção a onde o cavaleiro olha: uma curva larga e inclinada em velocidade, uma virada rápida
     *  pairando, mais rápida ainda a pé. A própria cabeça do cavaleiro (e o sopro) nunca é desacelerada por isto. */
    public static float turnRate(boolean flying,double speed){return flying?(float)Math.clamp(10-speed*4,4.5,10):16;}
    /** Um tick do corpo virando em direção ao rumo do cavaleiro. */
    public static float turn(float bodyYaw,float riderYaw,boolean flying,double speed){return Tactics.turn(bodyYaw,riderYaw,turnRate(flying,speed));}
    /** Taxa de descida permitida com tantos blocos de ar sob a barriga: um dragão que desce freia abrindo as asas antes de tocar o chão,
     *  em vez de bater nele na velocidade do mergulho. Acima de quatro blocos o mergulho é do cavaleiro. */
    public static double flare(double vy,double clearance){
        if(vy>=0||clearance>4)return vy;
        return Math.max(vy,-(.1+.16*Math.max(0,clearance)));
    }
    /** Inclinação lateral alvo do corpo (radianos) ao entrar numa curva em voo, limitada a +/-0,48 rad (~27,5 graus). */
    public static float targetBank(float yawDeltaDeg,boolean flying,double horizontalSpeed){
        if(!flying||horizontalSpeed<0.08)return 0F;
        double speedFactor=Math.clamp(horizontalSpeed/0.55,0.25,1.0);
        return (float)Math.clamp(-yawDeltaDeg*0.055*speedFactor,-0.48,0.48);
    }
    /** Aproxima suavemente, a cada tick, a inclinação atual do ângulo de inclinação alvo. */
    public static float smoothBank(float current,float target){return current+(target-current)*0.22F;}
    /** Verdadeiro quando a vocação do cavaleiro harmoniza com o elemento do dragão (-15% no cooldown do sopro e partículas harmônicas). */
    public static boolean elementalSynergy(String vocationId,String dragonElement){
        if(vocationId==null||dragonElement==null)return false;
        return switch(dragonElement){
            case "fire"->"pyromancer".equals(vocationId);
            case "tide"->"hydromancer".equals(vocationId);
            case "storm"->"aeromancer".equals(vocationId)||"stormcaller".equals(vocationId);
            case "frost"->"cryomancer".equals(vocationId);
            case "sand","crystal"->"geomancer".equals(vocationId);
            case "shadow","bone"->"voidblade".equals(vocationId)||"necromancer".equals(vocationId);
            case "verdant","bog"->"druid".equals(vocationId)||"alchemist".equals(vocationId);
            default->false;
        };
    }
    /** Cooldown do sopro do cavaleiro em ticks: 70 de base, 60 (-15%) com sinergia elemental. */
    public static int breathCooldown(boolean synergy){return synergy?60:70;}

    // ---------------------------------------------------------------- voando em qualquer lugar: estol, altitude
    /** Alimentado a cada poucos ticks enquanto voa em direção a algo: avisa assim que não foi a lugar nenhum, em nenhuma direção, por
     *  {@code limit} amostras. Tridimensional de propósito: um dragão subindo uma parede de penhasco está avançando. */
    public static final class Stall {
        private double x=Double.NaN,y,z;private int still;
        public boolean sample(double nx,double ny,double nz,boolean trying,int limit){
            if(!trying||Double.isNaN(x)||(nx-x)*(nx-x)+(ny-y)*(ny-y)+(nz-z)*(nz-z)>1){still=0;x=nx;y=ny;z=nz;return false;}
            return ++still>=limit;
        }
        public int samples(){return still;}
        public void reset(){still=0;x=Double.NaN;}
    }
    /**
     * Altura de voo a caminho de um ponto. A céu aberto: a altura desejada, mantida {@code clearance} acima do terreno
     * ali. Sob um teto (uma caverna, um salão, uma copa de árvores, o Nether inteiro, onde "o topo do terreno" é o
     * teto) o mapa de alturas não significa nada: voa na altura desejada, mantida entre o piso e o teto que
     * mediu, reservando {@code body} blocos de espaço para si. {@code floor}/{@code ceiling} podem ser NaN quando não encontrados.
     */
    public static double cruise(double wantY,double terrainTop,double clearance,boolean roofed,double floor,double ceiling,double body){
        if(!roofed)return Math.max(wantY,terrainTop+clearance);
        double y=wantY;
        if(!Double.isNaN(ceiling))y=Math.min(y,ceiling-body-.5);
        if(!Double.isNaN(floor))y=Math.max(y,floor+1);
        return y;
    }

    // ---------------------------------------------------------------- o dragão domado e seu dono
    public enum Follow { STAY, WALK, FLY, LAND, HOVER, SETTLE, TELEPORT }
    /** Amostras (uma a cada cinco ticks) que um dragão domado pode ficar parado no ar sem chegar a lugar nenhum antes de desistir: três segundos. */
    public static final int FLIGHT_STUCK=12;
    /** Além disto, um dragão que não consegue voar até o dono é levado até ele em vez de ficar para trás. */
    public static final double STRANDED=24;
    /**
     * {@link Tactics#follow} com as três coisas que costumavam deixá-lo encalhado: nunca desce onde não há nada em que
     * pisar (sobre a água, sobre um buraco, sobre a cabeça do próprio dono ele faz HOVER em vez disso); um voo que não foi a lugar nenhum
     * por três segundos (um teto entre os dois, uma caverna apertada demais) termina com ele em SETTLE no chão onde está, ou
     * levado até o dono quando este está longe; e, depois de assentado assim, ele espera, em vez de decolar contra o mesmo
     * teto de novo, até que a entidade veja o dono a céu aberto ou em outro lugar e limpe {@code waiting}.
     */
    public static Follow follow(double dist,double ownerAbove,boolean flying,boolean ownerAirborne,int walkStuck,int flightStuck,boolean landing,boolean waiting){
        var base=Tactics.follow(dist,ownerAbove,flying,ownerAirborne,walkStuck);
        if(base==Tactics.Follow.TELEPORT)return Follow.TELEPORT;
        if(flying){
            if(flightStuck>=FLIGHT_STUCK)return dist>STRANDED?Follow.TELEPORT:Follow.SETTLE;
            if(base==Tactics.Follow.LAND)return landing?Follow.LAND:Follow.HOVER;
            return Follow.FLY;
        }
        if(waiting)return Follow.STAY;
        return switch(base){case WALK->Follow.WALK;case FLY->Follow.FLY;default->Follow.STAY;};
    }
    /** Um dragão assentado para de esperar quando o dono volta para debaixo do céu aberto, se afastou bastante de onde a espera
     *  começou, ou veio até ele. */
    public static boolean stopsWaiting(boolean ownerUnderSky,double ownerMoved,double dist){return ownerUnderSky||ownerMoved>12||dist<7;}

    // ---------------------------------------------------------------- o dragão selvagem e a presa abrigada
    /** Ticks sem linha até a presa depois dos quais um sopro já iniciado é interrompido: fogo não se gasta numa parede. */
    public static final int BREATH_BLIND=12;
    public static boolean abortsBreath(int blind){return blind>=BREATH_BLIND;}
    /** Raio de circulação em volta da presa: largo enquanto tem linha, fechando à medida que os segundos sem ela se somam. */
    public static double orbitRadius(int blind){return 16-Math.min(7,blind/20.0);}
    /** Altura de circulação acima da presa: alta enquanto tem linha, descendo para olhar por baixo do que a esconde. */
    public static double orbitHeight(int blind){return 11-Math.min(6,blind/20.0);}
    /** A pé, ele desiste do chão quando ficou embaixo tempo suficiente, a presa fugiu ou subiu para fora de alcance, ele
     *  foi ferido o bastante, não consegue chegar mais perto, ou ficou sem vê-la por três segundos (não fica sentado no
     *  teto do buraco dela esperando levar tiro). */
    public static boolean leavesGround(int ticksDown,double dist,boolean climbedAway,boolean hurtEnough,boolean stuck,int blind){
        return ticksDown>240||dist>18||climbedAway||hurtEnough||stuck||blind>=60&&ticksDown>=60;
    }
    /** Do chão, uma presa bem à vista que ele não consegue alcançar (a boca de uma caverna pequena demais para um dragão) recebe
     *  o sopro: só depois que ele parou de avançar em direção a ela, nunca numa presa que ele ainda está simplesmente perseguindo,
     *  para que uma luta em campo aberto continue exatamente como era. */
    public static boolean groundBreath(double dist,boolean sees,int cooldown,int stuckSamples){
        return sees&&cooldown<=0&&dist>=6.5&&dist<=14&&stuckSamples>=2;
    }
    /**
     * O movimento que a tabela de situações escolheu, conferido com o que o dragão realmente consegue fazer de onde está. Um sopro
     * (1) não é iniciado contra uma presa sem linha até ela. Um pouso (4) que não achou nada para morder não é repetido de imediato, e
     * ele não pousa em água em que teria de vadear: qualquer um dos dois vira sopro se houver linha. 0 significa nenhum ataque neste
     * turno: ele continua circulando, mais baixo e mais perto, e pensa de novo em breve.
     */
    public static int wildMove(int chosen,boolean futileLanding,boolean sees,boolean dryLanding){
        if(chosen==1)return sees?1:0;
        if(chosen!=4)return chosen;
        return futileLanding||!dryLanding?(sees?1:0):4;
    }
    private DragonFlight(){}
}
