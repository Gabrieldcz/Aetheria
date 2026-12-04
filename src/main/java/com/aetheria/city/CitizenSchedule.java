package com.aetheria.city;

/**
 * O dia dos moradores de uma cidade, sem o mundo: o que um morador ou um mercador faz numa dada hora, que turno um
 * guarda cumpre e por quanto tempo a cidade se lembra dos delitos de um jogador. Puro, para as regras terem teste unitário
 * (CitizenScheduleTest); city/CityStreetLife transforma cada resposta num lugar para onde ir.
 * O tempo é o tick do dia (0 = seis da manhã, 6000 meio-dia, 12000 anoitecer, 18000 meia-noite).
 */
public final class CitizenSchedule {
    public enum Activity {SLEEP,WAKE,WORK,LUNCH,ERRAND,SOCIAL,TEMPLE,EVENING,FESTA,HOME}
    /** TOWER: um arqueiro sentinela na plataforma de uma torre de vigia (CityDefense); nunca entra na escala da guarda. */
    public enum Duty {GATE,PATROL_INNER,PATROL_OUTER,PLAZA,REST,TOWER}

    /**
     * Um temperamento tirado da seed do cidadão: quando acorda (até meia hora para mais ou para menos, para que uma rua esvazie e encha
     * aos poucos e não num só tick), se passa as noites na praça, se visita o templo, se fica acordado até tarde.
     */
    public record Persona(int offset,boolean sociable,boolean pious,boolean nightOwl){
        public static Persona of(long seed){
            long h=mix(seed);
            return new Persona((int)Math.floorMod(h,1201)-600,Math.floorMod(h>>>11,10)<7,Math.floorMod(h>>>17,3)==0,Math.floorMod(h>>>23,5)==0);
        }
    }
    static long mix(long z){z=(z^(z>>>33))*0xff51afd7ed558ccdL;z=(z^(z>>>33))*0xc4ceb9fe1a85ec53L;return z^(z>>>33);}

    public static boolean night(long time){long t=Math.floorMod(time,24000L);return t>=13000&&t<23000;}
    /** A cada quatro noites a cidade inteira vai para a praça. */
    public static boolean festa(long day){return Math.floorMod(day,4L)==2;}
    /** Ofícios que circulam pelas ruas à tarde em vez de ficar no seu posto. */
    static boolean roams(String trade){return trade==null||switch(trade){case "laborer","lamplighter","burgher","washer","farmer"->true;default->false;};}

    public static Activity townsfolk(long time,long day,Persona p,String trade){
        long t=Math.floorMod(time-p.offset(),24000L);
        if(t<1000)return Activity.WAKE;
        if(t<5000)return Activity.WORK;
        if(t<6500)return Activity.LUNCH;
        if(t<9500)return roams(trade)?Activity.ERRAND:Activity.WORK;
        if(t<12500)return p.pious()&&(t<11000||"priest".equals(trade))?Activity.TEMPLE:Activity.SOCIAL;
        if(t<18500)return festa(day)?Activity.FESTA:p.sociable()?Activity.EVENING:Activity.HOME;
        if(t<20000&&(p.nightOwl()||festa(day)))return Activity.EVENING;
        return Activity.SLEEP;
    }
    /** Os mercadores cuidam da barraca da manhã ao anoitecer (um almoço curto para metade deles) e depois vivem como todo mundo. */
    public static Activity merchant(long time,long day,Persona p){
        long t=Math.floorMod(time-p.offset()/2,24000L);
        if(t<500)return Activity.WAKE;
        if(t>=5500&&t<6500&&p.sociable()&&Math.floorMod(p.offset(),2)==0)return Activity.LUNCH;
        if(t<12000)return Activity.WORK;
        return townsfolk(time,day,p,null)==Activity.SOCIAL?Activity.EVENING:townsfolk(time,day,p,null);
    }

