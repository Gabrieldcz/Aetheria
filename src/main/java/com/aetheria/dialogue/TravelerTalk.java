package com.aetheria.dialogue;

import com.aetheria.dialogue.DialogueService.Choice;
import com.aetheria.dialogue.DialogueService.Node;
import com.aetheria.entity.ModEntities;
import com.aetheria.entity.TravelerEntity;
import com.aetheria.quests.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import java.util.*;

/** Conversas com viajantes da estrada, suas tarefas, e o spawner que os põe nas estradas durante o dia. */
public final class TravelerTalk {
    /** Nomes por tipo, para que o nome sempre combine com o título (bardo, cavaleiro, estudioso, patrulheiro, peregrino, mascate). */
    private static final List<List<String>> NAMES=List.of(List.of("Lira","Tadeu","Osvaldo","Cecília"),List.of("Anselma","Leonor","Valéria","Graça"),
        List.of("Horácio","Teodoro","Matias","Felipe"),List.of("Inês","Sabina","Priscila","Noêmia"),List.of("Joaquim","Duarte","Vasco","Renato"),
        List.of("Bruno","Esmeralda","Gaspar","Rosália"),List.of("Flora","Jacinta","Celeste","Iolanda"),List.of("Ambrósio","Silvano","Bartolomeu","Severino"));
    public static final List<String> ERRANDS=List.of("trv_esqueletos","trv_bosque_prisma","trv_creepers","trv_ametista","trv_deserto","trv_cristal_raro");
    private static final String[][] LINES={
        {"Ah, uma plateia! Sente-se, a estrada é longa e a música é curta.","Toco nas praças por um pão e nas tavernas por uma história. A ocarina é minha única bagagem.","Toque uma canção para mim.","O bardo leva a ocarina aos lábios e o ar em volta parece prender a respiração."},
        {"Saudações, viajante. Que a sua lâmina fique limpa e a sua estrada, curta.","Juro proteger quem anda sozinho. Já andei sozinha demais para deixar outros fazerem o mesmo.","Me ensine algo sobre lutar.","Observe antes de golpear. Todo inimigo grande respira antes de atacar: um brilho, um som, uma pausa. Esse é o seu momento de sair do caminho. Depois, é o seu turno."},
        {"Fascinante! Desculpe, não é você, é esta pedra. Bem, você também é fascinante.","Estudo as ruínas dos guardiões antigos. Eles deixaram frases nos muros, e eu deixo perguntas no caderno.","Conte-me sobre os guardiões.","Antes das cidades, cinco guardiões costuraram o mundo com selos: Memória, Cinza, Maré, Raiz e Vazio. Um sexto quis costurar o tempo também, para que nada mais mudasse. Os outros recusaram. Ele nunca perdoou."},
        {"Shh. Ali atrás daquela colina tem movimento. Ah, é só você.","Patrulho as trilhas entre as vilas. Conheço cada pegada, menos as minhas, que vivo esquecendo.","Há perigo por aqui?",""},
        {"Paz no caminho. Sente-se, se quiser; a pedra é dura, mas é honesta.","Ando de santuário em santuário, rezando para que os selos aguentem mais um dia.","Abençoe minha jornada.","O peregrino toca seu ombro e murmura palavras antigas. Você se sente mais leve."},
        {"Bugigangas! Relíquias! Coisas que talvez funcionem! Chegue mais!","Compro de quem acha e vendo para quem procura. Às vezes as duas pessoas são a mesma.","O que você tem de especial?","Tenho uma semente de vida, achada num baú de santuário. Doze esmeraldas e ela é sua. Preço de amigo. De amigo rico."},
        {"Cuidado onde pisa! Essa folhinha aí cura febre. Ou causa. Nunca lembro qual.","Colho ervas entre as raízes velhas. A mata dá remédio para quem pede com educação.","Tem algum remédio para mim?","Mastigue isto devagar. Tem gosto de chuva, mas fecha qualquer arranhão."},
        {"Hm. Faz três invernos que ninguém passa por aqui. Sente-se, se não tiver pressa.","Vivi na cidade um dia. Agora converso com as árvores; elas interrompem menos.","Conhece algum segredo da mata?",""}};
    private static final String[] FAREWELL={"Que a música te encontre na estrada.","Volte com cicatrizes pequenas e histórias grandes.","Anote o que vir! Tudo! Até as nuvens.","Siga pela trilha iluminada. As escuras são minhas.","Que os selos guardem seus passos.","Volte sempre! Traga esmeraldas!","Leve uma folha de hortelã. Para o caminho.","As árvores grandes guardam o que os homens esquecem. Vá em paz."};

