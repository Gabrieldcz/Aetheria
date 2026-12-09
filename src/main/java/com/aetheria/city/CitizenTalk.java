package com.aetheria.city;

import java.util.List;

/**
 * O que o povo da cidade diz por conta própria: cumprimentos e saudações ao jogador, as conversinhas que têm entre si
 * (cada cidade tem suas fofocas), os pregões dos mercadores, os avisos dos guardas e seus chamados ao anoitecer, à meia-noite e ao amanhecer.
 * Tabelas puras e uma escolha com seed, para cada fala ser conferida no CitizenScheduleTest.
 */
public final class CitizenTalk {
    static <T> T pick(List<T> pool,long seed){return pool.get(index(pool.size(),seed));}
    /** The same seeded choice as {@link #pick}, as an index into a table of n lines. */
    static int index(int n,long seed){return (int)Math.floorMod(CitizenSchedule.mix(seed),(long)n);}

    // Every line is a key of the language files (citizen.aetheria.*) with its arguments: the reader's client picks the
    // language (DialogueScreen.said for conversations, DialogueService.text for the lines over the hotbar and in chat).
    private static final String K="citizen.aetheria.";
    private static String l(String key,String... args){return com.aetheria.dialogue.DialogueService.line(K+key,args);}
    private static String hello(long time){long t=Math.floorMod(time,24000L);return K+"hello."+(t<6000?"morning":t<12500?"afternoon":"night");}
    /** A city's name as a language key; an unknown city is just "Aetheria". */
    public static String cityKey(String city){return switch(city){case "valcoroa","limiar","vidral","forjaluto","mare_vela"->"city.aetheria."+city;default->"Aetheria";};}
    public static String greet(int kind,long time,long seed,String city){
        String h=hello(time),n=cityKey(city);
        if(kind==0)return l("greet.guard."+index(5,seed),h,n);
        if(kind==1)return l("greet.merchant."+index(3,seed),h,n);
        return l("greet.folk."+index(6,seed),h,n);
    }

    /** Uma conversinha entre duas pessoas: a primeira diz uma fala, a outra responde. */
    public static String[] smallTalk(String city,long seed){
        String pool=switch(city){case "vidral","forjaluto","mare_vela","limiar","valcoroa"->city;default->"common";};
        if(Math.floorMod(seed>>>5,3L)==0)pool="common";
        int i=index(TALKS.get(pool),seed);
        return new String[]{l("talk."+pool+"."+i+".a"),l("talk."+pool+"."+i+".b")};
    }
    /** How many little talks each city has (citizen.aetheria.talk.<city>.<n>.a/b). */
    static final java.util.Map<String,Integer> TALKS=java.util.Map.of("common",10,"limiar",3,"vidral",3,"forjaluto",3,"mare_vela",4,"valcoroa",3);

    public static String merchantCall(String city,long seed){
        if(Math.floorMod(seed,3L)==0)return l("call.any."+index(3,seed));
        String own=switch(city){case "vidral","forjaluto","mare_vela","valcoroa"->city;default->"default";};
        return l("call."+own+"."+index(2,seed));
    }

    public static String warning(CitizenSchedule.Verdict v,long seed){return l("warn."+v.name().toLowerCase(java.util.Locale.ROOT)+"."+index(2,seed));}
    public static String help(long seed){return l("help."+index(4,seed));}
    public static String guardCall(long seed){return l("guard_call."+index(3,seed));}
    public static String retreat(long seed){return l("retreat."+index(2,seed));}

    /** Os chamados da guarda: 0 anoitecer, 1 meia-noite, 2 amanhecer. */
    public static String watchCall(int phase,String city,boolean festa){
        String n=cityKey(city);
        return switch(phase){case 0->l(festa?"watch.dusk_festa":"watch.dusk",n);case 1->l("watch.midnight",n);default->l("watch.dawn",n);};
    }
    /** O que alguém diz que está fazendo quando perguntam aonde vai. */
    public static String doing(CitizenSchedule.Activity a,boolean guard,CitizenSchedule.Duty duty){
        return guard?l("doing.guard."+duty.name().toLowerCase(java.util.Locale.ROOT)):l("doing."+a.name().toLowerCase(java.util.Locale.ROOT));
    }
    private CitizenTalk(){}

    // ---------------------------------------------------------------- reações de contexto e de festival (chaves traduzidas)

    /** Retrato dos marcos do mundo, posto na cidade, classe/linhagem e estado do festival para o diálogo dinâmico dos cidadãos. */
    public record PlayerContext(
            CityReputation.Rank rank,
            String vocationId,
            String lineageId,
            boolean festival,
            boolean allSeals,
            boolean herobrineDefeated,
            boolean hadesDefeated,
            boolean zeusDefeated,
            boolean cronosDefeated,
            boolean atlantisFound
    ) {
        public static final PlayerContext DEFAULT = new PlayerContext(
                CityReputation.Rank.OUTSIDER, "", "", false, false, false, false, false, false, false);
    }

    private static final List<String> FESTIVAL_CHEERS = List.of(
            "citizen.aetheria.festival.cheer.0",
            "citizen.aetheria.festival.cheer.1",
            "citizen.aetheria.festival.cheer.2",
            "citizen.aetheria.festival.cheer.3",
            "citizen.aetheria.festival.cheer.4",
            "citizen.aetheria.festival.cheer.5"
    );

    public static String festivalCheerKey(long seed) {
        return pick(FESTIVAL_CHEERS, seed);
    }

