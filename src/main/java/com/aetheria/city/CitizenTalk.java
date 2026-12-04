package com.aetheria.city;

import java.util.List;

/**
 * O que o povo da cidade diz por conta própria: cumprimentos e saudações ao jogador, as conversinhas que têm entre si
 * (cada cidade tem suas fofocas), os pregões dos mercadores, os avisos dos guardas e seus chamados ao anoitecer, à meia-noite e ao amanhecer.
 * Tabelas puras e uma escolha com seed, para cada fala ser conferida no CitizenScheduleTest.
 */
public final class CitizenTalk {
    static <T> T pick(List<T> pool,long seed){return pool.get((int)Math.floorMod(CitizenSchedule.mix(seed),(long)pool.size()));}

    private static String hello(long time){long t=Math.floorMod(time,24000L);return t<6000?"Bom dia":t<12500?"Boa tarde":"Boa noite";}
    public static String greet(int kind,long time,long seed,String city){
        String h=hello(time),n=CityStreetLife.cityName(city);
        if(kind==0)return pick(List.of(h+", viajante. Ande em paz por "+n+".","Salve! A guarda de "+n+" está de olho em tudo.",h+". Qualquer encrenca, chame a guarda.","Às suas ordens, viajante.","Salve. Mantenha a lâmina na bainha dentro dos muros."),seed);
        if(kind==1)return pick(List.of(h+"! Passe na minha banca, tenho do bom e do melhor.",h+", freguês! Hoje tem desconto no sorriso.","Ei, viajante! Venha ver antes que acabe."),seed);
        return pick(List.of(h+"!",h+", viajante.","Olá! Bem-vindo a "+n+".","Ah, você de novo! "+h+".",h+". Que os ventos lhe sejam leves.","Olha só, um aventureiro! "+h+"."),seed);
    }

    /** Uma conversinha entre duas pessoas: a primeira diz uma fala, a outra responde. */
    public static String[] smallTalk(String city,long seed){
        var pool=switch(city){
            case "vidral"->VIDRAL;case "forjaluto"->FORJALUTO;case "mare_vela"->MARE;case "limiar"->LIMIAR;case "valcoroa"->VALCOROA;default->COMMON;};
        return Math.floorMod(seed>>>5,3L)==0?pick(COMMON,seed):pick(pool,seed);
    }
    static final List<String[]> COMMON=List.of(
        new String[]{"Viu o preço do pão hoje?","Nem me fale. Desse jeito eu viro padeiro."},
        new String[]{"Dormiu bem? Os cachorros latiram a noite toda.","Era a guarda correndo pro portão. Dizem que espantaram três mortos-vivos."},
        new String[]{"Vai na festa da praça?","Se a minha perna deixar, vou dançar até o sino da meia-noite."},
        new String[]{"Ouvi dizer que um aventureiro derrubou um dragão.","Aventureiro fala muito. Mas esse aí parecia sério."},
        new String[]{"Choveu na roupa que eu tinha estendido.","Aqui em cima o céu muda de ideia mais rápido que mercador."},
        new String[]{"O sacerdote disse que as Fendas andam inquietas.","O sacerdote diz isso toda semana. Mas, desta vez, eu acredito."},
        new String[]{"Minha filha quer ser guarda.","Deixa. Melhor ela vigiando o portão que eu."},
        new String[]{"Aquela hospedaria serve um ensopado que levanta defunto.","Cuidado com o que deseja, ainda mais perto do cemitério."},
        new String[]{"Sabe se o mercado abre amanhã cedo?","Abre com o sol, como sempre. O sol é que às vezes se atrasa."},
        new String[]{"Esses viajantes trazem cada notícia...","E cada sujeira nas botas também."});
    static final List<String[]> LIMIAR=List.of(
        new String[]{"As ervas da encosta estão crescendo bonitas este ano.","A curandeira vai fazer xarope pra cidade inteira."},
        new String[]{"Limiar fica no meio de tudo, por isso todo mundo passa por aqui.","E todo mundo esquece de pagar a bebida."},
        new String[]{"Vi luzes estranhas para os lados do cemitério velho.","Não olha muito, não. Quem olha demais vira lenda."});
    static final List<String[]> VIDRAL=List.of(
        new String[]{"A vidraria soprou um vitral novo pro templo.","Roxo de novo? Esta cidade inteira brilha feito ametista."},
        new String[]{"Achei um cristal que canta quando bate o vento.","Guarda isso longe dos eruditos, senão vira pesquisa."},
        new String[]{"Dizem que as minas de ametista chegam até as raízes do mundo.","E que lá embaixo alguém ainda trabalha. Sem lampião."});
    static final List<String[]> FORJALUTO=List.of(
        new String[]{"A fundição ficou acesa a noite toda de novo.","Encomenda de espadas. Alguém está esperando uma guerra."},
        new String[]{"Meu martelo rachou. Vinte anos de serviço.","Leva no ferreiro da praça, ele conserta até coração partido."},
        new String[]{"A fumaça das chaminés hoje está mais escura.","Carvão novo, das minas do leste. Fede, mas esquenta."});
    static final List<String[]> MARE=List.of(
        new String[]{"O mar está calmo hoje. Calmo demais.","Pescador desconfia até de mar bom. Faz parte do ofício."},
        new String[]{"Pegaram um peixe do tamanho de um barco ontem.","E eu sou a rainha das marés. Conta outra."},
        new String[]{"O farol piscou três vezes à meia-noite.","Sinal de navio chegando. Ou de faroleiro bebendo."},
        new String[]{"Dizem que há uma cidade inteira no fundo do mar.","Minha avó dizia o mesmo. Ela também dizia que peixe fala."});
    static final List<String[]> VALCOROA=List.of(
        new String[]{"A capital está mais cheia a cada dia.","Todo mundo quer ver a coroa de perto. Eu só quero sossego."},
        new String[]{"O conselho vai aumentar o imposto das pontes.","De novo? Daqui a pouco cobram pra respirar o ar da praça."},
        new String[]{"Os estandartes novos chegaram para o palácio.","Azul e ouro, como manda a tradição."});

