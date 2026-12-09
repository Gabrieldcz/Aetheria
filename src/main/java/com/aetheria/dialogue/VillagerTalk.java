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
    // Every line below is a key of the language files (dialogue.aetheria.villager.*): the player's client picks the language.
    private static final int GREETINGS=3;
    private static final Set<String> TRADES=Set.of("farmer","librarian","cleric","armorer","weaponsmith","toolsmith","butcher",
        "cartographer","fisherman","fletcher","leatherworker","mason","shepherd","nitwit","none");
    private static final Set<String> HOMES=Set.of("plains","desert","jungle","savanna","snow","swamp","taiga");
    private static final int RUMORS=12;
    private static String l(String key,String... args){return DialogueService.line("dialogue.aetheria.villager."+key,args);}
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
                root.add(new Choice(l("claim",QuestText.titleLine(q)),"claim_"+qid));
                nodes.put("claim_"+qid,Node.say(QuestText.dialogueLine(q,2),new Choice(l("glad_to_help"),"thanks_"+qid,"quest_claim:"+qid)));
                nodes.put("thanks_"+qid,Node.say(QuestText.dialogueLine(q,3)));
                break;
            }
        }
        // Errands begin on their own when the player walks in; one that has not (the player carries too many, or gave
        // it up, or has just handed another in) begins by being asked about.
        String errand=errand(p,id);
        var q=errand==null?null:Quests.byId(errand).orElse(null);
        var state=q==null?null:QuestRules.state(q,data);
        if(trades)root.add(new Choice(l("trade"),"end","trade"));
        root.add(new Choice(l("need_help"),"errand",state==QuestRules.State.AVAILABLE?"quest_start:"+q.id():""));
        root.add(new Choice(l("about_you"),"about"));
        // News of the world first: a rumor the villager knows that the player has not heard (written in the diary when told).
        String heard=com.aetheria.journey.TravelerDiary.nextRumor(p,"villager");
        root.add(new Choice(l("news"),"rumor",heard==null?"":"rumor:villager:"+heard));
        root.add(new Choice(l("bye"),"bye"));
        if(q==null)nodes.put("errand",Node.say(l("no_errand."+byMood(mood)),new Choice(l("all_right"),"root")));
        else if(state==QuestRules.State.ACTIVE&&data.briefed(q.id()))nodes.put("errand",Node.say(QuestText.dialogueLine(q,1),new Choice(l("what_was_it"),"errand_hint"),new Choice(l("on_it"),"root")));
        // Under way and not yet told: the villager tells it; listening promises nothing.
        else if(state==QuestRules.State.ACTIVE)nodes.put("errand",Node.say(QuestText.dialogueLine(q,0),new Choice(l("leave_it_to_me"),"errand_ok","quest_brief:"+q.id()),new Choice(l("what_exactly"),"errand_hint","quest_brief:"+q.id()),new Choice(l("later"),"errand_no")));
        else nodes.put("errand",Node.say(QuestText.dialogueLine(q,0),new Choice(l("understood"),"root")));
        if(q!=null)nodes.put("errand_hint",Node.say(l("errand_hint",QuestText.stepLine(q,0)),new Choice(l("right"),"root")));
        nodes.put("errand_ok",Node.say(l("errand_ok."+byMood(mood))));
        nodes.put("errand_no",Node.say(l("errand_no")));
        nodes.put("about",Node.say(l("about",name(id),"dialogue.aetheria.villager.trade."+(TRADES.contains(profession)?profession:"none"),"dialogue.aetheria.villager.home."+(HOMES.contains(home)?home:"plains")),new Choice(l("nice_to_meet"),"root")));
        nodes.put("rumor",Node.say(heard!=null?"rumor.aetheria."+heard+".said":l("rumor."+Math.floorMod(day*7+id.hashCode(),RUMORS)),new Choice(l("interesting"),"root"),new Choice(l("any_more"),"rumor2")));
        nodes.put("rumor2",Node.say(l("rumor."+Math.floorMod(day*7+id.hashCode()+5,RUMORS)),new Choice(l("thanks"),"root")));
        nodes.put("fail",Node.say(l("hands_full")));
        nodes.put("bye",Node.say(l("farewell."+(mood.equals("dreamy")||mood.equals("gossip")?mood:byMood(mood)))));
        nodes.put("root",new Node(l("greet."+mood+"."+Math.floorMod(day,GREETINGS)),root));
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

    /** The three ways a villager answers: grumpy, shy, or everyone else. */
    private static String byMood(String mood){return mood.equals("grumpy")||mood.equals("shy")?mood:"other";}

    static void trade(ServerPlayerEntity p,MerchantEntity merchant){
        TRADING.add(p.getUuid());
        try{merchant.interact(p,Hand.MAIN_HAND);}finally{TRADING.remove(p.getUuid());}
    }
    private static final Set<UUID> TRADING=new HashSet<>();
    public static boolean trading(ServerPlayerEntity p){return TRADING.contains(p.getUuid());}

    private VillagerTalk(){}
}