    /** Onde um ofício trabalha: mercado, templo, especial (o marco próprio da cidade), parque, taverna, praça ou ruas. */
    public static String workplace(String trade){
        if(trade==null)return "plaza";
        return switch(trade){
            case "baker","weaver","burgher","washer"->"market";
            case "priest","scholar"->"temple";
            case "smith","foundryman","glassblower","fisher","sailor"->"special";
            case "farmer","herbalist"->"park";
            case "innkeeper"->"tavern";
            case "laborer","lamplighter"->"streets";
            default->"plaza";
        };
    }

    /** O turno do dia vai do amanhecer ao anoitecer, o da noite do anoitecer ao amanhecer. */
    public static int watch(long time){return Math.floorMod(time,24000L)<12000?0:1;}
    private static final Duty[][] WATCHES={
        {Duty.GATE,Duty.GATE,Duty.PATROL_INNER,Duty.PATROL_OUTER,Duty.PATROL_INNER,Duty.PLAZA,Duty.REST,Duty.PATROL_OUTER},
        {Duty.REST,Duty.PATROL_INNER,Duty.GATE,Duty.GATE,Duty.PATROL_OUTER,Duty.PATROL_INNER,Duty.GATE,Duty.PATROL_OUTER}};
    /** A tarefa de um guarda neste turno pela vaga (0-7); as rondas externas só quando a cidade tem a muralha externa. */
    public static Duty guard(int slot,long time,boolean grown){
        var d=WATCHES[watch(time)][Math.floorMod(slot,8)];
        return d==Duty.PATROL_OUTER&&!grown?Duty.PATROL_INNER:d;
    }
    /** Qual portão um guarda de portão vigia: as duplas dividem um portão, e os turnos trocam de lado. */
    public static int gate(int slot,long time,int gates){return Math.floorMod(slot/2+watch(time)*(gates/2)+slot*3,gates);}

    // ---------------------------------------------------------------- crime e perdão

    /** O que a cidade faz diante de mais uma infração. */
    public enum Verdict {WARNING,LAST_WARNING,HOSTILE}
    /**
     * A ficha de um jogador numa cidade: duas advertências, depois os guardas se voltam contra ele por dois minutos (mais a cada
     * novo golpe); uma infração é esquecida a cada minuto de bom comportamento; uma multa apaga tudo.
     */
    public static final class Ledger {
        public static final int HOSTILE_TICKS=2400,FORGIVE_TICKS=1200,FINE=5;
        int offences;long last=Long.MIN_VALUE/2,hostileUntil;
        /** Marcado pela vida nas ruas enquanto os guardas estão mandados caçar o jogador, para o fim da caçada ser anunciado uma vez. */
        public boolean hunted;
        public Verdict offend(long now,int weight){
            decay(now);offences+=Math.max(1,weight);last=now;
            if(offences>=3){hostileUntil=Math.max(hostileUntil,now)+HOSTILE_TICKS/(hostile(now)?2:1);return Verdict.HOSTILE;}
            return offences==1?Verdict.WARNING:Verdict.LAST_WARNING;
        }
        public void decay(long now){if(hostile(now))return;while(offences>0&&now-last>=FORGIVE_TICKS){offences--;last+=FORGIVE_TICKS;}}
        public boolean hostile(long now){return now<hostileUntil;}
        public int offences(long now){decay(now);return offences;}
        /** True quando nada mais pesa contra o jogador (a ficha pode ser descartada). */
        public boolean clean(long now){decay(now);return offences==0&&!hostile(now);}
        public void pardon(){offences=0;hostileUntil=0;}
        /** Salvo com o mundo (CityWorldState): infrações, última infração, fim da caçada, se os guardas estão caçando. */
        public long[] save(){return new long[]{offences,last,hostileUntil,hunted?1:0};}
        public static Ledger load(long[] v){var l=new Ledger();if(v.length>=4){l.offences=(int)v[0];l.last=v[1];l.hostileUntil=v[2];l.hunted=v[3]!=0;}return l;}
    }
    private CitizenSchedule(){}
}
