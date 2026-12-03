package com.aetheria.util;
import java.util.*;

/**
 * Estados elementais deixados pelas habilidades de classe e as reações que os consomem. Puro, para que tooltips, testes e o
 * servidor leiam a mesma tabela. Os cinco primeiros estados são os originais e mantêm seus ordinais (a máscara de rede
 * depende deles); água, terra e ar foram adicionados com as classes elementais.
 */
public final class ComboRules {
    public enum State {
        BURN("Em Chamas",0xFF7A2E),CHILL("Congelado",0x8FE3FF),SHOCK("Eletrizado",0xB9D4FF),EXPOSE("Exposto",0xE38FC1),STAGGER("Atordoado",0xE8C46A),
        SOAKED("Encharcado",0x2F6BE0),FRACTURED("Trincado",0xD9953A),WINDSWEPT("Em Vendaval",0x66E0C2);
        public final String label;public final int color;
        State(String label,int color){this.label=label;this.color=color;}
    }
    public static final int STATE_TICKS=100;
    /** Dano recebido enquanto Exposto, de qualquer fonte que seja jogador. */
    public static final float EXPOSE_BONUS=1.15F;
    /** O que uma reação faz além do dano; o servidor decide por isto, nunca pelo nome exibido. */
    public enum Kind { OVERLOAD, THERMAL, SHATTER, FINISHER, ARC, VAPORIZE, CONDUCT, DEEP_FREEZE, MAGMA, MUD, SWIRL, COLLAPSE }
    /** {@code spread} é o estado que um Swirl leva a tudo ao redor do alvo (null para todas as outras reações). */
    public record Reaction(String name,float multiplier,Set<State> consumed,boolean splash,int color,Kind kind,State spread){
        public Reaction(String name,float multiplier,Set<State> consumed,boolean splash,int color,Kind kind){this(name,multiplier,consumed,splash,color,kind,null);}
    }
    /**
     * The colour of a reaction's number over the target: its own for each of the twelve, so a glance tells which one
     * went off (the flash of the reaction itself keeps the colour {@link #react} gives it).
     */
    public static int numberColor(Kind k){
        return switch(k){
            case OVERLOAD->0xFFD36A;case THERMAL->0xFFB08A;case SHATTER->0x9FE8FF;case FINISHER->0xF2C84B;case ARC->0xB9A8FF;
            case VAPORIZE->0xE8F4FF;case CONDUCT->0x6FC3FF;case DEEP_FREEZE->0x7FB8FF;case MAGMA->0xFF6A1A;case MUD->0xB08A5A;
            case SWIRL->0x66E0C2;case COLLAPSE->0xD9953A;
        };
    }
    /** The one sound of each reaction (and its pitch), heard where it went off: twelve reactions, twelve sounds. */
    public static String sound(Kind k){
        return switch(k){
            case OVERLOAD->"solar_fall";case THERMAL->"ward_break";case SHATTER->"frost_shatter";case FINISHER->"stun_crash";case ARC->"weapon_storm";
            case VAPORIZE->"react_steam";case CONDUCT->"spark_zap";case DEEP_FREEZE->"ice_tomb";case MAGMA->"magma_erupt";case MUD->"react_mud";
            case SWIRL->"react_swirl";case COLLAPSE->"react_collapse";
        };
    }
    public static float pitch(Kind k){return switch(k){case THERMAL->1.35F;case SHATTER->1.15F;case ARC->1.25F;case CONDUCT->1.1F;case OVERLOAD->1.2F;default->1F;};}
    /**
     * Ticks a reaction that consumes nothing (an arc on a foe already shocked, a swirl of a state that stays) rests on
     * the same target: a field that pulses fast sets it off once a second, not on every pulse.
     */
    public static final int REACTION_REST=20;
    public static boolean rests(Reaction r,long last,long now){return r!=null&&r.consumed().isEmpty()&&now-last<REACTION_REST;}
    /** Raio dentro do qual um Swirl espalha seu estado, e o número de alvos molhados que um arco de Conductivity alcança. */
    public static final double SWIRL_RADIUS=4.5;
    public static final int CONDUCT_JUMPS=3;
    public static State applies(String effect){
        return switch(effect){
            case "firebolt","meteor","flask","firepool","bigbomb",
                 "emberlance","flametorrent","magmaeruption","firedash","ashmantle","chaincombust","supernova" -> State.BURN;
            case "frostbolt","roots","chronobolt","stasis","frostflask","lullaby",
                 "glacialprison","iceshard","frostspikes","blizzard","icelance","crystalarmor","frozentomb","absolutezero" -> State.CHILL;
            case "chain","sparkbolt","stormbolt","thunder","tempest","stormdash","balllightning","staticfield","turret","cyclone" -> State.SHOCK;
            case "mark","curse","notebolt","dissonance","acidflask","poisonbolt","poisoncloud",
                 "riftslash","voidstep","shadowecho","silenceveil","voidrend" -> State.EXPOSE;
            case "smash","jumpslam","skydive","wave","updraft","holywave","harpoon","echonote",
                 "pillar","gravitywell" -> State.STAGGER;
            case "waterwhip","tidalwave","geyser","tidesurf","maelstrom" -> State.SOAKED;
            case "rockthrow","fissure","rockprison","earthquake","basaltskin","earthwall" -> State.FRACTURED;
            case "windblade","gustdeflect","tornado","vacuum","galebarrage","stormeye" -> State.WINDSWEPT;
            default -> null;
        };
    }
    /** Efeitos que finalizam presas atordoadas. */
    private static final Set<String> FINISHERS=Set.of("execute","impale","skydive","smite","harvest","delayedblast","whirl","voidrend","icelance");
    /** Golpes pesados o bastante para derrubar pedra rachada: martelos, impactos, rochas arremessadas, tremores. */
    private static final Set<String> CRUSHERS=Set.of("smash","jumpslam","skydive","wave","rockthrow","earthquake","pillar","rockprison","frozentomb");
    /** Os novos golpes de pedra e gelo que estilhaçam um alvo congelado como uma arma faria (os esmagadores mais antigos mantêm as regras antigas). */
    private static final Set<String> ROCK=Set.of("rockthrow","earthquake","pillar","rockprison","frozentomb","icelance","absolutezero");
    /** Elementos que uma corrente de ar pode tirar de um inimigo e levar aos vizinhos, na ordem de preferência. */
    private static final List<State> CARRIED=List.of(State.BURN,State.SHOCK,State.CHILL,State.SOAKED);
    public static boolean crusher(String effect){return CRUSHERS.contains(effect);}
    private static boolean pair(Set<State> present,State own,State a,State b){return present.contains(a)&&own==b||present.contains(b)&&own==a;}
    /** @param melee se o golpe é de arma (coreografia de corte, pesada ou marcial) */
    public static Reaction react(String effect,boolean melee,Set<State> present){
        State own=applies(effect);
        if(pair(present,own,State.BURN,State.SHOCK))return new Reaction("Sobrecarga",1.4F,EnumSet.of(State.BURN,State.SHOCK),true,0xFFD36A,Kind.OVERLOAD);
        if(pair(present,own,State.BURN,State.SOAKED))return new Reaction("Vaporização",1.45F,EnumSet.of(State.BURN,State.SOAKED),true,0xE8F4FF,Kind.VAPORIZE);
        if(pair(present,own,State.SHOCK,State.SOAKED))return new Reaction("Condutividade",1.25F,EnumSet.of(State.SHOCK),false,0x8FD0FF,Kind.CONDUCT);
        if(pair(present,own,State.CHILL,State.SOAKED))return new Reaction("Congelamento Profundo",1.15F,EnumSet.of(State.SOAKED),false,0xC8F2FF,Kind.DEEP_FREEZE);
        if(present.contains(State.CHILL)&&own==State.BURN)return new Reaction("Choque Térmico",1.3F,EnumSet.of(State.CHILL),false,0xFFFFFF,Kind.THERMAL);
        if(pair(present,own,State.BURN,State.FRACTURED))return new Reaction("Escória",1.4F,EnumSet.of(State.FRACTURED),true,0xFF8A2A,Kind.MAGMA);
        if(pair(present,own,State.SOAKED,State.FRACTURED))return new Reaction("Atolamento",1.2F,EnumSet.of(State.SOAKED,State.FRACTURED),false,0x8A6A45,Kind.MUD);
        if(present.contains(State.FRACTURED)&&(CRUSHERS.contains(effect)||melee&&CastMotion.style(effect)==CastMotion.Style.HEAVY))return new Reaction("Desmoronamento",1.4F,EnumSet.of(State.FRACTURED),false,State.FRACTURED.color,Kind.COLLAPSE);
        // O ar tira um elemento do alvo e o leva aos vizinhos; um golpe elemental num alvo já
        // preso numa ventania faz o mesmo com o seu próprio elemento.
        if(own==State.WINDSWEPT)for(State s:CARRIED)if(present.contains(s))return new Reaction("Dispersão",1.25F,EnumSet.noneOf(State.class),false,s.color,Kind.SWIRL,s);
        if(present.contains(State.WINDSWEPT)&&own!=null&&CARRIED.contains(own))return new Reaction("Dispersão",1.25F,EnumSet.of(State.WINDSWEPT),false,own.color,Kind.SWIRL,own);
        if(present.contains(State.CHILL)&&melee)return new Reaction("Estilhaço",1.5F,EnumSet.of(State.CHILL),false,State.CHILL.color,Kind.SHATTER);
        if(present.contains(State.CHILL)&&ROCK.contains(effect))return new Reaction("Estilhaço",1.5F,EnumSet.of(State.CHILL),false,State.CHILL.color,Kind.SHATTER);
        if(present.contains(State.STAGGER)&&FINISHERS.contains(effect))return new Reaction("Golpe Certeiro",1.35F,EnumSet.of(State.STAGGER),false,State.STAGGER.color,Kind.FINISHER);
        if(present.contains(State.SHOCK)&&own==State.SHOCK&&!present.contains(State.CHILL))return new Reaction("Arco Voltaico",1.2F,EnumSet.noneOf(State.class),true,State.SHOCK.color,Kind.ARC);
        return null;
    }
    /** Linhas em pt-BR para o inspetor de habilidades. */
    public static List<String> describe(String effect,boolean melee){
        var out=new ArrayList<String>();State own=applies(effect);
        if(own!=null)out.add("Deixa o alvo "+own.label+" por "+STATE_TICKS/20+" s.");
        if(own==State.SHOCK){out.add("Contra alvo Em Chamas: Sobrecarga (x1,4 e explosão).");out.add("Contra alvo Encharcado: Condutividade (x1,25; o raio salta para até "+CONDUCT_JUMPS+" alvos molhados).");}
        if(own==State.BURN){
            out.add("Contra alvo Eletrizado: Sobrecarga (x1,4). Contra Congelado: Choque Térmico (x1,3).");
            out.add("Contra alvo Encharcado: Vaporização (x1,45 e nuvem de vapor que cega). Contra Trincado: Escória (x1,4, explosão de rocha derretida).");
        }
        if(own==State.SOAKED){
            out.add("Contra alvo Em Chamas: Vaporização (x1,45). Contra Eletrizado: Condutividade (x1,25).");
            out.add("Contra alvo Congelado: Congelamento Profundo (lentidão extrema). Contra Trincado: Atolamento (sem pulo e quase parado).");
        }
        if(own==State.CHILL)out.add("Contra alvo Encharcado: Congelamento Profundo (x1,15, lentidão extrema; prepara Estilhaço).");
        if(own==State.FRACTURED){out.add("Contra alvo Em Chamas: Escória (x1,4 em área). Contra Encharcado: Atolamento (x1,2).");out.add("Alvos Trincados sofrem Desmoronamento de golpes pesados e rochas (x1,4 e ficam Expostos).");}
        if(own==State.WINDSWEPT)out.add("Contra alvo Em Chamas, Eletrizado, Congelado ou Encharcado: Dispersão (x1,25 e espalha o estado a "+String.valueOf(SWIRL_RADIUS).replace('.',',')+" m).");
        if(own!=null&&CARRIED.contains(own))out.add("Contra alvo Em Vendaval: Dispersão (espalha "+own.label+" aos inimigos próximos).");
        if(CRUSHERS.contains(effect)||melee&&CastMotion.style(effect)==CastMotion.Style.HEAVY)out.add("Contra alvo Trincado: Desmoronamento (x1,4 e Exposto).");
        if(melee||ROCK.contains(effect))out.add("Contra alvo Congelado: Estilhaço (x1,5).");
        if(FINISHERS.contains(effect))out.add("Contra alvo Atordoado: Golpe Certeiro (x1,35).");
        if(own==State.EXPOSE)out.add("Alvos Expostos recebem +15% de dano de jogadores.");
        return out;
    }
    private ComboRules(){}
}
