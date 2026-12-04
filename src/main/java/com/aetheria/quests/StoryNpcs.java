package com.aetheria.quests;

import com.aetheria.entity.StoryNpcEntity;
import com.aetheria.network.NpcDialoguePayload;
import net.minecraft.entity.*;
import net.minecraft.registry.*;
import net.minecraft.util.Identifier;
import net.minecraft.server.network.ServerPlayerEntity;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import java.util.*;
import static net.minecraft.server.command.CommandManager.*;

public final class StoryNpcs {
    public static final List<String> IDS=List.of("iara","nilo","brasa","salvia","elian","vespera","mael","orun","persefone");
    public static final Map<String,String> NAMES=Map.of("iara","Iara","nilo","Nilo","brasa","Brasa","salvia","Sálvia","elian","Elian","vespera","Véspera","mael","Mael","orun","Orun","persefone","Perséfone");
    public static final Map<String,String> DEFAULTS=Map.of("iara","Você ouviu a pedra também. Espero que ela tenha sido educada.","nilo","Mapas mentem menos que reis. E exigem menos impostos.","brasa","Volte inteiro; o resto eu conserto.","salvia","Colha o bastante; deixe raízes. Elas chegaram primeiro.","elian","Observe antes de desembainhar. Meu caderno agradece.","vespera","Leve luz. Eu guardo a retaguarda.","mael","Quando a água cantar, escute da margem.","orun","Aceito esmeraldas e histórias verdadeiras. Troco, raramente.","persefone","Seis sementes me prendem aqui. O resto de mim ainda lembra do sol.");
    public static final Map<String,EntityType<StoryNpcEntity>> TYPES=new LinkedHashMap<>();
    public static void init() {
        for(var id:IDS) {
            var type=Registry.register(Registries.ENTITY_TYPE,Identifier.of("aetheria","npc_"+id),EntityType.Builder.create(StoryNpcEntity::new,SpawnGroup.MISC).dimensions(.6F,1.95F).eyeHeight(1.65F).maxTrackingRange(8).build());
            TYPES.put(id,type);
            net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(type,net.minecraft.entity.passive.VillagerEntity.createVillagerAttributes());
        }
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(literal("aetheria").requires(s->s.hasPermissionLevel(2)).then(literal("npc").then(literal("spawn").then(argument("tipo",com.mojang.brigadier.arguments.StringArgumentType.word()).suggests((c,b)->net.minecraft.command.CommandSource.suggestMatching(IDS,b)).executes(c->{
            var type=TYPES.get(com.mojang.brigadier.arguments.StringArgumentType.getString(c,"tipo"));if(type==null)return 0;
            var npc=type.create(c.getSource().getWorld());if(npc==null)return 0;
            npc.refreshPositionAndAngles(c.getSource().getPosition().x,c.getSource().getPosition().y,c.getSource().getPosition().z,180,0);
            return c.getSource().getWorld().spawnEntity(npc)?1:0;
        }))))));
    }
    public static String giver(QuestDefinition q) {
        return q.npc();
    }
    public static String recipient(QuestDefinition q) {
        var last=q.objectives().getLast();return last.type()==QuestObjectiveType.TALK_NPC?last.target():q.npc();
    }
    public static boolean nearby(ServerPlayerEntity p,String identity) {
        // Recados e quests de viajante: qualquer aldeão (ou viajante) ao alcance pode entregá-los e recebê-los.
        if(identity.contains(":"))return !p.getServerWorld().getOtherEntities(p,p.getBoundingBox().expand(6),e->e.isAlive()&&!(e instanceof StoryNpcEntity)&&Registries.ENTITY_TYPE.getId(e.getType()).toString().equals(identity)).isEmpty();
        return p.getServerWorld().getEntitiesByClass(StoryNpcEntity.class,p.getBoundingBox().expand(6),n->n.identity().equals(identity)&&accessible(p,n)).size()>0;
    }
    private static boolean relevant(QuestDefinition q,PlayerQuestData data,String identity) {
        return giver(q).equals(identity) || data.isActive(q.id())&&recipient(q).equals(identity);
    }
    public static boolean accessible(ServerPlayerEntity p,StoryNpcEntity npc) {return p.isAlive()&&!p.isSpectator()&&npc.isAlive()&&p.squaredDistanceTo(npc)<=36&&p.canSee(npc);}
    /** Abre a conversa com ramificações (com.aetheria.dialogue.StoryTalk); page escolhe uma página de missão diretamente. */
    public static void open(ServerPlayerEntity p,StoryNpcEntity npc,int page) {
        if(!accessible(p,npc))return;
        com.aetheria.dialogue.DialogueService.open(p,npc,()->com.aetheria.dialogue.StoryTalk.tree(p,npc),page==0?"root":"q"+page);
    }
    /** Ações diretas de quest por página (mantidas para os clientes de QA automatizado); as respostas do diálogo usam os mesmos serviços. */
    public static void action(ServerPlayerEntity p,int entityId,int page,String quest,String action) {
        if(!(p.getWorld().getEntityById(entityId) instanceof StoryNpcEntity npc)||!accessible(p,npc))return;
        var q=Quests.byId(quest).orElse(null);
        var data=QuestDataAttachment.get(p);
        if(q!=null&&(giver(q).equals(npc.identity())||data.isActive(q.id())&&recipient(q).equals(npc.identity()))) {
            if(action.equals("accept")&&giver(q).equals(npc.identity()))QuestService.start(p,quest);
            if(action.equals("claim")&&recipient(q).equals(npc.identity()))QuestService.claim(p,quest);
        }
        var quests=com.aetheria.dialogue.StoryTalk.quests(p,npc.identity());
        int at=quests.indexOf(q);if(at>=0)page=at;
        if(action.equals("next"))page++;
        int index=quests.isEmpty()?0:Math.floorMod(page,quests.size());
        com.aetheria.dialogue.DialogueService.open(p,npc,()->com.aetheria.dialogue.StoryTalk.tree(p,npc,index),quests.isEmpty()?"root":"q"+index);
    }
    private StoryNpcs(){}
}
