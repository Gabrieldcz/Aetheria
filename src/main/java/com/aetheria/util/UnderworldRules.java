package com.aetheria.util;

/**
 * Regras puras dos chefes do Submundo (Hades, Cérbero, Caronte) e dos minichefes errantes (Matriarca Aracnídea,
 * Cavaleiro Sem Cabeça): fases, o golpe que cada um tira da luta, e tempos. Coberto por UnderworldRulesTest.
 */
public final class UnderworldRules {
    // ---------------------------------------------------------------- Hades
    public static final int H_SWEEP=1,H_PHLEGETHON=2,H_CHAINS=3,H_SOUL_RAIN=4,H_RAISE=5,H_HELM=6,H_JUDGEMENT=7,H_THROW=8;
    // ---------------------------------------------------------------- Cérbero
    public static final int C_POUNCE=1,C_BREATH=2,C_HOWL=3,C_PYRES=4;
    // ---------------------------------------------------------------- Caronte
    public static final int K_OAR=1,K_TOLL=2,K_STYX=3,K_SHADES=4,K_FERRY=5;
    // ---------------------------------------------------------------- Matriarca Aracnídea
    public static final int B_WEB=1,B_POUNCE=2,B_BROOD=3,B_VENOM=4;
    // ---------------------------------------------------------------- Cavaleiro Sem Cabeça
    public static final int N_CHARGE=1,N_PUMPKINS=2,N_CLEAVE=3,N_CRY=4;
    // ---------------------------------------------------------------- Rei Escorpião
    public static final int S_TAIL=1,S_CLAWS=2,S_BURROW=3,S_STORM=4;
    // ---------------------------------------------------------------- Wendigo and the Bruxa do Pântano
    public static final int W_LUNGE=1,W_BREATH=2,W_HOWL=3,W_SPIKES=4;
    public static final int G_HEX=1,G_CURSE=2,G_FROGS=3,G_BREW=4,G_BOG=5;
    // ---------------------------------------------------------------- Zeus
    public static final int Z_BOLT=1,Z_STORM=2,Z_SHOCK=3,Z_HARPIES=4,Z_LEAP=5,Z_CHAIN=6,Z_TEMPEST=7,Z_GUST=8;
    // ---------------------------------------------------------------- Cronos, o Titã do Tártaro
    public static final int T_SCYTHE=1,T_SANDS=2,T_REWIND=3,T_DEVOUR=4,T_STOMP=5,T_AGES=6,T_STOP=7,T_DIAL=8;
    // ---------------------------------------------------------------- Medusa
    public static final int M_GAZE=1,M_ARROWS=2,M_TAIL=3,M_VENOM=4,M_SNAKES=5;
    /** Os finais do arco (Hades, Zeus, Cronos): golpes mais pesados, pausas mais curtas, nunca enganados por esconderijos. */
    public static boolean finale(String boss){return boss.equals("hades")||boss.equals("zeus")||boss.equals("cronos");}

