package com.aetheria.dialogue;

import com.aetheria.dialogue.DialogueService.Choice;
import com.aetheria.dialogue.DialogueService.Node;
import com.aetheria.quests.*;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.village.VillagerProfession;
import java.util.*;

/**
 * Todo aldeão é uma pessoa: um nome e uma voz tirados do UUID (estáveis sem salvar nada), um temperamento,
 * falas sobre o ofício e o lar, boatos, uma tarefa própria e, se tiver ofício, a tela de comércio.
 * Clique direito conversa; agachado + clique direito vai direto para o comércio.
 */
public final class VillagerTalk {
    static final List<String> NAMES=List.of("Abel","Aurora","Bento","Brisa","Caio","Celeste","Dário","Dora","Elói","Estela","Fábio","Flora",
        "Gael","Glória","Heitor","Hilda","Ícaro","Íris","Jonas","Jade","Lino","Luna","Martim","Mirela","Noé","Nina","Otto","Olívia",
        "Pedro","Pérola","Quirino","Quitéria","Raul","Rosa","Silas","Sol","Tobias","Tália","Ulisses","Úrsula","Vicente","Violeta",
        "Wagner","Wanda","Xavier","Ximena","Yuri","Yara","Zeno","Zélia","Amaro","Benta","Cosme","Dália","Ernesto","Fiona");
    private static final List<String> MOODS=List.of("cheerful","grumpy","shy","dreamy","gossip");
    private static final Map<String,List<String>> GREETINGS=Map.of(
        "cheerful",List.of("Bom dia! Ou boa tarde? Tanto faz, é bom te ver!","Olá, olá! Que dia lindo para não acontecer nada de ruim.","Ei! Você tem cara de quem traz boas notícias."),
        "grumpy",List.of("Hum. Se veio pisar na horta, pode voltar.","O que foi? Fale rápido, o sol não espera.","Mais um herói. A vila está cheia deles e ninguém conserta o telhado."),
        "shy",List.of("Ah... oi. Desculpe, não esperava visita.","E-eu? Comigo? Tudo bem, pode falar.","Oi... você é aquele que as pessoas comentam, não é?"),
        "dreamy",List.of("Você também ouviu as nuvens hoje? Elas estavam cantando baixinho.","Sonhei que a lua descia para beber água no poço. Será que é verdade?","Às vezes acho que o vento lembra de nós."),
        "gossip",List.of("Psst, chegue mais perto. Você não ouviu isso de mim, certo?","Ah, finalmente alguém para conversar! Sabe da última?","Vi você chegar. Todo mundo viu. A vila inteira está falando."));
    private static final Map<String,String> TRADES=Map.ofEntries(
        Map.entry("farmer","A terra é generosa se você for paciente. Eu não sou, mas ela me perdoa."),
        Map.entry("librarian","Cada livro aqui é uma porta. Alguns abrem para dentro, outros para fora."),
        Map.entry("cleric","Curo feridas do corpo. As outras, só o tempo e um bom chá."),
        Map.entry("armorer","Uma boa armadura não faz você corajoso, só faz você voltar para casa."),
        Map.entry("weaponsmith","Lâmina afiada, cabeça fria. Nessa ordem, por favor."),
        Map.entry("toolsmith","Ferramenta boa é a que some na mão. Você nem lembra que está segurando."),
        Map.entry("butcher","Carne boa, preço justo. Ou quase justo."),
        Map.entry("cartographer","Desenho os caminhos que as pessoas esquecem de lembrar."),
        Map.entry("fisherman","O rio conta histórias para quem tem paciência de esperar a linha mexer."),
        Map.entry("fletcher","Uma flecha é só um galho que aprendeu a voar."),
        Map.entry("leatherworker","Couro bem curtido dura mais que muita promessa."),
        Map.entry("mason","Pedra sobre pedra, a vila fica de pé. Gente sobre gente, também."),
        Map.entry("shepherd","As ovelhas sabem quando vai chover. Eu só sei quando elas sabem."),
        Map.entry("nitwit","Eu? Eu não faço nada. É mais difícil do que parece."),
        Map.entry("none","Ainda não sei o que quero ser. Talvez aventureiro, como você."));
    private static final Map<String,String> HOMES=Map.of(
        "plains","Aqui nas planícies o vento chega antes das visitas.","desert","No deserto aprendemos a guardar água e segredos.",
        "jungle","A selva é barulhenta, mas nunca está sozinha.","savanna","Na savana o pôr do sol dura o dia inteiro, quase.",
        "snow","Na neve, uma lareira vale mais que um castelo.","swamp","O pântano cheira mal, mas guarda flores que não existem em lugar nenhum.",
        "taiga","Os pinheiros daqui são mais velhos que qualquer rei.");
    private static final List<String> RUMORS=List.of(
        "Dizem que há quatro cidades grandes: Limiar, Vidral, Forjaluto e Maré-Vela. Em Limiar, uma mulher chamada Iara escuta pedras.",
        "Viajantes andam pelas estradas. Eles pagam bem por favores pequenos, e contam histórias melhores ainda.",
        "Existem sementes que guardam vida. Quatro delas florescem num coração novo, é o que dizem os velhos.",
        "À noite os mortos encostam nas cercas. Ninguém sabe o que eles querem lembrar.",
        "Um primo meu viu um chefe enorme coberto de luz. Disse que, quando a luz some, é a hora de atacar.",
        "Baús antigos em ruínas às vezes guardam coisas que não são deste mundo.",
        "Meu avô dizia que cinco selos seguram o céu no lugar. Eu acho que ele inventava, mas e se não?",
        "Tem gente que trava o olhar no inimigo e não perde ele de vista nem rodando em volta. Dizem que é só apertar Z.",
        "No Bosque Prismático as folhas são de vidro. Quem anda lá de noite ouve música sem músico.",
        "Ouvi que existe uma canção para cada conquista. Quem termina uma tarefa ouve a ocarina tocar.",
        "Os cervos de cristal deixam fragmentos onde dormem. Brilham como estrelas no chão.",
        "Dizem que um guardião antigo quis parar o mundo para ninguém mais sofrer. O mundo não aceitou.");
    /** Tarefas de aldeões, uma por aldeão (pelo UUID) quando há várias disponíveis. */
    public static final List<String> ERRANDS=List.of("err_pao_quente","err_la_tecelao","err_peixe_fresco","err_ferro_ferradura","err_mel_doce",
        "err_zumbis_cerca","err_aranhas_celeiro","err_flores_festival","err_abobora_lanterna","err_velas_capela");