    /**
     * Devolve uma chave de cumprimento traduzida, adaptada à noite de festival, ao posto de reputação na cidade, aos grandes marcos da campanha
     * ou à vocação/linhagem do jogador — ou {@code null} quando deve ser usado um cumprimento comum do dia a dia.
     */
    public static String contextualGreetKey(int kind, long seed, PlayerContext ctx) {
        if (ctx == null) return null;
        long roll = Math.floorMod(CitizenSchedule.mix(seed), 100L);
        if (ctx.festival() && roll < 55) {
            return festivalCheerKey(seed >>> 3);
        }
        // Postos altos de reputação são sempre reconhecidos com frequência.
        if (ctx.rank() == CityReputation.Rank.CHAMPION && roll < 48) {
            return kind == 0 ? "citizen.aetheria.rank.champion.guard"
                    : kind == 1 ? "citizen.aetheria.rank.champion.merchant"
                    : "citizen.aetheria.rank.champion.folk";
        }
        if (ctx.rank() == CityReputation.Rank.PROTECTOR && roll < 36) {
            return kind == 0 ? "citizen.aetheria.rank.protector.guard"
                    : kind == 1 ? "citizen.aetheria.rank.protector.merchant"
                    : "citizen.aetheria.rank.protector.folk";
        }
        if (ctx.rank() == CityReputation.Rank.FRIEND && roll < 22) {
            return "citizen.aetheria.rank.friend";
        }
        // Grandes marcos do mundo.
        var milestones = new java.util.ArrayList<String>();
        if (ctx.herobrineDefeated()) milestones.add("citizen.aetheria.milestone.herobrine");
        if (ctx.cronosDefeated()) milestones.add("citizen.aetheria.milestone.cronos");
        if (ctx.zeusDefeated()) milestones.add("citizen.aetheria.milestone.zeus");
        if (ctx.hadesDefeated()) milestones.add("citizen.aetheria.milestone.hades");
        if (ctx.allSeals()) milestones.add("citizen.aetheria.milestone.seals");
        if (ctx.atlantisFound()) milestones.add("citizen.aetheria.milestone.atlantis");
        if (!milestones.isEmpty() && roll >= 48 && roll < 72) {
            return pick(milestones, seed >>> 7);
        }
        // Reações à vocação elemental e à linhagem.
        if (roll >= 72 && roll < 92) {
            String classKey = vocationRemarkKey(ctx.vocationId());
            if (classKey != null && ((seed & 1L) == 0 || lineageRemarkKey(ctx.lineageId()) == null)) {
                return classKey;
            }
            String linKey = lineageRemarkKey(ctx.lineageId());
            if (linKey != null) return linKey;
        }
        return null;
    }

    /** Chave opcional de comentário somada à fofoca do diálogo dos cidadãos conforme o posto do jogador, classe/linhagem ou marcos do mundo. */
    public static String dialogueRemarkKey(long seed, PlayerContext ctx) {
        if (ctx == null) return null;
        if (ctx.festival()) return "citizen.aetheria.dialogue.festival";
        if (ctx.herobrineDefeated()) return "citizen.aetheria.milestone.herobrine";
        if (ctx.cronosDefeated()) return "citizen.aetheria.milestone.cronos";
        if (ctx.zeusDefeated()) return "citizen.aetheria.milestone.zeus";
        if (ctx.hadesDefeated()) return "citizen.aetheria.milestone.hades";
        if (ctx.allSeals()) return "citizen.aetheria.milestone.seals";
        if (ctx.atlantisFound()) return "citizen.aetheria.milestone.atlantis";
        String cKey = vocationRemarkKey(ctx.vocationId());
        if (cKey != null && (seed & 1L) == 0) return cKey;
        String lKey = lineageRemarkKey(ctx.lineageId());
        if (lKey != null) return lKey;
        return null;
    }

    public static String vocationRemarkKey(String vocationId) {
        if (vocationId == null || vocationId.isBlank()) return null;
        return switch (vocationId) {
            case "geomancer" -> "citizen.aetheria.vocation.geomancer";
            case "pyromancer" -> "citizen.aetheria.vocation.pyromancer";
            case "hydromancer" -> "citizen.aetheria.vocation.hydromancer";
            case "aeromancer" -> "citizen.aetheria.vocation.aeromancer";
            case "cryomancer" -> "citizen.aetheria.vocation.cryomancer";
            case "voidblade" -> "citizen.aetheria.vocation.voidblade";
            case "stormcaller" -> "citizen.aetheria.vocation.stormcaller";
            case "chronomancer" -> "citizen.aetheria.vocation.chronomancer";
            case "paladin" -> "citizen.aetheria.vocation.paladin";
            case "druid" -> "citizen.aetheria.vocation.druid";
            case "necromancer" -> "citizen.aetheria.vocation.necromancer";
            case "bard" -> "citizen.aetheria.vocation.bard";
            default -> null;
        };
    }

    public static String lineageRemarkKey(String lineageId) {
        if (lineageId == null || lineageId.isBlank()) return null;
        return switch (lineageId) {
            case "terran" -> "citizen.aetheria.lineage.terran";
            case "cinderborn" -> "citizen.aetheria.lineage.cinderborn";
            case "atlantean" -> "citizen.aetheria.lineage.atlantean";
            case "zephyr" -> "citizen.aetheria.lineage.zephyr";
            case "echoborn" -> "citizen.aetheria.lineage.echoborn";
            case "titanborn" -> "citizen.aetheria.lineage.titanborn";
            case "draconic" -> "citizen.aetheria.lineage.draconic";
            case "abyssal" -> "citizen.aetheria.lineage.abyssal";
            case "sylvan" -> "citizen.aetheria.lineage.sylvan";
            case "stoneborn" -> "citizen.aetheria.lineage.stoneborn";
            default -> null;
        };
    }
}
