package com.aetheria.character;
import com.aetheria.skills.*;
import com.aetheria.stats.*;
import com.aetheria.tree.*;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import java.util.*;

public final class CharacterService {
    static final AttachmentType<CharacterProfile> PROFILE=AttachmentRegistry.create(Identifier.of("aetheria","character_profile"),b->b.persistent(CharacterProfile.CODEC).copyOnDeath().initializer(CharacterProfile::empty));
    private static final AttachmentType<Integer> POINT_VERSION=AttachmentRegistry.create(Identifier.of("aetheria","class_point_level"),b->b.persistent(com.mojang.serialization.Codec.INT).copyOnDeath().initializer(()->0));
    public static CharacterProfile get(ServerPlayerEntity p){return p.getAttachedOrCreate(PROFILE);}
    public static CharacterCatalog.Vocation vocation(ServerPlayerEntity p){return CharacterCatalog.vocation(get(p).vocation());}
    public static boolean create(ServerPlayerEntity p,String classId,String lineageId){
        var c=CharacterCatalog.vocation(classId);var l=CharacterCatalog.lineage(lineageId);
        if(get(p).chosen()||c==null||l==null||!p.isAlive()||p.isSpectator())return false;
        var old=SkillDataAttachment.get(p);int refund=old.nodes().stream().map(SkillTree::byId).flatMap(Optional::stream).mapToInt(TreeNode::cost).sum();
        SkillService.applyToggleModifiers(p,false);TreeService.respec(p);var after=SkillDataAttachment.get(p);
        int level=StatsAttachment.get(p).level();int extra=CharacterRules.progressionPoints(level)-com.aetheria.util.LevelCurve.skillPointsForLevel(level);
        p.setAttached(PROFILE,new CharacterProfile(classId,lineageId,List.of(c.starter(),"","",""),1));
        p.setAttached(POINT_VERSION,level);
        SkillDataAttachment.set(p,new PlayerSkillData(after.skillPoints()+Math.max(0,extra),List.of(c.starter()),List.of(),old.cooldowns(),List.of(classId+"_origin")));
        StatsService.set(p,CharacterRules.migrate(StatsAttachment.get(p),c,l));
        refresh(p);com.aetheria.resources.ResourceService.refill(p);sync(p);TreeService.syncToClient(p);
        p.sendMessage(Text.translatable("message.aetheria.character.path_chosen",Text.translatableWithFallback("class.aetheria."+c.id()+".name",c.name()),Text.translatableWithFallback("lineage.aetheria."+l.id()+".name",l.name()),refund),false);return true;
    }
    public static TreeRules.Result unlock(ServerPlayerEntity p,String nodeId){
        var t=CharacterCatalog.talent(nodeId);var profile=get(p);if(t==null)return TreeRules.Result.UNKNOWN_NODE;
        if(!profile.chosen())return TreeRules.Result.MISSING_PREREQUISITE;
        var d=SkillDataAttachment.get(p);var verdict=TalentRules.check(t,profile.vocation(),Set.copyOf(d.nodes()),d.skillPoints(),StatsAttachment.get(p).level());if(verdict!=TreeRules.Result.OK)return verdict;
        d=d.withNode(t.id()).withSkillPoints(d.skillPoints()-t.cost());if(t.kind().equals("skill"))d=d.withLearned(t.skill());SkillDataAttachment.set(p,d);
        if(t.kind().equals("skill")){var slots=profile.slots();int empty=slots.indexOf("");if(empty>=0)p.setAttached(PROFILE,profile.equip(empty,t.skill()));}
        refresh(p);sync(p);TreeService.syncToClient(p);return verdict;
    }
    public static boolean equip(ServerPlayerEntity p,String id,int slot){
        var profile=get(p);var a=CharacterCatalog.ability(id);if(!profile.chosen()||slot<0||slot>=CharacterProfile.SLOTS||a==null||!a.owner().equals(profile.vocation())||!SkillDataAttachment.get(p).isLearned(id))return false;
        p.setAttached(PROFILE,profile.equip(slot,id));sync(p);return true;
    }
    public static boolean reset(ServerPlayerEntity p){
        var profile=get(p);if(!profile.chosen()||!p.isAlive()||ClassCombat.inCombat(p)||p.getInventory().count(Items.EMERALD)<3)return false;
        int needed=3;for(int i=0;i<p.getInventory().size()&&needed>0;i++){var s=p.getInventory().getStack(i);if(s.isOf(Items.EMERALD)){int n=Math.min(needed,s.getCount());s.decrement(n);needed-=n;}}
        var d=SkillDataAttachment.get(p);int refund=TalentRules.spent(d.nodes());var c=vocation(p);
        SkillDataAttachment.set(p,new PlayerSkillData(d.skillPoints()+refund,List.of(c.starter()),List.of(),d.cooldowns(),List.of(c.id()+"_origin")));
        ClassCombat.cancelActions(p);p.setAttached(PROFILE,new CharacterProfile(profile.vocation(),profile.lineage(),List.of(c.starter(),"","",""),profile.version()));refresh(p);sync(p);TreeService.syncToClient(p);return true;
    }
    /** Efeitos de talento deste jogador, reconstruídos só quando os dados (imutáveis) de habilidades ou a vocação mudam. */
    public static TalentSummary summary(ServerPlayerEntity p){
        var data=SkillDataAttachment.get(p);String vocation=get(p).vocation();var m=SUMMARY.get(p.getUuid());
        if(m!=null&&m.data()==data&&m.summary().vocation().equals(vocation))return m.summary();
        var s=new TalentSummary(vocation,data.nodes());SUMMARY.put(p.getUuid(),new Memo(data,s));return s;
    }
    private record Memo(Object data,TalentSummary summary){}
    private static final Map<UUID,Memo> SUMMARY=new java.util.concurrent.ConcurrentHashMap<>();
    public static int count(ServerPlayerEntity p,String kind,int branch){return summary(p).count(kind,branch);}
    public static double maxMana(ServerPlayerEntity p){var profile=get(p);var c=vocation(p);var s=summary(p);return CharacterRules.mana(c,CharacterCatalog.lineage(profile.lineage()),StatsAttachment.get(p).arcane(),c!=null&&c.mana()>=12?s.count("capacity",-1):0)+s.general("g_mana");}
    public static double maxVigor(ServerPlayerEntity p){var c=vocation(p);var st=StatsAttachment.get(p);var s=summary(p);return CharacterRules.vigor(c,st.dexterity(),st.vitality(),c!=null&&c.mana()<12?s.count("capacity",-1):0)+s.general("g_vigor");}
    public static double regen(ServerPlayerEntity p,boolean mana){return CharacterRules.regen(vocation(p),CharacterCatalog.lineage(get(p).lineage()),mana)*(1+summary(p).general("g_regen"));}
    private static Identifier id(String path){return Identifier.of("aetheria",path);}
    public static void refresh(ServerPlayerEntity p){
        var l=CharacterCatalog.lineage(get(p).lineage());String lineage=l==null?"":l.id();var s=summary(p);
        StatsService.setModifier(p,EntityAttributes.GENERIC_MOVEMENT_SPEED,id("lineage/sylvan"),lineage.equals("sylvan")?.003:0);
        StatsService.setModifier(p,EntityAttributes.GENERIC_ARMOR,id("lineage/stoneborn"),lineage.equals("stoneborn")?2:0);
        StatsService.setModifier(p,EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE,id("lineage/stoneborn_footing"),lineage.equals("stoneborn")?.2:0);
        Lineages.refresh(p,lineage);
        // A árvore compartilhada: um modificador por atributo, a soma dos seus nós, então respec e reparo só o sobrescrevem.
        StatsService.setModifier(p,EntityAttributes.GENERIC_MAX_HEALTH,id("general/health"),s.general("g_health"));
        StatsService.setModifier(p,EntityAttributes.GENERIC_ARMOR,id("general/armor"),s.general("g_armor"));
        StatsService.setModifier(p,EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE,id("general/knockback"),s.general("g_knockback"));
        StatsService.setModifier(p,EntityAttributes.GENERIC_MOVEMENT_SPEED,id("general/speed"),s.general("g_speed"));
        StatsService.setModifier(p,EntityAttributes.GENERIC_LUCK,id("general/luck"),s.general("g_luck"));
        if(p.getHealth()>p.getMaxHealth())p.setHealth(p.getMaxHealth());
        int level=StatsAttachment.get(p).level(),paid=p.getAttachedOrCreate(POINT_VERSION);
        if(get(p).chosen()&&level>paid){int oldDefault=com.aetheria.util.LevelCurve.skillPointsForLevel(level)-com.aetheria.util.LevelCurve.skillPointsForLevel(paid);int extra=level-paid-oldDefault;var d=SkillDataAttachment.get(p);SkillDataAttachment.set(p,d.withSkillPoints(d.skillPoints()+Math.max(0,extra)));p.setAttached(POINT_VERSION,level);}
    }
    /** Reparo no login: remove nós que o catálogo não tem mais (ou que perderam um pré-requisito) e os reembolsa uma vez. */
    public static void recompute(ServerPlayerEntity p){
        var c=vocation(p);if(c==null)return;var d=SkillDataAttachment.get(p);
        var fixed=TalentRules.repair(d.nodes(),c.id(),CharacterCatalog::talent);
        if(!fixed.dropped().isEmpty())com.aetheria.Aetheria.LOGGER.info("[Aetheria] Talentos reparados para {}: removidos {}, {} ponto(s) devolvido(s).",p.getName().getString(),fixed.dropped(),fixed.refund());
        var set=new HashSet<>(fixed.nodes());
        var learned=c.nodes().stream().filter(t->set.contains(t.id())&&t.kind().equals("skill")).map(CharacterCatalog.Talent::skill).toList();
        SkillDataAttachment.set(p,d.withProgress(d.skillPoints()+fixed.refund(),learned,fixed.nodes()));
        var profile=get(p);var slots=new ArrayList<>(profile.slots());boolean changed=false;for(int i=0;i<slots.size();i++)if(!slots.get(i).isEmpty()&&!learned.contains(slots.get(i))){slots.set(i,"");changed=true;}
        if(changed)p.setAttached(PROFILE,new CharacterProfile(profile.vocation(),profile.lineage(),slots,profile.version()));
        refresh(p);sync(p);
    }
    public static void sync(ServerPlayerEntity p){net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p,new com.aetheria.network.CharacterSyncPayload(get(p).vocation(),get(p).lineage(),get(p).slots(),SkillDataAttachment.get(p).cooldowns()));}
    public static void init(){
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C().register(com.aetheria.network.AbilityFxPayload.ID,com.aetheria.network.AbilityFxPayload.CODEC);
        ServerPlayerEvents.JOIN.register(p->p.server.execute(()->{refresh(p);sync(p);}));ServerPlayerEvents.AFTER_RESPAWN.register(StatsService.RESPAWN_ATTRIBUTES_PHASE,(o,p,a)->{refresh(p);sync(p);});
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((h,s)->SUMMARY.remove(h.player.getUuid()));ClassCombat.init();
    }
    private CharacterService(){}
}
