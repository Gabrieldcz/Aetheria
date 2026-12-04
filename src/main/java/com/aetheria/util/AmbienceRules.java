package com.aetheria.util;

/**
 * Que ar um lugar tem e quanto dele é desenhado. Puro (ids de bioma como texto, sem tipos do jogo), para que os testes de unidade possam
 * provar que todo bioma do mod tem uma atmosfera própria e que o orçamento de partículas continua pequeno.
 */
public final class AmbienceRules {
    public enum Mood {
        /** Em qualquer outro lugar: as partículas tênues no escuro que o mod sempre teve. */
        PLAIN(.2F),
        /** Bosque Prismático: iridescent motes and soft bright petals. */
        PRISM(1.3F),
        /** Floresta Lunar: vaga-lumes azul-prateados e névoa baixa, à noite. */
        MOON(1.1F),
        /** Floresta de Cinzas: brasas subindo devagar e cinzas à deriva. */
        CINDER(1.4F),
        /** Céu do Olimpo: faíscas douradas esparsas e nuvem fina ao vento. */
        OLYMPUS(.9F),
        /** O Nether e os salões abaixo dele: cinzas e faíscas de alma. */
        NETHER(.8F),
        END(.35F),
        /** Mar aberto, Atlântida, Maré-Vela: correntes de bolhas e, no escuro profundo, plâncton luminoso. */
        SEA(.6F),
        /** Desertos e dunas: areia levantada pelo vento. */
        DESERT(.8F),
        /** Desfiladeiro Rubro: poeira vermelha. */
        CANYON(.8F),
        /** Dunas de Ossos: pale bone dust. */
        BONE(.7F),
        /** Pântanos e o Charco Profundo: esporos e, à noite, fogos-fátuos. */
        SWAMP(.9F),
        /** Montanhas nevadas e o Cume Glacial: alguns flocos no ar. */
        SNOW(.9F),
        /** Selvas e matas fechadas: pólen de dia, vaga-lumes à noite. */
        JUNGLE(.8F),
        /** Pico das Tempestades: static in the air. */
        STORM(.7F);

        /** Partículas por tick na intensidade máxima. */
        public final float rate;
        Mood(float rate){this.rate=rate;}
    }
    /** Nunca mais do que este número de partículas num tick, qualquer que seja o acumulado. */
    public static final int MAX_PER_TICK=5;
    /** Com movimento reduzido o ar é mantido, rarefeito até esta fração. */
    public static final float CALM=.4F;

    /** A atmosfera de um bioma pelo caminho do seu id ("prism_forest", "desert", ...); as dimensões são decididas por quem chama. */
    public static Mood ofBiome(String path){
        if(path==null)return Mood.PLAIN;
        switch(path){
            case "prism_forest":return Mood.PRISM;
            case "moonlit_forest":return Mood.MOON;
            case "cinder_forest":return Mood.CINDER;
            case "olympus_heights":return Mood.OLYMPUS;
            case "cume_glacial":return Mood.SNOW;
            case "desfiladeiro_rubro":return Mood.CANYON;
            case "dunas_de_ossos":return Mood.BONE;
            case "charco_profundo":return Mood.SWAMP;
            case "pico_das_tempestades":return Mood.STORM;
            case "selva_esmeralda":case "mata_fechada":case "bosque_da_serpente":return Mood.JUNGLE;
            default:break;
        }
        if(path.contains("ocean")||path.contains("mare_vela")||path.contains("atlantis"))return Mood.SEA;
        if(path.contains("desert")||path.contains("badlands"))return Mood.DESERT;
        if(path.contains("swamp"))return Mood.SWAMP;
        if(path.contains("snowy")||path.contains("frozen")||path.contains("ice_spikes")||path.equals("grove")||path.endsWith("_peaks"))return Mood.SNOW;
        if(path.contains("jungle"))return Mood.JUNGLE;
        return Mood.PLAIN;
    }
    /** A fração da taxa cheia desenhada para as configurações do jogador: o controle de intensidade, reduzido pelo movimento reduzido. */
    public static float level(float intensity,boolean reducedMotion){
        if(!Float.isFinite(intensity))return 0;
        return Math.max(0,Math.min(1,intensity))*(reducedMotion?CALM:1F);
    }
    /**
     * Quantas partículas desenhar neste tick. {@code carry[0]} guarda a fração que sobrou dos ticks anteriores e é
     * atualizado, para que uma taxa de 0,2 dê uma partícula a cada cinco ticks em vez de nenhuma.
     */
    public static int spawn(Mood mood,float level,float[] carry){
        if(level<=0){carry[0]=0;return 0;}
        float total=carry[0]+mood.rate*level;int n=Math.min(MAX_PER_TICK,(int)total);
        carry[0]=Math.min(1F,total-n);
        return n;
    }
    /** A noite como o olho a vê: do anoitecer ao amanhecer, nos 24000 ticks do dia. */
    public static boolean night(long timeOfDay){long t=Math.floorMod(timeOfDay,24000L);return t>=12800&&t<23200;}

    private AmbienceRules(){}
}
