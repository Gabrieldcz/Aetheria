package com.aetheria.dialogue;

import com.aetheria.network.DialoguePayload;
import com.aetheria.quests.QuestRules;
import com.aetheria.quests.QuestService;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import java.util.*;
import java.util.function.Supplier;

/**
 * Conversas com ramificações. O servidor controla a árvore e a página atual; o cliente só mostra a página e devolve
 * o índice da resposta escolhida, então as ações (aceitar, entregar, negociar, recompensas) nunca podem ser forjadas.
 */
public final class DialogueService {
    /** {@code next} indica a página seguinte ("end" fecha); {@code action} roda antes (veja {@link #run}). */
    /** Between a key and its arguments in a line the client translates ({@link #line}). */
    public static final char ARG=(char)31;
    /** A line the player's client translates: a key of the language files, with its arguments after {@link #ARG}. */
    public static String line(String key,String... args){var b=new StringBuilder(key);for(String a:args)b.append(ARG).append(a);return b.toString();}
    /** Between a key and the words shown when the player's language files lack it ({@link #lineOr}). */
    public static final char OR=(char)30;
    /** A key of the language files with the words to show when it is missing (a quest from a data pack). */
    public static String lineOr(String key,String fallback){return fallback==null||fallback.isEmpty()?key:key+OR+fallback;}
    /** Between whole lines said one after the other on the same page ({@link #join}); each may have its own arguments. */
    public static final char SEQ=(char)29;
    /** Lines said one after the other (a greeting, then the news): each keeps its own key and arguments. */
    public static String join(String... lines){
        var b=new StringBuilder();
        for(String l:lines){if(l==null||l.isEmpty())continue;if(b.length()>0)b.append(SEQ);b.append(l);}
        return b.toString();
    }
    private static final java.util.regex.Pattern KEY=java.util.regex.Pattern.compile("[a-z0-9_]+(\\.[a-z0-9_-]+)+");
    /**
     * A line as Text for the chat and the hotbar: keys become translatable, so the reader's client translates them
     * (a dedicated server has no language files of the mod; Text.translatable(...).getString() there gives the key).
     */
    public static net.minecraft.text.Text text(String line){
        if(line.indexOf(SEQ)>=0){
            var out=net.minecraft.text.Text.empty();boolean first=true;
            for(String part:line.split(String.valueOf(SEQ))){if(!first)out.append(" ");out.append(text(part));first=false;}
            return out;
        }
        int cut=line.indexOf(ARG);String head=cut<0?line:line.substring(0,cut);
        int or=head.indexOf(OR);String key=or<0?head:head.substring(0,or);
        if(!KEY.matcher(key).matches())return net.minecraft.text.Text.literal(or<0?line:head.substring(or+1));
        Object[] args=cut<0?new Object[0]:java.util.Arrays.stream(line.substring(cut+1).split(String.valueOf(ARG),-1)).map(DialogueService::text).toArray();
        return or<0?net.minecraft.text.Text.translatable(key,args):net.minecraft.text.Text.translatableWithFallback(key,head.substring(or+1),args);
    }
    public record Choice(String text,String next,String action){
        public Choice(String text,String next){this(text,next,"");}
    }
    public record Node(String text,List<Choice> choices){
        public static Node say(String text,Choice... choices){return new Node(text,List.of(choices));}
    }
    /** quest/state descrevem a missão principal da conversa (mostrada na dica do diário e usada pelos testes). */
    public record Tree(String name,float voice,Map<String,Node> nodes,String quest,String state){}
    private record Session(int entity,Supplier<Tree> builder,Tree tree,String node){}
    private static final Map<UUID,Session> SESSIONS=new HashMap<>();
    private static final double RANGE=8;
    /** Respostas que uma página pode ter (o limite do {@link DialoguePayload}). */
    public static final int MAX_CHOICES=6;
    /** As sessões guardam quem fala e o jogador; são descartadas na desconexão e quando o servidor para. */
    public static void init(){
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->SESSIONS.remove(handler.player.getUuid()));
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server->SESSIONS.clear());
    }

    public static void open(ServerPlayerEntity p,Entity speaker,Supplier<Tree> builder,String node){
        com.aetheria.journey.TravelerDiary.talkedTo(p,speaker);
        var tree=builder.get();
        if(!tree.nodes().containsKey(node))node="root";
        show(p,new Session(speaker.getId(),builder,tree,node));
    }

    private static void show(ServerPlayerEntity p,Session s){
        var n=s.tree().nodes().get(s.node());
        if(n==null){SESSIONS.remove(p.getUuid());return;}
        // O packet de página leva no máximo seis respostas: uma página maior mantém as cinco primeiras e a última (a saída),
        // e a sessão é reduzida para combinar, então o índice que o cliente devolve sempre aponta para o que ele mostrou.
        if(n.choices().size()>MAX_CHOICES){
            var kept=new ArrayList<>(n.choices().subList(0,MAX_CHOICES-1));kept.add(n.choices().getLast());
            var nodes=new LinkedHashMap<>(s.tree().nodes());n=new Node(n.text(),kept);nodes.put(s.node(),n);
            s=new Session(s.entity(),s.builder(),new Tree(s.tree().name(),s.tree().voice(),nodes,s.tree().quest(),s.tree().state()),s.node());
        }
        if(n.choices().isEmpty())SESSIONS.remove(p.getUuid());else SESSIONS.put(p.getUuid(),s);
        var texts=n.choices().stream().map(Choice::text).toList();
        var tags=n.choices().stream().map(c->c.action().isEmpty()?c.next():c.action()).toList();
        ServerPlayNetworking.send(p,new DialoguePayload(s.entity(),s.tree().name(),s.tree().voice(),n.text(),texts,tags,s.tree().quest(),s.tree().state()));
    }

    public static void choose(ServerPlayerEntity p,int entity,int index){
        var s=SESSIONS.get(p.getUuid());
        if(s==null||s.entity()!=entity)return;
        var speaker=p.getWorld().getEntityById(entity);
        if(speaker==null||!speaker.isAlive()||p.squaredDistanceTo(speaker)>RANGE*RANGE||!p.isAlive()){SESSIONS.remove(p.getUuid());return;}
        var n=s.tree().nodes().get(s.node());
        if(n==null||index<0||index>=n.choices().size())return;
        var c=n.choices().get(index);
        String next=c.next();
        boolean changed=false;
        for(String action:c.action().split("\\|")){
            if(action.isEmpty())continue;
            var result=run(p,speaker,action);
            if(result==Result.FAIL){next=c.next().equals("end")?"end":"fail";break;}
            if(result==Result.CLOSED){SESSIONS.remove(p.getUuid());return;}
            changed|=result==Result.CHANGED;
        }
        if(next.equals("end")){SESSIONS.remove(p.getUuid());return;}
        var tree=changed?s.builder().get():s.tree();
        if(!tree.nodes().containsKey(next))next=tree.nodes().containsKey("fail")&&next.equals("fail")?"fail":"root";
        show(p,new Session(entity,s.builder(),tree,next));
    }

    private enum Result{OK,CHANGED,FAIL,CLOSED}

    /**
     * quest_start:id (asks for a quest that has not begun), quest_brief:id (its giver has explained it), quest_claim:id, choice:id:value (a kept answer), give:item:count (only reached after a successful claim or choice in the same answer),
     * song:name, trade (abre a tela do mercador e fecha a conversa).
     */
    private static Result run(ServerPlayerEntity p,Entity speaker,String action){
        String[] a=action.split(":",2);
        switch(a[0]){
            // Asking about a quest that has not begun (the limit was reached, or it was given up) is a trigger of its own.
            case "quest_start"->{return QuestService.resume(p,a[1])==QuestRules.StartResult.OK?Result.CHANGED:Result.FAIL;}
            // The giver has told what the quest is about: from now on the conversation only reminds.
            case "quest_brief"->{
                var data=com.aetheria.quests.QuestDataAttachment.get(p);
                if(data.isActive(a[1])&&!data.briefed(a[1])){com.aetheria.quests.QuestDataAttachment.set(p,data.withBriefed(a[1]));QuestService.syncToClient(p);}
                return Result.OK;
            }
            case "quest_claim"->{return QuestService.claim(p,a[1])==QuestRules.ClaimResult.OK?Result.CHANGED:Result.FAIL;}
            case "give"->{
                int cut=a[1].lastIndexOf(':');
                var item=Registries.ITEM.get(Identifier.of(a[1].substring(0,cut)));
                var stack=new net.minecraft.item.ItemStack(item,Math.clamp(Integer.parseInt(a[1].substring(cut+1)),1,64));
                if(!p.giveItemStack(stack))p.dropItem(stack,false);
                return Result.OK;
            }
            case "song"->{com.aetheria.registry.ModSounds.song(p,a[1]);return Result.OK;}
            // rumor:<teller>:<id>: the rumor this answer told goes into the Traveler's Diary, heard where the speaker stands.
            case "rumor"->{String[] r=a[1].split(":",2);if(r.length==2)com.aetheria.journey.TravelerDiary.heard(p,r[1],r[0],speaker.getBlockPos());return Result.OK;}
            case "choice"->{ // choice:<id>:<value>: uma resposta guardada para sempre; a primeira vale, e uma repetição falha para nenhum presente ser dado duas vezes
                int cut=a[1].lastIndexOf(':');String id=a[1].substring(0,cut);
                var data=com.aetheria.quests.QuestDataAttachment.get(p);
                if(data.choice(id)!=0)return Result.FAIL;
                com.aetheria.quests.QuestDataAttachment.set(p,data.withChoice(id,Integer.parseInt(a[1].substring(cut+1))));
                QuestService.syncToClient(p);
                p.playSound(net.minecraft.sound.SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME,.6F,1.1F);
                return Result.CHANGED;
            }
            case "bless"->{
                p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.REGENERATION,600,0));
                p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.LUCK,6000,0));
                com.aetheria.registry.ModSounds.play(p.getServerWorld(),p.getPos(),"heal_sparkle",net.minecraft.sound.SoundCategory.NEUTRAL,.8F,1);
                return Result.OK;
            }
            case "buy"->{ // buy:ns:cost:count:ns:item:count
                String[] b=a[1].split(":");
                var cost=Registries.ITEM.get(Identifier.of(b[0],b[1]));int price=Integer.parseInt(b[2]);
                var goods=new net.minecraft.item.ItemStack(Registries.ITEM.get(Identifier.of(b[3],b[4])),Integer.parseInt(b[5]));
                if(p.getInventory().count(cost)<price)return Result.FAIL;
                int left=price;
                for(int slot=0;slot<p.getInventory().size()&&left>0;slot++){var s=p.getInventory().getStack(slot);if(s.isOf(cost)){int n=Math.min(left,s.getCount());s.decrement(n);left-=n;}}
                if(!p.giveItemStack(goods))p.dropItem(goods,false);
                return Result.OK;
            }
            case "trade"->{
                SESSIONS.remove(p.getUuid());
                if(speaker instanceof net.minecraft.entity.passive.MerchantEntity merchant)VillagerTalk.trade(p,merchant);
                return Result.CLOSED;
            }
            case "contracts"->{SESSIONS.remove(p.getUuid());return com.aetheria.exploration.VillageContracts.openBoard(p,a.length>1?a[1]:"village")?Result.CLOSED:Result.FAIL;} // mostra um quadro de guilda (capital: só dentro de Valcoroa)
            case "pardon"->{return com.aetheria.city.CityStreetLife.pardon(p,speaker)?Result.CHANGED:Result.FAIL;} // a multa de uma cidade, paga a um guarda
            case "inn_rest"->{return com.aetheria.city.CityServices.rest(p,a.length>1?a[1]:"")?Result.CHANGED:Result.FAIL;}
            case "inn_treat"->{return com.aetheria.city.CityFestivals.claimTreat(p,a.length>1?a[1]:"")?Result.CHANGED:Result.FAIL;}
            case "smith_repair"->{return com.aetheria.city.CityServices.repairHeld(p,a.length>1?a[1]:"")?Result.CHANGED:Result.FAIL;}
            case "smith_infuse"->{return com.aetheria.city.CityServices.tryInfuse(p,a.length>1?a[1]:"")?Result.CHANGED:Result.FAIL;}
            case "atlantis_shrine"->{return com.aetheria.atlantis.Atlantis.shrineBlessing(p)?Result.OK:Result.FAIL;}
            case "atlantis_defense"->{return com.aetheria.atlantis.AtlantisDefense.start(p)?Result.CLOSED:Result.FAIL;}
            case "dragon"->{return com.aetheria.dragon.DragonTaming.act(p,speaker,a[1])?Result.OK:Result.FAIL;}
            default->{return Result.OK;}
        }
    }

    public static void forget(ServerPlayerEntity p){SESSIONS.remove(p.getUuid());}

    private DialogueService(){}
}
