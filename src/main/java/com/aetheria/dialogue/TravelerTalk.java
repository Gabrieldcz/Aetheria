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
    // Every line is a key of the language files (dialogue.aetheria.traveler.*): the player's client picks the language.
    // Each kind has greet, about, ask, special (not the ranger nor the hermit, whose answers are worked out) and farewell.
    private static String l(String key,String... args){return DialogueService.line("dialogue.aetheria.traveler."+key,args);}
    /** Eight bearings, in the order of atan2(dz, dx) by eighths: east first, then clockwise (south is +z). */
    private static String bearing(double dx,double dz){return "dialogue.aetheria.traveler.dir."+Math.floorMod((int)Math.round(Math.atan2(dz,dx)/(Math.PI/4)),8);}

    public static String name(UUID id,int kind){var pool=NAMES.get(Math.floorMod(kind,NAMES.size()));return pool.get(Math.floorMod(id.hashCode(),pool.size()));}

    public static void open(ServerPlayerEntity p,TravelerEntity t){
        t.settle();
        DialogueService.open(p,t,()->tree(p,t),"root");
    }

    static DialogueService.Tree tree(ServerPlayerEntity p,TravelerEntity t){
        int k=t.kind();String kind=TravelerEntity.KINDS[k];
        var nodes=new LinkedHashMap<String,Node>();var root=new ArrayList<Choice>();
        var data=QuestDataAttachment.get(p);
        for(String qid:ERRANDS){
            var q=Quests.byId(qid).orElse(null);
            if(q!=null&&QuestRules.state(q,data)==QuestRules.State.COMPLETED){
                root.add(new Choice(l("claim",QuestText.titleLine(q)),"claim"));
                nodes.put("claim",Node.say(QuestText.dialogueLine(q,2),new Choice(l("pleasure"),"thanks","quest_claim:"+qid)));
                nodes.put("thanks",Node.say(QuestText.dialogueLine(q,3)));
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
        root.add(new Choice(l(kind+".ask"),"special"));
        root.add(new Choice(l("need"),"errand",state==QuestRules.State.AVAILABLE?"quest_start:"+q.id():""));
        root.add(new Choice(l("who"),"about"));
        // Travelers carry the news of the roads: a rumor of what lies beyond, written in the diary when told.
        String heard=com.aetheria.journey.TravelerDiary.nextRumor(p,"traveler");
        root.add(new Choice("dialogue.aetheria.ask_rumor","road",heard==null?"":"rumor:traveler:"+heard));
        nodes.put("road",Node.say(heard==null?"rumor.aetheria.none.traveler":"rumor.aetheria."+heard+".said",new Choice("dialogue.aetheria.rumor_thanks","root")));
        root.add(new Choice(l("safe_travels"),"bye"));
        String special=l(kind+".special");
        Choice back=new Choice(l("thanks"),"root");
        switch(t.kindId()){
            case "bard"->nodes.put("special",Node.say(special,new Choice(l("lovely"),"root","song:"+List.of("quest","trial","puzzle").get(p.getRandom().nextInt(3)))));
            case "ranger"->{
                int count=p.getServerWorld().getEntitiesByClass(HostileEntity.class,t.getBoundingBox().expand(48),e->e.isAlive()).size();
                nodes.put("special",Node.say(count==0?l("ranger.clear"):count<4?l("ranger.few",String.valueOf(count)):l("ranger.many",String.valueOf(count)),back));
            }
            case "pilgrim"->nodes.put("special",Node.say(nearestCity(p),new Choice(l("thanks_blessing"),"root","bless")));
            case "peddler"->{
                nodes.put("special",Node.say(special,new Choice(l("peddler.deal"),"sold","buy:minecraft:emerald:12:aetheria:semente_de_vida:1"),new Choice(l("peddler.too_dear"),"root")));
                nodes.put("sold",Node.say(l("peddler.sold")));
                nodes.put("fail",Node.say(l("peddler.short")));
            }
            case "herbalist"->nodes.put("special",Node.say(special,new Choice(l("herbalist.keep"),"root","give:minecraft:sweet_berries:6|bless")));
            case "hermit"->nodes.put("special",Node.say(secret(p),back));
            default->nodes.put("special",Node.say(special,back));
        }
        if(q==null)nodes.put("errand",Node.say(l("no_errand"),back));
        else if(state==QuestRules.State.ACTIVE&&data.briefed(q.id()))nodes.put("errand",Node.say(l("errand_reminder",QuestText.dialogueLine(q,1)),back));
        else if(state==QuestRules.State.ACTIVE)nodes.put("errand",Node.say(QuestText.dialogueLine(q,0),new Choice(l("on_it"),"errand_ok","quest_brief:"+q.id()),new Choice(l("later"),"root")));
        else nodes.put("errand",Node.say(QuestText.dialogueLine(q,0),new Choice(l("understood"),"root")));
        nodes.putIfAbsent("fail",Node.say(l("hands_full")));
        nodes.put("errand_ok",Node.say(l("errand_ok")));
        nodes.put("about",Node.say(l("about",name(t.getUuid(),k),"dialogue.aetheria.traveler."+kind+".about"),back));
        nodes.put("bye",Node.say(l(kind+".farewell")));
        nodes.put("root",new Node(l(kind+".greet"),root));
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
        if(best==null)return l("hermit.nothing");
        String dir=bearing(best.getX()-p.getX(),best.getZ()-p.getZ());
        String dist=String.valueOf((int)Math.sqrt(d));
        return l(best.getY()<p.getBlockY()-6?"hermit.found_below":best.getY()>p.getBlockY()+6?"hermit.found_above":"hermit.found",dir,dist);
    }

    /** The pilgrim's blessing with the nearest town (a line with arguments cannot be an argument of another). */
    private static String nearestCity(ServerPlayerEntity p){
        var anchors=StoryLocations.anchors(p.getServer());String best=null;double d=Double.MAX_VALUE;
        for(var e:anchors.entrySet()){
            if(!e.getKey().startsWith("aetheria:city_")||!e.getValue().dimension().equals(p.getWorld().getRegistryKey().getValue().toString()))continue;
            double dd=e.getValue().position().squaredDistanceTo(p.getPos());if(dd<d){d=dd;best=e.getKey();}
        }
        if(best==null)return l("pilgrim.special_no_city");
        var a=anchors.get(best);double dx=a.x()-p.getX(),dz=a.z()-p.getZ();
        return l("pilgrim.special_city","city.aetheria."+best.substring("aetheria:city_".length()),bearing(dx,dz),String.valueOf(Math.round(Math.hypot(dx,dz))));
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
