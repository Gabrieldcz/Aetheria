package com.aetheria.character;

import com.aetheria.Aetheria;
import com.aetheria.resources.PlayerResources;
import com.aetheria.resources.ResourceService;
import com.aetheria.resources.ResourcesAttachment;
import com.aetheria.skills.SkillDataAttachment;
import com.aetheria.skills.SkillService;
import com.aetheria.util.QaCounters;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.HuskEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;
import java.util.List;
import java.util.UUID;

/**
 * {@code /elementalqa leapchain [stop]}: a leap cast in the air of another leap (F2). The lancer's Mergulho Celeste and
 * Salto do Dragão both end in a landing blow; cast the second while the first is still in the air and it used to take
 * the first's landing for itself, so one paid leap landed nothing. Three rounds each of the dive alone, the dragon leap
 * alone, and the dive with the dragon leap cast thirteen ticks later in the air; each round counts the landing blows
 * ({@code leap_slam}) and what the dummy lost. The chain passes when every one of its rounds lands two blows.
 *
 * <p>On the arena of {@code /elementalqa arena}, like the bench. Part of the isolated QA commands only.</p>
 */
final class LeapChainTest {
    private static final int FLOOR=109,ROUNDS=3,SECOND=13,LIMIT=120; // 13: just past the 12 ticks every cast waits after another, the dive still in the air
    private static final float HEALTH=1000;
    private static final double REACH=3;
    private static final List<String> CASES=List.of("dive","slam","chain");
    private static Run run;
    private static final class Run {
        final UUID player;final boolean stop;int index,t,slams0,chainPass;float dealt;HuskEntity dummy;
        final float[] damage=new float[CASES.size()];
        Run(UUID player,boolean stop){this.player=player;this.stop=stop;}
        String kind(){return CASES.get(index/ROUNDS);}
    }

    static LiteralArgumentBuilder<ServerCommandSource> command(){
        return CommandManager.literal("leapchain").executes(c->start(c.getSource().getPlayerOrThrow(),false))
            .then(CommandManager.literal("stop").executes(c->start(c.getSource().getPlayerOrThrow(),true)));
    }
    static void init(){
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim,source,base,taken,blocked)->{var r=run;if(r!=null&&victim==r.dummy&&taken>0)r.dealt+=taken;});
    }
    private static int start(ServerPlayerEntity p,boolean stop){
        ClassTestCommands.become(p,CharacterCatalog.vocation("lancer"));
        run=new Run(p.getUuid(),stop);Aetheria.LOGGER.info("[ClassQA] LEAPCHAINSTART rounds={} secondAfter={}",ROUNDS,SECOND);return 1;
    }
    private static void ready(ServerPlayerEntity p,long now){
        var d=SkillDataAttachment.get(p);for(var id:List.of("lancer_0_0","lancer_0_1"))d=d.withCooldown(id,now);SkillDataAttachment.set(p,d);
        ResourcesAttachment.set(p,new PlayerResources(ResourceService.maxVigor(p),ResourceService.maxMana(p),now));
    }
    private static SkillService.CastResult cast(ServerPlayerEntity p,String id,long now,Run r){
        var a=CharacterCatalog.ability(id);var result=ClassCombat.cast(p,a,now,r.dummy.getId(),true);
        Aetheria.LOGGER.info("[ClassQA] LEAPCAST round={} kind={} t={} skill={} result={} air={}",r.index,r.kind(),r.t,id,result,!p.isOnGround());return result;
    }
    static void tick(MinecraftServer server){
        var r=run;if(r==null)return;
        var p=server.getPlayerManager().getPlayer(r.player);
        if(p==null||!p.isAlive()){Aetheria.LOGGER.error("[ClassQA] FAIL leapchain: the player went away");finish(server,r);return;}
        var w=p.getServerWorld();long now=w.getTime();
        if(r.t==0){
            ClassCombat.cancelActions(p);ready(p,now);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,10);p.setVelocity(Vec3d.ZERO);
            if(r.dummy!=null)r.dummy.discard();
            var mob=EntityType.HUSK.create(w);
            mob.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(HEALTH);mob.setHealth(HEALTH);
            mob.getAttributeInstance(EntityAttributes.GENERIC_ARMOR).setBaseValue(0);
            mob.setAiDisabled(true);mob.setPersistent();mob.setSilent(true);mob.addCommandTag("classqa");
            mob.refreshPositionAndAngles(.5,FLOOR+1,.5+REACH,180,0);w.spawnEntity(mob);r.dummy=mob;
            r.dealt=0;r.slams0=QaCounters.get("leap_slam");
        }
        r.dummy.setPosition(.5,FLOOR+1,.5+REACH);r.dummy.setVelocity(Vec3d.ZERO);
        String kind=r.kind();
        if(r.t==4)cast(p,kind.equals("slam")?"lancer_0_0":"lancer_0_1",now,r);
        if(r.t==4+SECOND&&kind.equals("chain"))cast(p,"lancer_0_0",now,r);
        if(++r.t<20||ClassAbilities.leaping(p.getUuid())&&r.t<LIMIT)return;
        int slams=QaCounters.get("leap_slam")-r.slams0;r.damage[r.index/ROUNDS]+=r.dealt;
        boolean pass=!kind.equals("chain")||slams==2;if(kind.equals("chain")&&pass)r.chainPass++;
        Aetheria.LOGGER.info("[ClassQA] LEAPCHAIN round={} kind={} slams={} damage={} ticks={} verdict={}",r.index,kind,slams,String.format(java.util.Locale.ROOT,"%.1f",r.dealt),r.t,pass?"PASS":"FAIL");
        r.t=0;
        if(++r.index<CASES.size()*ROUNDS)return;
        Aetheria.LOGGER.info("[ClassQA] LEAPCHAINSUMMARY diveDamage={} slamDamage={} chainDamage={} chainPass={}/{} verdict={}",
            String.format(java.util.Locale.ROOT,"%.1f",r.damage[0]/ROUNDS),String.format(java.util.Locale.ROOT,"%.1f",r.damage[1]/ROUNDS),String.format(java.util.Locale.ROOT,"%.1f",r.damage[2]/ROUNDS),
            r.chainPass,ROUNDS,r.chainPass==ROUNDS?"PASS":"FAIL");
        finish(server,r);
    }
    private static void finish(MinecraftServer server,Run r){
        if(r.dummy!=null)r.dummy.discard();run=null;Aetheria.LOGGER.info("[ClassQA] LEAPCHAINDONE");
        if(r.stop)server.stop(false);
    }
    private LeapChainTest(){}
}
