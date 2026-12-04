package com.aetheria.util;

/**
 * Os números e a engrenagem dos eventos dinâmicos do mundo (tempestades elementais, a Fenda dos Ecos, a caravana de Orun):
 * com que frequência um começa, quanto dura cada fase, o que uma tempestade faz a uma habilidade e como uma fenda ou uma caravana é
 * vencida. Puro, para que os testes unitários fixem tudo isso sem o jogo.
 */
public final class WorldEventRules {
    public enum Kind {
        STORM_FIRE("storm_fire","fire"),STORM_WATER("storm_water","water"),STORM_AIR("storm_air","air"),STORM_EARTH("storm_earth","earth"),
        RIFT("rift",""),CARAVAN("caravan","");
        /** O id usado por comandos e chaves de tradução, e o elemento que uma tempestade fortalece ("" para os outros). */
        public final String id,element;
        Kind(String id,String element){this.id=id;this.element=element;}
        public boolean storm(){return !element.isEmpty();}
        public static Kind of(String id){for(var k:values())if(k.id.equals(id))return k;return null;}
    }
    public enum Phase { WARNING, ACTIVE, OVER }

    /** Todo evento começa com vinte segundos de aviso; uma tempestade então sopra por três minutos. */
    public static final int WARNING_TICKS=400,STORM_TICKS=3600;
    /** Uma fenda que ninguém atende se fecha depois de cinco minutos; uma atendida tem mais quatro para ser selada. Um ataque dura no máximo quatro. */
    public static final int RIFT_TICKS=6000,RIFT_FIGHT_TICKS=4800,CARAVAN_TICKS=4800;
    public static final double STORM_RADIUS=96,RIFT_RADIUS=64,CARAVAN_RADIUS=48,RIFT_WAKE=14;
    /** O que uma tempestade soma às habilidades do próprio elemento, e ao elemento aparentado a ele (gelo numa tempestade da maré). */
    public static final double STORM_POWER=1.20,KIN_POWER=1.10;
    /** O primeiro evento espera dez minutos depois que o mundo começa; depois passam de dezoito a trinta minutos entre eventos. */
    public static final int FIRST_DELAY=12000,MIN_GAP=21600,MAX_GAP=36000;
    public static final int RIFT_WAVES=3;
    /** Uma tempestade com jogadores dentro desperta seu campeão neste ponto, pouco mais de um terço do caminho. */
    public static final double CHAMPION_CHANCE=.65;
    /**
     * Eventos que vêm sozinhos deixam os iniciantes em paz: nada começa perto de um personagem abaixo do nível 6, e uma
     * tempestade só desperta seu campeão (um elite de duzentos de vida ou mais) para alguém de nível 10 ou acima.
     * Eventos e campeões chamados por comando ignoram as duas regras.
     */
    public static final int MIN_LEVEL=6,CHAMPION_LEVEL=10;
    public static boolean eventFor(int level){return level>=MIN_LEVEL;}
    public static boolean championFor(int level,boolean forced){return forced||level>=CHAMPION_LEVEL;}
    /** Carga que um saqueador parado junto à carroça leva a cada segundo, de 100. */
    public static final int CARGO_LOSS=2;
    /**
     * As criaturas do catálogo que os eventos usam, por id: a espécie que é o próprio corpo de cada campeão (elemento ->
     * espécie; não estão no plano de spawn de nenhum bioma), o que sai de uma fenda (coisas de cripta, caverna e vazio) e o que
     * ataca uma caravana. Todas andam ou voam em terra e nenhuma pode ser domada; os testes unitários conferem estas listas com
     * o próprio catálogo.
     */
    public static final java.util.Map<String,String> CHAMPION_SPECIES=java.util.Map.of("earth",ChampionPoses.COLOSSUS,"fire",ChampionPoses.FLAME,"water",ChampionPoses.GUARDIAN,"air",ChampionPoses.GALE);
    public static final java.util.List<String> ECHOES=java.util.List.of("crypt_ghoul","skreecher","mimicube"),RAIDERS=java.util.List.of("thorn_cockatrice","komodo_dragon","root_scuttler","crypt_ghoul");

