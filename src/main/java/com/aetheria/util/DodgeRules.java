package com.aetheria.util;

/**
 * Os números da esquiva universal e a geometria da sua direção. Puro, para que os testes de unidade possam fixá-los: toda
 * classe esquiva do mesmo jeito, pelo mesmo preço.
 */
public final class DodgeRules {
    /** Ticks até a próxima esquiva (1,5 s) e ticks durante os quais um golpe atravessa quem esquiva. */
    public static final int COOLDOWN=30,IFRAMES=7;
    /** O vigor que custa; o impulso rente ao chão; o pequeno salto que impede que o deslize seja engolido pelo atrito. */
    public static final double COST=12,SPEED=.82,HOP=.2,WATER=.7;

    /**
     * A direção unitária (x, z) no espaço do mundo de uma esquiva para as teclas de movimento pressionadas (cada uma -1, 0 ou 1; strafe +1 é esquerda)
     * e o yaw para o qual quem esquiva está virado. Sem tecla pressionada, a esquiva é um passo para trás, para longe do que estiver à frente.
     */
    public static double[] direction(int forward,int strafe,float yaw){
        forward=Integer.signum(forward);strafe=Integer.signum(strafe);
        if(forward==0&&strafe==0)forward=-1;
        double rad=Math.toRadians(yaw),fx=-Math.sin(rad),fz=Math.cos(rad);
        // A esquerda de quem está virado para (fx, fz) é (fz, -fx): virado para o sul (+z), a esquerda é o leste (+x).
        double x=fx*forward+fz*strafe,z=fz*forward-fx*strafe,l=Math.hypot(x,z);
        return new double[]{x/l,z/l};
    }
    /** O que uma classe deixa para trás ao escapar: a esquiva é a mesma para todos, o rastro pertence à classe. */
    public enum Trail { EMBER, STONE, WATER, WIND, SHADOW, LIGHT, FROST, ARCANE, NATURE, STEEL }
    public static Trail trail(String vocation){
        if(vocation==null)return Trail.STEEL;
        switch(vocation){
            case "pyromancer":return Trail.EMBER;
            case "geomancer":return Trail.STONE;
            case "hydromancer":return Trail.WATER;
            case "aeromancer":case "stormcaller":case "lancer":return Trail.WIND;
            case "assassin":case "voidblade":case "necromancer":return Trail.SHADOW;
            case "paladin":return Trail.LIGHT;
            case "cryomancer":return Trail.FROST;
            case "mage":case "chronomancer":case "artificer":case "bard":return Trail.ARCANE;
            case "druid":case "ranger":case "alchemist":return Trail.NATURE;
            default:return Trail.STEEL;
        }
    }
    public static boolean ready(long now,long readyAt){return now>=readyAt;}
    /** Se um golpe que acerta em {@code now} atravessa alguém que esquivou em {@code dodgedAt}. */
    public static boolean untouchable(long now,long dodgedAt){return now>=dodgedAt&&now<dodgedAt+IFRAMES;}
    /** Quanto do cooldown já passou, de 0 (acabou de esquivar) a 1 (pronto), para o HUD. */
    public static float recovered(long now,long readyAt){return now>=readyAt?1F:Math.max(0F,1F-(readyAt-now)/(float)COOLDOWN);}

    private DodgeRules(){}
}
