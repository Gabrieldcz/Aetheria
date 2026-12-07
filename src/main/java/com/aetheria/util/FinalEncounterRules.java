package com.aetheria.util;
import java.util.*;
/** Só o encontro final. Vinte ticks = um segundo. */
public final class FinalEncounterRules {
 public static final List<String> CHAPTERS=List.of("hist_01_despertar","hist_02_mapa_partido","hist_03_selo_memoria","hist_04_selo_cinza","hist_05_selo_mare","hist_06_selo_raiz","hist_07_selo_vazio");
 public static int phase(float hp,float max){return hp>max*.75?1:hp>max*.5?2:hp>max*.25?3:4;}
 public static int warning(int phase){return Math.max(14,30-4*(phase-1));}
 public static int signature(int phase){return switch(phase){case 1->2;case 2->1;case 3->7;default->8;};}
 public static double safeRadius(int phase,boolean tide){return (tide?14:11)-(phase-1)*2;}
 public static int silenceGap(int phase){return phase==4?14:20;}
 public static int silenceHits(int phase){return phase==4?3:2;}
 public static double silenceRadius(int phase,boolean memory){return phase==4?(memory?5.2:6.6):(memory?3.6:5);}
 public static float silenceDamage(int phase){return phase==4?14:10;}
 public static int arenaWardEnd(){return 90;}
 public static double refugeOffset(int phase){return (phase-1)*3;}
 public static double enrage(int ticks,boolean voidSeal){return 1+Math.clamp((ticks-(voidSeal?6000:2400))/4800.0,0,.35);}
 public static boolean access(Collection<String> claimed){return claimed.containsAll(CHAPTERS);}
 /** Ciclo aéreo: ele sobe, conjura do ar enquanto flutua (intocável), desce devagar e fica no chão, vulnerável. */
 public static final int RISE_TICKS=30,FALL_TICKS=70,LANDING_TICKS=48,TAUNT_TICKS=56;
 public static int airCasts(int phase){return phase>=3?3:2;}
 public static int groundWindow(int phase){return 160-15*(phase-1);}
 public static double airHeight(int phase){return 5.5+.5*Math.min(phase,3);}
 /** The End's exit portal sits on block 0,0: in the End he keeps this far from its centre, in the air and where he lands. */
 public static final double EXIT_CLEAR=9;
 /** A point (x,z) in the End pushed straight out from the exit portal to {@link #EXIT_CLEAR}, if it is closer (south if dead centre). */
 public static double[] clearOfExitPortal(double x,double z){double dx=x-.5,dz=z-.5,d=Math.sqrt(dx*dx+dz*dz);if(d>=EXIT_CLEAR)return new double[]{x,z};if(d<1e-6)return new double[]{.5,.5+EXIT_CLEAR};return new double[]{.5+dx/d*EXIT_CLEAR,.5+dz/d*EXIT_CLEAR};}
 public static double orbitRadius(int phase){return 9.5-.5*phase;}
 /** Subida: um agachamento no chão, depois um impulso suavizado com uma leve passada do ponto; 0..1 da escalada. */
 public static double riseLift(int tick){if(tick<8)return 0;double x=Math.min(1,(tick-8)/(double)(RISE_TICKS-8))-1;return 1+2.2*x*x*x+1.2*x*x;}
 /** Queda: suavização lenta de entrada e saída do ar até o chão; 0..1 da descida. */
 public static double fallProgress(int tick){double x=Math.clamp(tick/(double)FALL_TICKS,0,1);return x*x*(3-2*x);}
 private FinalEncounterRules(){}
}