    public static Phase phase(long now,long start,int active){
        if(now<start+WARNING_TICKS)return Phase.WARNING;
        return now<start+WARNING_TICKS+active?Phase.ACTIVE:Phase.OVER;
    }
    /** Quanto tempo a parte ativa de um evento pode durar. */
    public static int active(Kind kind){return kind.storm()?STORM_TICKS:kind==Kind.RIFT?RIFT_TICKS:CARAVAN_TICKS;}
    /** Fração da fase atual que ainda falta, 1 no início e 0 no fim (a barra do evento). */
    public static float remaining(long now,long start,int active){
        if(now<start)return 1F;
        if(now<start+WARNING_TICKS)return 1F-(now-start)/(float)WARNING_TICKS;
        long into=now-start-WARNING_TICKS;
        return into>=active?0F:1F-into/(float)active;
    }
    /** Por quanto uma habilidade de {@code abilityElement} é multiplicada dentro de uma tempestade ativa de {@code stormElement}. */
    public static double power(String stormElement,String abilityElement){
        if(stormElement==null||abilityElement==null||stormElement.isEmpty()||abilityElement.isEmpty())return 1;
        if(stormElement.equals(abilityElement))return STORM_POWER;
        return kin(stormElement,abilityElement)?KIN_POWER:1;
    }
    /** Gelo é água que parou de se mover: uma tempestade da maré também o leva. */
    public static boolean kin(String stormElement,String abilityElement){return "water".equals(stormElement)&&"ice".equals(abilityElement);}
    public static boolean inside(double dx,double dz,double radius){return dx*dx+dz*dz<=radius*radius;}
    /** Qual evento uma rolagem em [0,1) inicia: uma tempestade seis vezes em dez (os quatro elementos por igual), uma fenda, ou a caravana. */
    public static Kind pick(double roll){
        double r=Math.max(0,Math.min(.999999,roll));
        if(r<.60)return new Kind[]{Kind.STORM_FIRE,Kind.STORM_WATER,Kind.STORM_AIR,Kind.STORM_EARTH}[(int)(r/.15)];
        return r<.85?Kind.RIFT:Kind.CARAVAN;
    }
    /** Ticks de calma depois que um evento termina, para uma rolagem em [0,1]. */
    public static int gap(double roll){return MIN_GAP+(int)Math.round(Math.max(0,Math.min(1,roll))*(MAX_GAP-MIN_GAP));}
    /** O tick em que uma tempestade que começou em {@code start} pode despertar seu campeão. */
    public static long championAt(long start){return start+WARNING_TICKS+STORM_TICKS*35L/100;}
    /** Ecos na onda 1..3 de uma fenda: mais a cada onda, um a mais para cada jogador extra que a atende, nunca uma multidão. */
    public static int waveSize(int wave,int players){return Math.min(8,2+Math.max(1,wave)+Math.max(0,players-1));}
    /** Saqueadores que atacam uma caravana. */
    public static int raiders(int players){return Math.min(7,3+Math.max(1,players));}
    public static int cargo(int cargo,int raidersAtWagon){return Math.max(0,cargo-Math.max(0,raidersAtWagon)*CARGO_LOSS);}
    /** Esmeraldas que o caravaneiro paga pelo que foi salvo: quatro por uma carroça quase vazia, doze por uma intacta. */
    public static int caravanEmeralds(int cargo){return 4+Math.max(0,Math.min(100,cargo))*8/100;}
    /** Essências que uma fenda selada deixa: duas, ou três quando a rolagem em [0,1) cai no terço de cima. */
    public static int riftEssences(double roll){return roll>=2/3.0?3:2;}

    private WorldEventRules(){}
}