    public static String name(UUID id){return NAMES.get(Math.floorMod(id.hashCode(),NAMES.size()));}
    public static float voice(UUID id){return .82F+Math.floorMod(id.hashCode()>>>8,40)/100F;}
    static String mood(UUID id){return MOODS.get(Math.floorMod(id.hashCode()>>>16,MOODS.size()));}

    public static void open(ServerPlayerEntity p,MerchantEntity merchant){
        DialogueService.open(p,merchant,()->tree(p,merchant),"root");
    }

    public static DialogueService.Tree tree(ServerPlayerEntity p,MerchantEntity merchant){
        var id=merchant.getUuid();String mood=mood(id);
        long day=p.getServerWorld().getTimeOfDay()/24000L;
        String profession="none",home="plains";
        if(merchant instanceof VillagerEntity v){
            profession=Registries.VILLAGER_PROFESSION.getId(v.getVillagerData().getProfession()).getPath();
            home=Registries.VILLAGER_TYPE.getId(v.getVillagerData().getType()).getPath();
        }
        boolean trades=merchant instanceof VillagerEntity v?!v.isBaby()&&v.getVillagerData().getProfession()!=VillagerProfession.NONE&&v.getVillagerData().getProfession()!=VillagerProfession.NITWIT:true;
        var nodes=new LinkedHashMap<String,Node>();var root=new ArrayList<Choice>();
        var data=QuestDataAttachment.get(p);
        // Entregas primeiro: qualquer aldeão recebe as tarefas da vila.
        for(String qid:ERRANDS){
            var q=Quests.byId(qid).orElse(null);if(q==null)continue;
            if(QuestRules.state(q,data)==QuestRules.State.COMPLETED){
                root.add(new Choice("Terminei o pedido: \""+q.title()+"\".","claim_"+qid));
                nodes.put("claim_"+qid,Node.say(q.dialogue().get(2),new Choice("Fico feliz em ajudar.","thanks_"+qid,"quest_claim:"+qid)));
                nodes.put("thanks_"+qid,Node.say(q.dialogue().get(3)));
                break;
            }
        }
        // Errands begin on their own when the player walks in; one that has not (the player carries too many, or gave
        // it up, or has just handed another in) begins by being asked about.
        String errand=errand(p,id);
        var q=errand==null?null:Quests.byId(errand).orElse(null);
        var state=q==null?null:QuestRules.state(q,data);
        if(trades)root.add(new Choice("Vamos negociar.","end","trade"));
        root.add(new Choice("Precisa de ajuda?","errand",state==QuestRules.State.AVAILABLE?"quest_start:"+q.id():""));
        root.add(new Choice("Conte-me sobre você.","about"));
        // News of the world first: a rumor the villager knows that the player has not heard (written in the diary when told).
        String heard=com.aetheria.journey.TravelerDiary.nextRumor(p,"villager");
        root.add(new Choice("Alguma novidade?","rumor",heard==null?"":"rumor:villager:"+heard));
        root.add(new Choice("Tchau!","bye"));
        if(q==null)nodes.put("errand",Node.say(byMood(mood,"Ajuda? Eu me viro sozinho, obrigado.","Ah, não precisa... estou bem, de verdade.","Hoje não, obrigado! Mas pergunte na casa ao lado, sempre tem alguém precisando."),new Choice("Tudo bem.","root")));
        else if(state==QuestRules.State.ACTIVE&&data.briefed(q.id()))nodes.put("errand",Node.say(q.dialogue().get(1),new Choice("O que era mesmo?","errand_hint"),new Choice("Estou cuidando disso.","root")));
        // Under way and not yet told: the villager tells it; listening promises nothing.
        else if(state==QuestRules.State.ACTIVE)nodes.put("errand",Node.say(q.dialogue().get(0),new Choice("Pode deixar comigo!","errand_ok","quest_brief:"+q.id()),new Choice("O que você precisa, exatamente?","errand_hint","quest_brief:"+q.id()),new Choice("Depois eu vejo isso.","errand_no")));
        else nodes.put("errand",Node.say(q.dialogue().get(0),new Choice("Entendi.","root")));
        if(q!=null)nodes.put("errand_hint",Node.say(q.objectives().getFirst().label()+". Qualquer morador recebe.",new Choice("Certo.","root")));
        nodes.put("errand_ok",Node.say(byMood(mood,"Hum. Veremos. Mas obrigado.","Sério? Obrigado... muito obrigado.","Obrigado! Qualquer um aqui da vila recebe, se eu não estiver por perto.")));
        nodes.put("errand_no",Node.say("Sem problema. Se mudar de ideia, sabe onde me achar."));
        nodes.put("about",Node.say("Meu nome é "+name(id)+". "+TRADES.getOrDefault(profession,TRADES.get("none"))+" "+HOMES.getOrDefault(home,HOMES.get("plains")),new Choice("Prazer em conhecer.","root")));
        nodes.put("rumor",Node.say(heard!=null?"rumor.aetheria."+heard+".said":RUMORS.get((int)Math.floorMod(day*7+id.hashCode(),RUMORS.size())),new Choice("Interessante.","root"),new Choice("Sabe de mais alguma?","rumor2")));
        nodes.put("rumor2",Node.say(RUMORS.get((int)Math.floorMod(day*7+id.hashCode()+5,RUMORS.size())),new Choice("Obrigado!","root")));
        nodes.put("fail",Node.say("Você já está com as mãos cheias de tarefas. Termine alguma e volte, que o pedido espera."));
        nodes.put("bye",Node.say(mood.equals("dreamy")?"Que as nuvens te acompanhem.":mood.equals("gossip")?"Tchau! E não conte a ninguém o que eu disse!":byMood(mood,"Até. Feche a porteira.","T-tchau... volte quando quiser.","Até mais! Cuide-se lá fora!")));
        var greet=GREETINGS.get(mood);
        nodes.put("root",new Node(greet.get((int)Math.floorMod(day,greet.size())),root));
        return new DialogueService.Tree(name(id),voice(id),nodes,q==null?"":q.id(),q==null?"DEFAULT":state.name());
    }