    public static String name(UUID id,int kind){var pool=NAMES.get(Math.floorMod(kind,NAMES.size()));return pool.get(Math.floorMod(id.hashCode(),pool.size()));}

    public static void open(ServerPlayerEntity p,TravelerEntity t){
        t.settle();
        DialogueService.open(p,t,()->tree(p,t),"root");
    }

    static DialogueService.Tree tree(ServerPlayerEntity p,TravelerEntity t){
        int k=t.kind();var lines=LINES[k];
        var nodes=new LinkedHashMap<String,Node>();var root=new ArrayList<Choice>();
        var data=QuestDataAttachment.get(p);
        for(String qid:ERRANDS){
            var q=Quests.byId(qid).orElse(null);
            if(q!=null&&QuestRules.state(q,data)==QuestRules.State.COMPLETED){
                root.add(new Choice("Cumpri o pedido: \""+q.title()+"\".","claim"));
                nodes.put("claim",Node.say(q.dialogue().get(2),new Choice("Foi um prazer.","thanks","quest_claim:"+qid)));
                nodes.put("thanks",Node.say(q.dialogue().get(3)));
                break;
            }
        }
        // As with the villagers: an errand begins when the traveller is met; one that has not begins by being asked about.
        String errand=null;
        for(String e:ERRANDS)if(data.isActive(e))errand=e;
        if(errand==null){int start=Math.floorMod(t.getUuid().hashCode(),ERRANDS.size());
            for(int i=0;i<ERRANDS.size()&&errand==null;i++){var e=ERRANDS.get((start+i)%ERRANDS.size());var q=Quests.byId(e).orElse(null);if(q!=null&&QuestRules.state(q,data)==QuestRules.State.AVAILABLE)errand=e;}}
        var q=errand==null?null:Quests.byId(errand).orElse(null);
        var state=q==null?null:QuestRules.state(q,data);
        root.add(new Choice(lines[2],"special"));
        root.add(new Choice("Precisa de alguma coisa?","errand",state==QuestRules.State.AVAILABLE?"quest_start:"+q.id():""));
        root.add(new Choice("Quem é você?","about"));
        // Travelers carry the news of the roads: a rumor of what lies beyond, written in the diary when told.
        String heard=com.aetheria.journey.TravelerDiary.nextRumor(p,"traveler");
        root.add(new Choice("dialogue.aetheria.ask_rumor","road",heard==null?"":"rumor:traveler:"+heard));
        nodes.put("road",Node.say(heard==null?"rumor.aetheria.none.traveler":"rumor.aetheria."+heard+".said",new Choice("dialogue.aetheria.rumor_thanks","root")));
        root.add(new Choice("Boa viagem!","bye"));
        String special=lines[3];
        Choice back=new Choice("Obrigado.","root");
        switch(t.kindId()){
            case "bard"->nodes.put("special",Node.say(special,new Choice("Que bonito.","root","song:"+List.of("quest","trial","puzzle").get(p.getRandom().nextInt(3)))));
            case "ranger"->{
                int count=p.getServerWorld().getEntitiesByClass(HostileEntity.class,t.getBoundingBox().expand(48),e->e.isAlive()).size();
                nodes.put("special",Node.say(count==0?"Tudo limpo por enquanto. Aproveite enquanto dura.":count<4?"Sinto "+count+" criaturas hostis por perto. Nada que você não aguente.":"Há pelo menos "+count+" criaturas hostis rondando. Eu não ficaria aqui depois do anoitecer.",back));
            }
            case "pilgrim"->nodes.put("special",Node.say(special+" "+nearestCity(p),new Choice("Obrigado pela bênção.","root","bless")));
            case "peddler"->{
                nodes.put("special",Node.say(special,new Choice("Fechado! (12 esmeraldas)","sold","buy:minecraft:emerald:12:aetheria:semente_de_vida:1"),new Choice("Caro demais.","root")));
                nodes.put("sold",Node.say("Negócio feito! Cuide bem dela, ela sente quando é esquecida."));
                nodes.put("fail",Node.say("Hum, faltam esmeraldas aí. Volte quando estiver mais rico. Eu espero, eu sempre espero."));
            }
            case "herbalist"->nodes.put("special",Node.say(special,new Choice("Obrigado, vou guardar.","root","give:minecraft:sweet_berries:6|bless")));
            case "hermit"->nodes.put("special",Node.say(secret(p),back));
            default->nodes.put("special",Node.say(special,back));
        }
        if(q==null)nodes.put("errand",Node.say("Por ora, nada. Você já fez muito pelos viajantes.",back));
        else if(state==QuestRules.State.ACTIVE&&data.briefed(q.id()))nodes.put("errand",Node.say(q.dialogue().get(1)+" (Qualquer viajante recebe.)",back));
        else if(state==QuestRules.State.ACTIVE)nodes.put("errand",Node.say(q.dialogue().get(0),new Choice("Eu cuido disso.","errand_ok","quest_brief:"+q.id()),new Choice("Depois eu vejo isso.","root")));
        else nodes.put("errand",Node.say(q.dialogue().get(0),new Choice("Entendi.","root")));
        nodes.putIfAbsent("fail",Node.say("Você já carrega tarefas demais, amigo. Termine alguma e me procure de novo."));
        nodes.put("errand_ok",Node.say("Ótimo! Se não me achar, conte a qualquer viajante. Nós conversamos muito entre nós."));
        nodes.put("about",Node.say("Sou "+name(t.getUuid(),k)+". "+lines[1],back));
        nodes.put("bye",Node.say(FAREWELL[k]));
        nodes.put("root",new Node(lines[0],root));
        return new DialogueService.Tree(name(t.getUuid(),k),.85F+k*.07F,nodes,q==null?"":q.id(),q==null?"DEFAULT":state.name());
    }

