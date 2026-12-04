package com.aetheria.comfort;

/**
 * Contas do ponto de morte sem tipos do Minecraft, para ter teste unitário: quanto tempo a dica dura, quando o jogador está
 * perto o bastante para ela sumir, e para onde aponta a seta do HUD.
 */
public final class ComfortRules {
    /** A dica do ponto de morte dura cinco minutos de tempo de jogo. */
    public static final int DEATH_HINT_TICKS=5*60*20;
    /** A esta distância do ponto, em blocos, a dica termina. */
    public static final double NEAR=4;

    public static boolean near(double dx,double dy,double dz){return dx*dx+dy*dy+dz*dz<=NEAR*NEAR;}
    public static boolean expired(long now,long until){return now>=until;}
    public static int ticksLeft(long now,long until){return (int)Math.max(0,Math.min(Integer.MAX_VALUE,until-now));}
    /** Blocos inteiros até o ponto, no plano do chão. */
    public static int metres(double dx,double dz){return (int)Math.round(Math.sqrt(dx*dx+dz*dz));}

    /**
     * Graus que a seta gira no sentido horário a partir de "em frente" para apontar a um alvo a {@code (dx,dz)} de um jogador
     * olhando para {@code yaw} (yaw do Minecraft: 0 olha para +Z, 90 olha para -X), em (-180, 180].
     */
    public static float arrow(double dx,double dz,float yaw){
        float toward=(float)Math.toDegrees(Math.atan2(-dx,dz));
        float d=(toward-yaw)%360F;if(d<=-180F)d+=360F;if(d>180F)d-=360F;
        return d;
    }
    private ComfortRules(){}
}