    /** A tarefa deste aldeão: a escolha dele se ainda estiver aberta para o jogador; senão, nenhuma (uma tarefa ativa por vez). */
    static String errand(ServerPlayerEntity p,UUID id){
        var data=QuestDataAttachment.get(p);
        for(String e:ERRANDS)if(data.isActive(e))return e;
        int start=Math.floorMod(id.hashCode()>>>4,ERRANDS.size());
        for(int k=0;k<ERRANDS.size();k++){
            String e=ERRANDS.get((start+k)%ERRANDS.size());
            var q=Quests.byId(e).orElse(null);
            if(q!=null&&QuestRules.state(q,data)==QuestRules.State.AVAILABLE)return k<3?e:null;
        }
        return null;
    }

    private static String byMood(String mood,String grumpy,String shy,String other){return mood.equals("grumpy")?grumpy:mood.equals("shy")?shy:other;}

    static void trade(ServerPlayerEntity p,MerchantEntity merchant){
        TRADING.add(p.getUuid());
        try{merchant.interact(p,Hand.MAIN_HAND);}finally{TRADING.remove(p.getUuid());}
    }
    private static final Set<UUID> TRADING=new HashSet<>();
    public static boolean trading(ServerPlayerEntity p){return TRADING.contains(p.getUuid());}

    private VillagerTalk(){}
}
