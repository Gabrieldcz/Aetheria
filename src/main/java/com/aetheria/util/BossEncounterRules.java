package com.aetheria.util;

import java.util.*;

/** Regras específicas dos dois mini chefes dos reinos; nenhuma mudança nos outros encontros. */
public final class BossEncounterRules {
    public static final int METEOR=1, BEAM=2, WAVE=3, SEEKER=4, COMBO=5, SUMMON=6;
    /** F5: each beam pulse (at the release and 14, 28 ticks after) aims where its target stands this many ticks before. */
    public static final int BEAM_LOCK=14;
    /** Tick of the pattern on which beam pulse {@code k} (0-2) commits its lane. */
    public static int beamLock(int k,int windup){return windup-BEAM_LOCK+14*k;}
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
    /** Ticks between the arcs of a combo (the server swings arc {@code i} at windup + gap*i). */
    public static int comboGap(int phase){return phase>=3?14:18;}
    /**
     * F5: ticks since the latest blow of a pattern at tick {@code t}, or -1 before the release. After the release come the
     * beam's two later pulses (14 and 28 ticks on) and the combo's later arcs; the body bursts on each, not only the first.
     */
    public static float sinceBlow(int attack,int phase,float t){
        int w=windup(attack,phase);if(t<w)return -1;float s=t-w;
        if(attack==BEAM)return s>=28?s-28:s>=14?s-14:s;
        if(attack==COMBO){int gap=comboGap(phase);return s-gap*Math.min(phase,(int)(s/gap));}
        return s;
    }
    /** Cooldown mínimo (30 segundos = 600 ticks) entre explosões de santuário que cobrem a arena inteira. */
    public static final int ARENA_COOLDOWN_TICKS=600;
    public static int nextArenaTick(int combatTicks){return combatTicks+ARENA_COOLDOWN_TICKS;}
    /**
     * F5: the aegis of the realm bosses comes back as a ward, not as immunity. Since the Rodada REI they could be hit
     * all the time, and the measured fights fell from 155-215 s to 54-71 s with the player never in danger
     * (docs/BALANCE_BOSSES.md, "F5"). While a pattern or the warning of an arena runs, a blow lands at a fifth of its
     * damage (the boss flinches, a ward rings); in the recovery between patterns it lands whole.
     */
    public static final float WARD=.2F;
    public static boolean warded(boolean engaged,int attack,int arenaTicks){return warded(engaged,attack,arenaTicks,70);}
    /** Herobrine: the same ward, with his arena warning running until {@code arenaWardEnd} (FinalEncounterRules). */
    public static boolean warded(boolean engaged,int attack,int arenaTicks,int arenaWardEnd){return engaged&&(attack!=0||arenaTicks>0&&arenaTicks<arenaWardEnd);}
    public static float wardedDamage(float damage,boolean warded){return warded?damage*WARD:damage;}
    /** Sentinela, Arconte and the seal guardians: one arena every 20 seconds; Herobrine and the gods keep 30. */
    public static final int REALM_ARENA_TICKS=400;
    public static int nextRealmArenaTick(int combatTicks){return combatTicks+REALM_ARENA_TICKS;}
    public static boolean arenaPulse(int tick,boolean fire){return tick>=30&&tick<=(fire?66:102)&&(tick-30)%18==0;}
    public static int recovery(int phase,int ticks){return Math.max(22,(int)((38-phase*4)/enrage(ticks)));}
    public static boolean expired(int age,int lifetime,boolean ownerAlive){return !ownerAlive||age>=lifetime;}
    /** Guardiões dos selos 3-5 (Maré, Raiz, Vazio): elementos 2, 3 e 4. A arena dura 100 ticks; os pulsos são avisados 30 ticks antes. */
    public static final int TIDE=2, ROOT=3, VOID=4, ELEMENT_ARENA_END=100;
    /** Base health (F5: x1.5 over the 420/460/480/500/540 of before, measured with the ward in BALANCE_BOSSES). */
    public static double guardianHealth(int element){return switch(element){case TIDE->720;case ROOT->750;case VOID->810;case 1->690;default->630;};}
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
        private void refill(java.util.Random random){
            for(int i=1;i<=6;i++)bag.add(i);Collections.shuffle(bag,random);
            if(bag.getLast()==previous)Collections.swap(bag,0,bag.size()-1);
        }
        public int next(java.util.Random random){
            if(bag.isEmpty())refill(random);
            previous=bag.removeLast();return previous;
        }
        /** Como {@link #next}, mas tira o primeiro padrão que restou no saco e que serve para o momento; o saco ainda se esvazia,
         *  so every pattern comes round, only in a smarter order. When nothing left in the bag suits (a combo for a foe
         *  twenty blocks away), a suitable pattern is drawn from outside the bag and the bag waits (F5: before, the
         *  refill and the last pattern ignored the moment, and the combo was cast at a foe it could not reach). */
        public int next(java.util.Random random,java.util.function.IntPredicate fits){
            if(bag.isEmpty())refill(random);
            for(int i=bag.size()-1;i>=0;i--)if(fits.test(bag.get(i))){Collections.swap(bag,i,bag.size()-1);previous=bag.removeLast();return previous;}
            var spare=new ArrayList<Integer>();for(int i=1;i<=6;i++)if(fits.test(i))spare.add(i);
            if(spare.isEmpty()){previous=bag.removeLast();return previous;}
            previous=spare.get(random.nextInt(spare.size()));return previous;
        }
    }
    private BossEncounterRules(){}
}