    /** Três fases: acima de dois terços, acima de um terço, o resto. */
    public static int phase(float hp,float max){float f=max<=0?0:hp/max;return f>2/3F?1:f>1/3F?2:3;}
    /** Ticks que cada golpe dura, aviso incluído (o chefe se compromete com ele e não pode começar outro). */
    public static int length(String boss,int move){
        return switch(boss){
            case "hades"->switch(move){case H_SWEEP->34;case H_PHLEGETHON->52;case H_CHAINS->62;case H_SOUL_RAIN->54;case H_RAISE->40;case H_HELM->84;case H_JUDGEMENT->86;case H_THROW->32;default->20;};
            case "cerberus"->switch(move){case C_POUNCE->34;case C_BREATH->58;case C_HOWL->34;case C_PYRES->46;default->20;};
            case "charon"->switch(move){case K_OAR->32;case K_TOLL->56;case K_STYX->54;case K_SHADES->30;case K_FERRY->26;default->20;};
            case "brood_mother"->switch(move){case B_WEB->30;case B_POUNCE->32;case B_BROOD->32;case B_VENOM->44;default->20;};
            case "headless_knight"->switch(move){case N_CHARGE->40;case N_PUMPKINS->50;case N_CLEAVE->32;case N_CRY->34;default->20;};
            case "zeus"->switch(move){case Z_BOLT->30;case Z_STORM->56;case Z_SHOCK->50;case Z_HARPIES->34;case Z_LEAP->52;case Z_CHAIN->40;case Z_TEMPEST->96;case Z_GUST->30;default->20;};
            case "wendigo"->switch(move){case W_LUNGE->34;case W_BREATH->52;case W_HOWL->36;case W_SPIKES->44;default->20;};
            case "swamp_hag"->switch(move){case G_HEX->46;case G_CURSE->30;case G_FROGS->32;case G_BREW->40;case G_BOG->48;default->20;};
            case "scorpion_king"->switch(move){case S_TAIL->34;case S_CLAWS->30;case S_BURROW->64;case S_STORM->40;default->20;};
            case "cronos"->switch(move){case T_SCYTHE->36;case T_SANDS->46;case T_REWIND->70;case T_DEVOUR->66;case T_STOMP->64;case T_AGES->40;case T_STOP->62;case T_DIAL->DIAL_START+DIAL_STEP*DIAL_STEPS+DIAL_STEP+6;default->20;};
            case "medusa"->switch(move){case M_GAZE->46;case M_ARROWS->34;case M_TAIL->30;case M_VENOM->42;case M_SNAKES->30;default->20;};
            default->20;
        };
    }
    /** Pausa entre golpes: mais curta nas fases finais e à medida que a luta se arrasta, nunca abaixo de 18 ticks. */
    public static int recovery(int phase,int combatTicks,boolean mini){
        int base=(mini?46:40)-8*(phase-1);
        return Math.max(18,(int)(base/BossEncounterRules.enrage(combatTicks)));
    }