    /** O eremita conhece a mata: o baú mais próximo que ninguém abriu ainda, a poucos chunks. */
    private static String secret(ServerPlayerEntity p){
        var w=p.getServerWorld();BlockPos best=null;double d=Double.MAX_VALUE;
        int cx=p.getBlockX()>>4,cz=p.getBlockZ()>>4;
        for(int x=cx-5;x<=cx+5;x++)for(int z=cz-5;z<=cz+5;z++){
            if(!w.isChunkLoaded(x,z))continue;
            for(var be:w.getChunk(x,z).getBlockEntities().values())
                if(be instanceof net.minecraft.block.entity.LootableContainerBlockEntity l&&l.getLootTable()!=null){double dd=be.getPos().getSquaredDistance(p.getPos());if(dd<d){d=dd;best=be.getPos();}}
        }
        if(best==null)return "Esta parte da mata já não guarda nada. Mas as árvores gigantes, ah... às vezes têm um oco na raiz. Procure por elas.";
        double dx=best.getX()-p.getX(),dz=best.getZ()-p.getZ();
        String[] dirs={"ao leste","ao sudeste","ao sul","ao sudoeste","a oeste","ao noroeste","ao norte","ao nordeste"};
        String dir=dirs[Math.floorMod((int)Math.round(Math.atan2(dz,dx)/(Math.PI/4)),8)];
        int dist=(int)Math.sqrt(d);
        String depth=best.getY()<p.getBlockY()-6?", lá embaixo, sob a terra":best.getY()>p.getBlockY()+6?", lá em cima":"";
        return "Há algo esquecido "+dir+", a umas "+dist+" passadas"+depth+". Ninguém abriu ainda. Não diga que fui eu que contei.";
    }

