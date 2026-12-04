package com.aetheria.util;

import java.util.*;

/** Regras específicas dos dois mini chefes dos reinos; nenhuma mudança nos outros encontros. */
public final class BossEncounterRules {
    public static final int METEOR=1, BEAM=2, WAVE=3, SEEKER=4, COMBO=5, SUMMON=6;
    /** A fase é capturada antes do aviso: perder vida não pode acrescentar um golpe sem aviso. */
    public record Pattern(int attack,int phase){
        public Pattern {if(attack<1||attack>6||phase<1||phase>3)throw new IllegalArgumentException("Invalid pattern");}
        public int warningTicks(){return windup(attack,phase);}
        public int meteorCount(){return attack==METEOR?phase:0;}
        public int comboHits(){return phase+1;}
    }
    public static float incomingDamage(float damage,float maxHealth,boolean forcedKill){return forcedKill?damage:Math.min(damage,maxHealth*.12F);}
    public static int phase(float hp,float max){return CombatRules.phase(hp,max);}
    public static double healthScale(int players){return 1+.60*(Math.clamp(players,1,8)-1);}
    public static float damageScale(int players,int ticks){return (float)((1+.12*(Math.clamp(players,1,8)-1))*enrage(ticks));}
    public static double enrage(int ticks){return 1+Math.clamp((ticks-2400)/4800.0,0,.35);}
    public static int windup(int attack,int phase){return Math.max(14,(attack==SUMMON?30:attack==METEOR?28:24)-(phase-1)*3);}
    /** Cooldown mínimo (30 segundos = 600 ticks) entre explosões de santuário que cobrem a arena inteira. */
    public static final int ARENA_COOLDOWN_TICKS=600;
    public static int nextArenaTick(int combatTicks){return combatTicks+ARENA_COOLDOWN_TICKS;}
    /** Os chefes sempre continuam atingíveis enquanto lançam feitiços ou padrões de arena. */
    public static boolean guarded(boolean engaged,int attack,int arenaTicks){return false;}
    public static boolean guarded(boolean engaged,int attack,int arenaTicks,int arenaWardEnd){return false;}
    public static boolean arenaPulse(int tick,boolean fire){return tick>=30&&tick<=(fire?66:102)&&(tick-30)%18==0;}
    public static int recovery(int phase,int ticks){return Math.max(22,(int)((38-phase*4)/enrage(ticks)));}
    public static boolean expired(int age,int lifetime,boolean ownerAlive){return !ownerAlive||age>=lifetime;}
    /** Guardiões dos selos 3-5 (Maré, Raiz, Vazio): elementos 2, 3 e 4. A arena dura 100 ticks; os pulsos são avisados 30 ticks antes. */
    public static final int TIDE=2, ROOT=3, VOID=4, ELEMENT_ARENA_END=100;
    public static double guardianHealth(int element){return switch(element){case TIDE->480;case ROOT->500;case VOID->540;case 1->460;default->420;};}
    /** Maré Partida: a metade do lado da normal inunda nos ticks 30/48, a outra metade em 66/84; uma faixa seca de 1 bloco continua segura. */
    public static int tideSide(int tick){return tick==30||tick==48?1:tick==66||tick==84?-1:0;}
    public static boolean tideFlooded(double dx,double dz,double angle,int side){return side!=0&&side*(dx*Math.cos(angle)+dz*Math.sin(angle))>.5;}
    /** Raízes Famintas: positions committed at ticks 0/24/48 erupt 26 ticks later, radius 2.6. */
    public static boolean rootMark(int tick){return tick==0||tick==24||tick==48;}
    public static final int ROOT_DELAY=26;public static final double ROOT_RADIUS=2.6;
    /** Poço do Vazio: quatro puxões em 30/48/66/84; só o 2º e o 4º também atingem o núcleo, então quem luta corpo a corpo pode sair depois de cada primeiro puxão. */
    public static boolean voidPulse(int tick){return tick>=30&&tick<=84&&(tick-30)%18==0;}
    public static boolean voidStrike(int tick){return tick==48||tick==84;}
    public static double voidPull(double distance){return distance<1||distance>18?0:.22+.14*(1-distance/18);}
    public static double voidCore(int phase){return 3+.5*phase;}
    /** Sacolas embaralhadas garantem todos os padrões; sacolas vizinhas não podem repetir um padrão. */
    public static final class Deck {
        private final List<Integer> bag=new ArrayList<>();private int previous;
        public int next(java.util.Random random){
            if(bag.isEmpty()){
                for(int i=1;i<=6;i++)bag.add(i);Collections.shuffle(bag,random);
                if(bag.getLast()==previous)Collections.swap(bag,0,bag.size()-1);
            }
            previous=bag.removeLast();return previous;
        }
        /** Como {@link #next}, mas tira o primeiro padrão que restou no saco e que serve para o momento; o saco ainda se esvazia,
         *  então todo padrão chega a sua vez, só que numa ordem mais esperta. */
        public int next(java.util.Random random,java.util.function.IntPredicate fits){
            if(bag.isEmpty())return next(random);
            for(int i=bag.size()-1;i>=0;i--)if(fits.test(bag.get(i))){Collections.swap(bag,i,bag.size()-1);break;}
            previous=bag.removeLast();return previous;
        }
    }
    private BossEncounterRules(){}
}