    /**
     * Hades lê a luta: o bidente de perto, o rio de fogo e o bidente arremessado à distância, correntes para quem
     * se mantém longe, a chuva de almas sobre quem acampa, os mortos quando tem poucos, o elmo das trevas a partir da fase 2 e o julgamento
     * como assinatura da fase 3 a cada terceiro golpe. Nunca o mesmo golpe três vezes seguidas.
     */
    public static int hadesMove(double d,int still,int minions,int phase,boolean signatureTurn,int last,int repeats,double roll){
        double[] s=new double[9];
        s[H_SWEEP]=d<6?3:d<8?.8:0;
        s[H_PHLEGETHON]=d>4?1.6+(d>10?.6:0):.4;
        s[H_CHAINS]=d>7&&d<16?1.7:.3;
        s[H_SOUL_RAIN]=1+(still>30?1.4:0);
        s[H_RAISE]=minions<(phase>=2?3:2)?1.1:0;
        s[H_HELM]=phase>=2?1.3:0;
        s[H_JUDGEMENT]=phase>=3?(signatureTurn?4:.6):0;
        s[H_THROW]=d>9?1.8:0;
        return pick(s,last,repeats,roll);
    }
    public static int cerberusMove(double d,int still,int phase,int last,int repeats,double roll){
        double[] s=new double[5];
        s[C_POUNCE]=d>4&&d<14?2.2:.4;
        s[C_BREATH]=d<9?2.4:.3;
        s[C_HOWL]=d<6?1.1:.4;
        s[C_PYRES]=phase>=2?1.4+(still>30?1:0):0;
        return pick(s,last,repeats,roll);
    }
    public static int charonMove(double d,int hidden,int minions,int phase,int last,int repeats,double roll){
        double[] s=new double[6];
        s[K_OAR]=d<5?3:.2;
        s[K_TOLL]=1.4;
        s[K_STYX]=d<12?1.6:.4;
        s[K_SHADES]=phase>=2&&minions<2?1.3:0;
        s[K_FERRY]=d>12||hidden>40?3:0;
        return pick(s,last,repeats,roll);
    }
    public static int broodMove(double d,int minions,int phase,int last,int repeats,double roll){
        double[] s=new double[5];
        s[B_WEB]=d>3?1.8:.5;
        s[B_POUNCE]=d>3&&d<12?2:.3;
        s[B_BROOD]=minions<(phase>=2?4:2)?1.4:0;
        s[B_VENOM]=1.2;
        return pick(s,last,repeats,roll);
    }
    public static int knightMove(double d,int still,int phase,int last,int repeats,double roll){
        double[] s=new double[5];
        s[N_CHARGE]=d>5?2.4:.3;
        s[N_PUMPKINS]=d>4?1.5+(still>30?1:0):.4;
        s[N_CLEAVE]=d<5?3:0;
        s[N_CRY]=phase>=2?1:0;
        return pick(s,last,repeats,roll);
    }
    /**
     * Zeus também lê a luta: a rajada e o salto de perto, o raio arremessado à distância, a tempestade sobre quem fica parado,
     * harpias quando tem poucas, a onda de choque (pule-a) quando está cercado, relâmpago em cadeia a partir da fase 2 quando vários lutam com ele,
     * e a tempestade giratória como assinatura da fase 3 a cada terceiro golpe.
     */
    public static int zeusMove(double d,int still,int minions,int players,int phase,boolean signatureTurn,int last,int repeats,double roll){
        double[] s=new double[9];
        s[Z_BOLT]=d>6?2:.4;
        s[Z_STORM]=1+(still>30?1.4:0);
        s[Z_SHOCK]=d<7?1.6:.5;
        s[Z_HARPIES]=minions<2?1:0;
        s[Z_LEAP]=d>5&&d<16?1.4:.3;
        s[Z_CHAIN]=phase>=2?1+(players>1?1:0):0;
        s[Z_TEMPEST]=phase>=3?(signatureTurn?4:.6):0;
        s[Z_GUST]=d<5?2.2:0;
        return pick(s,last,repeats,roll);
    }
    /** Os raios da tempestade: quatro faixas a partir do centro, giradas mais 30 graus em cada um dos seus três pulsos. */
    public static double tempestAngle(int pulse,int spoke,double start){return start+pulse*Math.PI/6+spoke*Math.PI/2;}
    /** O wendigo caça: avança sobre quem se mantém longe, sopro congelante de perto, o uivo quando ferido, espinhos de gelo sobre quem acampa. */
    public static int wendigoMove(double d,int still,int phase,int last,int repeats,double roll){
        double[] s=new double[5];
        s[W_LUNGE]=d>4&&d<14?2.4:.3;
        s[W_BREATH]=d<8?2.2:.2;
        s[W_HOWL]=phase>=2?1.2:.3;
        s[W_SPIKES]=1+(still>30?1.4:0);
        return pick(s,last,repeats,roll);
    }
    /** A bruxa mantém distância: maldições lançadas de longe, uma praga em linha, sapos quando está sozinha, uma poção para escapar quando encurralada. */
    public static int hagMove(double d,int minions,float hp,int phase,int last,int repeats,double roll){
        double[] s=new double[6];
        s[G_HEX]=2;
        s[G_CURSE]=d>4?1.4:.5;
        s[G_FROGS]=minions<3?1.2:0;
        s[G_BREW]=d<4||hp<.4F?2:.2;
        s[G_BOG]=phase>=2?1.3:0;
        return pick(s,last,repeats,roll);
    }
    /** O rei do deserto: garras de perto, o ferrão em quem fica parado, escavando por baixo de quem se mantém longe. */
    public static int scorpionMove(double d,int still,int phase,int last,int repeats,double roll){
        double[] s=new double[5];
        s[S_TAIL]=1.5+(still>30?1.2:0);
        s[S_CLAWS]=d<5?3:0;
        s[S_BURROW]=d>8?2.2:.4;
        s[S_STORM]=phase>=2?1.2:0;
        return pick(s,last,repeats,roll);
    }
    /**
     * Cronos lê a luta: a foice de perto, o puxão devorador para quem se mantém longe, areias do tempo sobre quem acampa,
     * as duas ondas do pisão (pule-as), as eras devoradas quando tem poucos, a partir da fase 2 o relógio parado e o retrocesso
     * quando perdeu bastante ultimamente, e na fase 3 o mostrador como assinatura a cada terceiro golpe.
     */
    public static int cronosMove(double d,int still,int minions,int phase,boolean signatureTurn,double lostRecently,int last,int repeats,double roll){
        double[] s=new double[9];
        s[T_SCYTHE]=d<6?3:d<9?.8:0;
        s[T_SANDS]=1.2+(still>30?1.2:0);
        s[T_REWIND]=phase>=2&&lostRecently>=REWIND_MIN?2.2:0;
        s[T_DEVOUR]=d>7&&d<18?1.7:.3;
        s[T_STOMP]=d<9?1.5:.5;
        s[T_AGES]=minions<(phase>=2?3:2)?1:0;
        s[T_STOP]=phase>=2?1.2:0;
        s[T_DIAL]=phase>=3?(signatureTurn?4:.6):0;
        return pick(s,last,repeats,roll);
    }
    /** O retrocesso só vale a pena depois de perder esta fração da vida nos últimos dez segundos. */
    public static final double REWIND_MIN=.06;
    /**
     * Vida que o retrocesso devolve: o que ele perdeu nos últimos dez segundos, no máximo 8% da vida, e nada se
     * a canalização foi interrompida (4% da vida dele causados enquanto ele volta o relógio).
     */
    public static float rewindHeal(float lostRecently,float max,float takenDuringChannel){
        if(rewindBroken(takenDuringChannel,max))return 0;
        return Math.max(0,Math.min(lostRecently,max*.08F));
    }
    public static boolean rewindBroken(float takenDuringChannel,float max){return takenDuringChannel>=max*.04F;}
    /** O mostrador: dois ponteiros opostos que saltam uma hora (30 graus) por passo, cada um avisado um passo antes de golpear. */
    public static final int DIAL_START=4,DIAL_STEP=14,DIAL_STEPS=8;
    /** F5: the dial starts on one of the twelve hour lines of the vault's floor (it began at any angle). */
    public static double dialStart(double roll){return Math.floor(Math.clamp(roll,0,.999999)*12)*Math.PI/6;}
    /** Every warned blow of the underworld gives at least this many ticks to react (the F5 floor, as the realm bosses). */
    public static final int MIN_WARNING=14;
    public static double dialAngle(int step,int hand,double start){return start+step*Math.PI/6+hand*Math.PI;}
    /** Medusa mantém distância: flechas de longe, a cauda de perto, o olhar com frequência, veneno sobre quem acampa, cobras de pedra a partir da fase 2. */
    public static int medusaMove(double d,int still,int minions,int phase,int last,int repeats,double roll){
        double[] s=new double[6];
        s[M_GAZE]=1.4+(phase>=2?.6:0);
        s[M_ARROWS]=d>5?2:.5;
        s[M_TAIL]=d<4.5?3:0;
        s[M_VENOM]=1+(still>30?1.2:0);
        s[M_SNAKES]=phase>=2&&minions<3?1.1:0;
        return pick(s,last,repeats,roll);
    }
    /**
     * O olhar transforma em pedra quem estiver olhando para ela quando ele se abre: a direção do olhar do jogador e a direção até os olhos dela
     * (ambas normalizadas) concordam dentro de uns ~57 graus. Olhar para outro lado, ou para o chão, é seguro.
     */
    public static boolean meetsGaze(double lookX,double lookY,double lookZ,double toX,double toY,double toZ){
        double len=Math.sqrt(toX*toX+toY*toY+toZ*toZ);if(len<1e-6)return true;
        return (lookX*toX+lookY*toY+lookZ*toZ)/len>.55;
    }
    /** Sorteio ponderado pelas pontuações; um golpe usado duas vezes seguidas é deixado de lado na terceira. */
    static int pick(double[] s,int last,int repeats,double roll){
        if(last>0&&last<s.length&&repeats>=1)s[last]=0;
        double total=0;for(int i=1;i<s.length;i++)total+=Math.max(0,s[i]);
        if(total<=0){for(int i=1;i<s.length;i++)if(i!=last)return i;return 1;}
        double at=Math.clamp(roll,0,.999999)*total;
        for(int i=1;i<s.length;i++){at-=Math.max(0,s[i]);if(at<0)return i;}
        return s.length-1;
    }

