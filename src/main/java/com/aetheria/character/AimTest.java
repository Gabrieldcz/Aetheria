package com.aetheria.character;

import com.aetheria.Aetheria;
import com.aetheria.entity.EarthBoulderEntity;
import com.aetheria.resources.ResourceService;
import com.aetheria.skills.SkillDataAttachment;
import com.aetheria.skills.SkillService;
import com.aetheria.util.AbilityMath;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.HuskEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * {@code /elementalqa aimtest <ability> <modes> [stop]}: how often an aimed ability lands on what the player is aiming
 * at. One target at a time stands 6, 12, 18 and 22 blocks away, still or walking sideways at four blocks a second, and
 * the player's view is kept on the middle of its body from before the key press until the shot is over, the way a
 * player who is tracking a foe holds the mouse. Mode {@code free} is that and nothing more; mode {@code lock} is what
 * the lock-on camera does in third person (the view tipped twelve degrees down to see over the shoulder), with the
 * locked foe named to the server. Every shot is logged with the damage done and how near the rock came, then one line
 * per distance and a verdict against the goals of the Renascimento round. Part of the isolated QA commands only.
 */
final class AimTest {
    private static final int FLOOR=109,CAST=8;
    private static final float HEALTH=500;
    private static final double[] DISTANCES={6,12,18,22};
    private static final double STEP=.2,MIN=-9.5,MAX=10.5;
    private static final Box ARENA=new Box(-16,FLOOR-2,-10,16,FLOOR+24,36);
    private record Trial(double distance,boolean strafe,double x,int dir){}
    private record Result(Trial trial,float damage,double nearest){}
    private static final List<Trial> TRIALS=trials();
    private static Run run;

    private static final class Run {
        final UUID player;final CharacterCatalog.Ability ability;final List<String> modes;final boolean stop;
        final List<Result> results=new ArrayList<>();
        int mode,index,t,dir,gone,hitTick,limit;double x,nearest;boolean seen;Vec3d rock;HuskEntity target;
        Run(UUID player,CharacterCatalog.Ability ability,List<String> modes,boolean stop){this.player=player;this.ability=ability;this.modes=modes;this.stop=stop;}
    }

    /** Three standing targets and twelve walking ones for each distance; two of the twelve turn round during the windup. */
    private static List<Trial> trials(){
        var out=new ArrayList<Trial>();
        for(double d:DISTANCES){
            for(double x:new double[]{.5,-3.5,4.5})out.add(new Trial(d,false,x,0));
            for(double x:new double[]{-8,-6,-4,-2,0,8.5})out.add(new Trial(d,true,x,1));
            for(double x:new double[]{9,7,5,3,1,-7.5})out.add(new Trial(d,true,x,-1));
        }
        return List.copyOf(out);
    }

    static LiteralArgumentBuilder<ServerCommandSource> command(){
        return CommandManager.literal("aimtest").then(CommandManager.argument("ability",StringArgumentType.word()).then(CommandManager.argument("modes",StringArgumentType.word())
            .executes(c->start(c.getSource().getPlayerOrThrow(),StringArgumentType.getString(c,"ability"),StringArgumentType.getString(c,"modes"),false))
            .then(CommandManager.literal("stop").executes(c->start(c.getSource().getPlayerOrThrow(),StringArgumentType.getString(c,"ability"),StringArgumentType.getString(c,"modes"),true)))));
    }

    /** Abilities still to measure after this one (an "a.b.c" list: a word argument takes no comma), each cast by the class that owns it (F2: every bolt, not only the rock). */
    private static final Deque<String> QUEUE=new ArrayDeque<>();
    private static int start(ServerPlayerEntity p,String id,String modes,boolean stop){
        if(id.contains(".")){QUEUE.clear();QUEUE.addAll(List.of(id.split("\\.")));id=QUEUE.removeFirst();}
        var first=CharacterCatalog.ability(id);
        if(first!=null&&!SkillDataAttachment.get(p).isLearned(id))ClassTestCommands.become(p,CharacterCatalog.vocation(first.owner()));
        var ability=CharacterCatalog.ability(id);
        if(ability==null||!SkillDataAttachment.get(p).isLearned(id)){Aetheria.LOGGER.error("[ElementalQA] FAIL aimtest: {} is not an ability this character has",id);return 0;}
        run=new Run(p.getUuid(),ability,List.of(modes.split("\\+")),stop);
        Aetheria.LOGGER.info("[ElementalQA] AIMSTART {} modes={} trials={}",id,run.modes,TRIALS.size());
        return 1;
    }

    private static HuskEntity spawn(ServerWorld w){
        var mob=EntityType.HUSK.create(w);if(mob==null)return null;
        mob.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(HEALTH);mob.setHealth(HEALTH);
        mob.setAiDisabled(true);mob.setPersistent();mob.setSilent(true);mob.addCommandTag("classqa");mob.addCommandTag("aimqa");
        mob.refreshPositionAndAngles(.5,FLOOR+1,6.5,180,0);
        return w.spawnEntity(mob)?mob:null;
    }

    /** The cast as the client's packet makes it; in mode {@code lock} the foe under the lock goes with it. */
    private static SkillService.CastResult cast(ServerPlayerEntity p,Run r,long now){
        return ClassCombat.cast(p,r.ability,now,r.modes.get(r.mode).equals("lock")?r.target.getId():-1,true);
    }