    private static String nearestCity(ServerPlayerEntity p){
        var anchors=StoryLocations.anchors(p.getServer());String best=null;double d=Double.MAX_VALUE;
        for(var e:anchors.entrySet()){
            if(!e.getKey().startsWith("aetheria:city_")||!e.getValue().dimension().equals(p.getWorld().getRegistryKey().getValue().toString()))continue;
            double dd=e.getValue().position().squaredDistanceTo(p.getPos());if(dd<d){d=dd;best=e.getKey();}
        }
        if(best==null)return "Não sinto nenhuma cidade por perto. Siga as estradas.";
        String city=switch(best.substring("aetheria:city_".length())){case "limiar"->"Limiar";case "vidral"->"Vidral";case "forjaluto"->"Forjaluto";case "mare_vela"->"Maré-Vela";default->"uma cidade";};
        return "A cidade mais próxima é "+city+": "+StoryLocations.navigation(anchors.get(best),p.getWorld().getRegistryKey().getValue().toString(),p.getX(),p.getZ())+".";
    }

    /** De dia, de vez em quando um viajante aparece em terreno aberto a 24-40 blocos de um jogador que não tenha nenhum por perto. */
    public static void init(){
        ServerTickEvents.END_SERVER_TICK.register(TravelerTalk::tick);
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(net.minecraft.server.command.CommandManager.literal("aetheria").requires(src->src.hasPermissionLevel(2))
            .then(net.minecraft.server.command.CommandManager.literal("traveler").then(net.minecraft.server.command.CommandManager.argument("kind",com.mojang.brigadier.arguments.StringArgumentType.word())
                .suggests((c,b)->net.minecraft.command.CommandSource.suggestMatching(TravelerEntity.KINDS,b))
                .executes(c->{int kind=java.util.Arrays.asList(TravelerEntity.KINDS).indexOf(com.mojang.brigadier.arguments.StringArgumentType.getString(c,"kind"));
                    if(kind<0)return 0;var t=spawn(c.getSource().getWorld(),BlockPos.ofFloored(c.getSource().getPosition()),kind);
                    if(t!=null){t.settle();float yaw=c.getSource().getRotation().y;t.setYaw(yaw);t.setHeadYaw(yaw);t.setBodyYaw(yaw);}
                    return t==null?0:1;})))));
    }

    private static void tick(MinecraftServer server){
        if(server.getTicks()%200!=0)return;
        var w=server.getOverworld();
        if(!w.getGameRules().getBoolean(net.minecraft.world.GameRules.DO_MOB_SPAWNING))return;
        for(var p:w.getPlayers()){
            boolean forest=com.aetheria.expansion.ForestLife.forest(w.getBiome(p.getBlockPos()).getKey().map(k->k.getValue().getPath()).orElse(""));
            if(!w.isDay()&&!(forest&&w.getTimeOfDay()%24000<13500))continue;
            if(p.isSpectator()||w.random.nextInt(forest?12:18)!=0)continue;
            if(!w.getEntitiesByClass(TravelerEntity.class,p.getBoundingBox().expand(96),e->true).isEmpty())continue;
            double a=w.random.nextDouble()*Math.PI*2,r=24+w.random.nextDouble()*16;
            int x=(int)(p.getX()+Math.cos(a)*r),z=(int)(p.getZ()+Math.sin(a)*r);
            var top=w.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,new BlockPos(x,0,z));
            var ground=w.getBlockState(top.down());
            if(!ground.isSolidBlock(w,top.down())||!w.getFluidState(top).isEmpty()||!forest&&!w.isSkyVisible(top))continue;
            // A mata tem seu próprio povo (herbalista, eremita) além de patrulheiros e bardos; as estradas recebem os outros.
            int[] pool=forest?new int[]{6,7,6,7,3,0}:new int[]{0,1,2,3,4,5};
            spawn(w,top,pool[w.random.nextInt(pool.length)]);
        }
    }

    public static TravelerEntity spawn(World w,BlockPos at,int kind){
        var t=ModEntities.TRAVELER.create(w);
        if(t==null)return null;
        t.setKind(kind);
        t.refreshPositionAndAngles(at.getX()+.5,at.getY(),at.getZ()+.5,w.random.nextFloat()*360,0);
        if(w instanceof net.minecraft.server.world.ServerWorld sw)t.initialize(sw,sw.getLocalDifficulty(at),SpawnReason.EVENT,null);
        t.setKind(kind);
        w.spawnEntity(t);
        return t;
    }

    private TravelerTalk(){}
}