    public static String merchantCall(String city,long seed){
        var own=switch(city){
            case "vidral"->List.of("Vidro soprado, frascos e lanternas! Brilham mais que a lua!","Cristais de Vidral, direto das minas! Olha a cor!");
            case "forjaluto"->List.of("Ferro bom, carvão seco, flecha afiada! Chega mais!","Ferramenta de Forjaluto não quebra, só passa de pai pra filho!");
            case "mare_vela"->List.of("Peixe fresco, pescado hoje cedo! Olha o peixe!","Corda, rede e anzol pra quem vai ao mar!");
            case "valcoroa"->List.of("Mercadoria digna da capital! Venha conferir!","Sedas, especiarias e lanternas da coroa!");
            default->List.of("Ervas da encosta, pão quentinho, flechas novas!","Pão, flecha e lanterna! Tudo que um viajante precisa!");};
        return Math.floorMod(seed,3L)==0?pick(List.of("Aproxima, freguês! Preço bom não espera!","Quem compra hoje não chora amanhã!","Olha a promoção! Só até o sino da tarde!"),seed):pick(own,seed);
    }

    public static String warning(CitizenSchedule.Verdict v,long seed){
        return switch(v){
            case WARNING->pick(List.of("Ei! Mãos quietas, viajante. Aqui se respeita o povo.","Mais respeito! Isto é uma cidade, não um campo de batalha."),seed);
            case LAST_WARNING->pick(List.of("Último aviso, forasteiro. Mais uma e a guarda cai em cima de você.","Já chega! Encoste em mais alguém e vai se ver com a guarda."),seed);
            case HOSTILE->pick(List.of("Às armas! Prendam esse arruaceiro!","Guardas! Ele está atacando o povo!"),seed);
        };
    }
    public static String help(long seed){return pick(List.of("Socorro! Guardas!","Monstro! Corram pra dentro!","Guardas, aqui! Rápido!","Ai, minha nossa! Socorro!"),seed);}
    public static String guardCall(long seed){return pick(List.of("Comigo, guardas! Cerquem a criatura!","Reforço aqui! Pelos flancos!","Inimigo dentro dos muros! A mim!"),seed);}
    public static String retreat(long seed){return pick(List.of("Estou ferido! Cubram minha posição!","Recuando! Segurem a linha!"),seed);}

    /** Os chamados da guarda: 0 anoitecer, 1 meia-noite, 2 amanhecer. */
    public static String watchCall(int phase,String city,boolean festa){
        String n=CityStreetLife.cityName(city);
        return switch(phase){
            case 0->festa?"Anoitece em "+n+"! Hoje é noite de festa na praça, venham todos!":"Anoitece em "+n+"! Portões vigiados, moradores para casa!";
            case 1->"Meia-noite em "+n+", e tudo em paz!";
            default->"Amanhece em "+n+"! Portões abertos, bom dia a todos!";
        };
    }
    /** O que alguém diz que está fazendo quando perguntam aonde vai. */
    public static String doing(CitizenSchedule.Activity a,boolean guard,CitizenSchedule.Duty duty){
        if(guard)return switch(duty){
            case GATE->"Vou render o colega no portão. Ninguém passa sem que eu veja.";
            case PATROL_INNER->"Ronda pelas ruas de dentro. De esquina em esquina, até o fim do turno.";
            case PATROL_OUTER->"Ronda na muralha de fora. É lá que a noite morde primeiro.";
            case PLAZA->"Fico de posto na praça. Daqui vejo as quatro ruas.";
            case REST->"Meu turno acabou. Um pouco de descanso, mas com a espada do lado.";
            case TOWER->"A lugar nenhum: meu posto é esta torre. O que vier pela estrada leva flecha antes de ver o portão.";
        };
        return switch(a){
            case SLEEP->"Dormir! Já passou da hora, e amanhã é dia de trabalho.";
            case WAKE->"Acabei de acordar. Primeiro um pouco de ar fresco.";
            case WORK->"Trabalhar, ora. O ofício não se faz sozinho.";
            case LUNCH->"Almoçar! Na hospedaria, se sobrar mesa.";
            case ERRAND->"Uns recados pela cidade. Entregar isso, buscar aquilo...";
            case SOCIAL->"Dar uma volta, ver gente, saber das novidades.";
            case TEMPLE->"Ao templo, acender uma vela.";
            case EVENING->"Pra praça! À noite a gente se junta perto das lanternas.";
            case FESTA->"Pra festa na praça! Hoje ninguém dorme cedo.";
            case HOME->"Pra casa. Fechar a porta e descansar.";
        };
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