    static void tick(MinecraftServer server){
        var r=run;if(r==null)return;
        var p=server.getPlayerManager().getPlayer(r.player);
        if(p==null||!p.isAlive()){Aetheria.LOGGER.error("[ElementalQA] FAIL aimtest: the player went away");run=null;return;}
        var w=p.getServerWorld();var trial=TRIALS.get(r.index);String mode=r.modes.get(r.mode);
        if(r.t==0){
            if(r.target==null||!r.target.isAlive())r.target=spawn(w);
            if(r.target==null){Aetheria.LOGGER.error("[ElementalQA] FAIL aimtest: no target could be made");run=null;return;}
            r.x=trial.x();r.dir=trial.dir();r.rock=null;r.seen=false;r.gone=0;r.hitTick=-1;r.nearest=Double.MAX_VALUE;
            r.limit=CAST+AbilityMath.windupTicks(r.ability.effect())+50;
            r.target.setHealth(HEALTH);r.target.clearStatusEffects();r.target.extinguish();r.target.timeUntilRegen=0;
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(r.ability.id(),0));
        }
        if(trial.strafe()){r.x+=r.dir*STEP;if(r.x>=MAX){r.x=MAX;r.dir=-1;}else if(r.x<=MIN){r.x=MIN;r.dir=1;}}
        r.target.setPosition(r.x,FLOOR+1,.5+trial.distance());r.target.setVelocity(Vec3d.ZERO);
        // The view stays on the middle of the body, the point the lock-on camera itself looks at.
        Vec3d aim=r.target.getPos().add(0,r.target.getHeight()*.55,0),to=aim.subtract(.5,FLOOR+1+p.getStandingEyeHeight(),.5);
        float yaw=(float)Math.toDegrees(Math.atan2(to.z,to.x))-90,pitch=(float)-Math.toDegrees(Math.atan2(to.y,Math.sqrt(to.x*to.x+to.z*to.z)))+(mode.equals("lock")?12:0);
        p.networkHandler.requestTeleport(.5,FLOOR+1,.5,yaw,pitch);
        if(r.t==CAST){
            var result=cast(p,r,w.getTime());
            if(result!=SkillService.CastResult.OK)Aetheria.LOGGER.error("[ElementalQA] FAIL aimtest: cast {} answered {}",r.ability.id(),result);
        }
        if(r.t>CAST){
            var rocks=w.getEntitiesByClass(EarthBoulderEntity.class,ARENA,e->!e.shard());
            if(!rocks.isEmpty()){
                var e=rocks.getFirst();r.seen=true;r.gone=0;r.rock=e.getPos().add(0,e.getHeight()/2,0);
                if(!e.isHeld())r.nearest=Math.min(r.nearest,Math.sqrt(r.target.getBoundingBox().squaredMagnitude(r.rock)));
            }else if(r.seen)r.gone++;
            if(r.hitTick<0&&r.target.getHealth()<HEALTH)r.hitTick=r.t;
        }
        boolean over=r.hitTick>=0&&r.t>=r.hitTick+4||r.seen&&r.gone>=4||r.t>=r.limit;
        if(!over){r.t++;return;}
        float damage=HEALTH-r.target.getHealth();r.results.add(new Result(trial,damage,r.nearest));
        Aetheria.LOGGER.info("[ElementalQA] AIM {} mode={} distance={} motion={} startX={} hit={} damage={} nearest={} rockEnd={}",r.ability.id(),mode,(int)trial.distance(),
            trial.strafe()?trial.dir()>0?"right":"left":"still",trial.x(),damage>0,String.format(Locale.ROOT,"%.1f",damage),
            r.nearest==Double.MAX_VALUE?"-":String.format(Locale.ROOT,"%.2f",r.nearest),r.rock==null?"-":String.format(Locale.ROOT,"(%.1f,%.1f,%.1f)",r.rock.x,r.rock.y,r.rock.z));
        r.t=0;
        if(++r.index<TRIALS.size())return;
        report(r,mode);r.index=0;r.results.clear();
        if(++r.mode<r.modes.size())return;
        r.target.discard();run=null;
        Aetheria.LOGGER.info("[ElementalQA] AIMDONE {}",r.ability.id());
        if(!QUEUE.isEmpty()){start(p,QUEUE.removeFirst(),String.join("+",r.modes),r.stop);if(run!=null)return;}
        Aetheria.LOGGER.info("[ElementalQA] AIMALLDONE");
        if(r.stop)server.stop(false);
    }

    private static void report(Run r,String mode){
        float full=0;for(var x:r.results)full=Math.max(full,x.damage());
        int stillWorst=100,strafe12=0;
        for(double d:DISTANCES)for(boolean strafe:new boolean[]{false,true}){
            int n=0,hits=0,direct=0;
            for(var x:r.results)if(x.trial().distance()==d&&x.trial().strafe()==strafe){n++;if(x.damage()>0)hits++;if(full>0&&x.damage()>=full*.6F)direct++;}
            int percent=n==0?0:Math.round(hits*100F/n);
            if(!strafe)stillWorst=Math.min(stillWorst,percent);else if(d==12)strafe12=percent;
            Aetheria.LOGGER.info("[ElementalQA] AIMSUMMARY {} mode={} distance={} motion={} hits={}/{} percent={} direct={}",r.ability.id(),mode,(int)d,strafe?"walking":"still",hits,n,percent,direct);
        }
        Aetheria.LOGGER.info("[ElementalQA] AIMRESULT {} mode={} stillWorst={} walking12={} goal=still>=95,walking12>=75 verdict={}",r.ability.id(),mode,stillWorst,strafe12,stillWorst>=95&&strafe12>=75?"MEETS":"BELOW");
    }
    private AimTest(){}
}