    /** O pedágio de Caronte: carregar um óbolo paga o barqueiro e a marca passa sem causar dano. */
    public static float tollDamage(boolean paid,float base){return paid?0:base;}
    /** Ondulação do Estige: a frente está a {@code front} blocos; um jogador no chão dentro da faixa é atingido uma vez. */
    public static boolean ripple(double distance,double front,boolean onGround){return onGround&&Math.abs(distance-front)<1.1;}
    /** Frente de uma ondulação que percorre {@code radius} blocos em {@code travel} ticks, {@code t} ticks depois de começar. */
    public static double front(int t,double radius,int travel){return t<0?-1:radius*Math.min(1,t/(double)travel);}
    /** As correntes de Hades arrastam quem está ao alcance um pouco em direção a ele a cada tick, com mais força quanto mais longe (nunca além dele). */
    public static double chainPull(double distance){return distance<2.5||distance>16?0:.12+.1*Math.min(1,distance/16);}
    /** Vida dos chefes: Hades para o fim do arco, o cão do portão, o barqueiro, os errantes. */
    public static double health(String boss){return switch(boss){case "hades"->900;case "cerberus"->440;case "charon"->380;case "brood_mother"->300;case "headless_knight"->320;case "scorpion_king"->360;case "zeus"->1000;case "wendigo"->340;case "swamp_hag"->280;case "cronos"->1300;case "medusa"->320;default->200;};}
    /** Golpes físicos ×1.6 (a armadura absorve a maior parte deles, a magia não); os finais do arco batem ainda 15% mais forte. */
    public static float blowScale(boolean magic,boolean mini){return (magic?1F:1.6F)*(mini?1F:1.15F);}
    /** As revanches nos altares ficam mais difíceis: +15% de vida e +10% de dano por vitória anterior, até cinco. */
    public static double rematchHealth(int level){return 1+.15*Math.clamp(level,0,5);}
    public static float rematchDamage(int level){return 1+.10F*Math.clamp(level,0,5);}
    /** Rolagens extras da tabela de loot do chefe numa vitória de revanche: uma a cada duas vitórias anteriores, no máximo duas. */
    public static int rematchBonusRolls(int level){return Math.min(2,Math.max(0,level)/2+(level>0?1:0));}
    /** Minichefes errantes: nunca mais perto do que isto de outro, e um período de calma por jogador entre aparições. */
    public static final int WANDER_GAP=160,WANDER_COOLDOWN=24000;
    /** Um minichefe errante pode aparecer para um jogador no máximo uma vez por recarga, raramente, com chance maior na lua cheia. */
    public static boolean wanderSpawn(long now,long lastSeen,double roll,boolean fullMoon){
        if(now-lastSeen<WANDER_COOLDOWN)return false;
        return roll<(fullMoon?.012:.004);
    }
    private UnderworldRules(){}
}
