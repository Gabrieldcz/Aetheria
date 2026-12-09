package com.aetheria.character;

import com.aetheria.Aetheria;
import com.aetheria.util.QaCounters;
import com.aetheria.util.Tactics;
import com.aetheria.wildlife.AetherCreatureEntity;
import com.aetheria.wildlife.CreatureCatalog;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Box;
import net.minecraft.world.GameMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * {@code /behaviourqa attacktest <which> <phases> [stop]}: whether a hostile creature really attacks a player. One
 * creature at a time is set on the player, who is in survival and is kept alive and in place by the test, and every
 * swing, hit, broken swing, lunge and cast is counted. {@code which} is {@code all} (every hostile and elite species)
 * or species ids joined with {@code +}; {@code phases} are joined the same way:
 * <ul>
 * <li>{@code still}: at night, the player stands still eight blocks away for twelve seconds. The first blow should
 * land within six.</li>
 * <li>{@code strafe}: at night, the player walks from side to side at four blocks a second for twenty-four seconds,
 * turning back after stretches of different lengths (a test that turns on a fixed beat can fall in step with a
 * creature's casts). Some blows should land and some should miss.</li>
 * <li>{@code sprint}: the same stretches at a sprint, five and a half blocks a second. Whether running gets clear.</li>
 * <li>{@code day}: at noon, the creature has been struck once by the player, who then stands four blocks away for
 * twelve seconds without striking again. It should still be fighting at the end.</li>
 * </ul>
 * Swimmers are met in the glass tank of the behaviour tests, the rest on the platform. Part of the isolated QA only.
 */
final class AttackTest {
    private static final int FLOOR=109,STILL=240,STRAFE=480,DAY=240;
    private static final double STEP=.2,SPRINT_STEP=.28;
    private static final Box ARENA=new Box(-40,FLOOR-8,-40,40,FLOOR+40,64);
    private record Result(String id,String phase,int firstSwing,int firstHit,int firstHurt,int swings,int hits,int cancels,int lunges,int casts,int pounces,int pounceHits,int hurts,int gaveUp,boolean engaged,double nearest){}
    private static Run run;

    private static final class Run {
        final UUID player;final List<String> ids,phases;final boolean stop;final List<Result> results=new ArrayList<>();
        int index,phase,t,dir=1,legs,firstSwing,firstHit,firstHurt,hurts,lateSwings;double x,nearest;AetherCreatureEntity mob;
        final Map<String,Integer> base=new LinkedHashMap<>();int casts;boolean pool;
        Run(UUID player,List<String> ids,List<String> phases,boolean stop){this.player=player;this.ids=ids;this.phases=phases;this.stop=stop;}
    }

    static LiteralArgumentBuilder<ServerCommandSource> command(){
        return CommandManager.literal("attacktest").then(CommandManager.argument("which",StringArgumentType.word()).then(CommandManager.argument("phases",StringArgumentType.word())
            .executes(c->start(c.getSource().getPlayerOrThrow(),StringArgumentType.getString(c,"which"),StringArgumentType.getString(c,"phases"),false))
            .then(CommandManager.literal("stop").executes(c->start(c.getSource().getPlayerOrThrow(),StringArgumentType.getString(c,"which"),StringArgumentType.getString(c,"phases"),true)))));
    }

    private static int start(ServerPlayerEntity p,String which,String phases,boolean stop){
        var ids=new ArrayList<String>();
        if(which.equals("all")){for(var s:CreatureCatalog.SPECS)if(s.hostile())ids.add(s.id());}
        else for(String id:which.split("\\+")){if(CreatureCatalog.BY_ID.containsKey(id))ids.add(id);else{Aetheria.LOGGER.error("[ElementalQA] FAIL attacktest: no species {}",id);return 0;}}
        run=new Run(p.getUuid(),List.copyOf(ids),List.of(phases.split("\\+")),stop);
        run.pool=ids.stream().anyMatch(id->CreatureCatalog.BY_ID.get(id).aquatic());
        if(run.pool)MobBehaviourQa.pool(p.getServerWorld(),"water");
        p.changeGameMode(GameMode.SURVIVAL);
        Aetheria.LOGGER.info("[ElementalQA] ATTACKSTART species={} phases={}",ids.size(),run.phases);
        return 1;
    }

    private static int gained(Run r,String key){return QaCounters.get(key)-r.base.getOrDefault(key,0);}
    private static void clear(ServerWorld w){
        for(var e:w.getEntitiesByClass(AetherCreatureEntity.class,ARENA,v->true))e.discard();
        for(var e:w.getEntitiesByClass(ProjectileEntity.class,ARENA,v->true))e.discard();
    }

    static void tick(MinecraftServer server){
        var r=run;if(r==null)return;
        var p=server.getPlayerManager().getPlayer(r.player);
        if(p==null){Aetheria.LOGGER.error("[ElementalQA] FAIL attacktest: the player went away");run=null;return;}
        var w=p.getServerWorld();String id=r.ids.get(r.index),phase=r.phases.get(r.phase);var spec=CreatureCatalog.BY_ID.get(id);
        boolean wet=spec.aquatic(),day=phase.equals("day"),sprint=phase.equals("sprint"),strafe=sprint||phase.equals("strafe");
        double py=wet?FLOOR+2:FLOOR+1,pz=wet?20.5:.5,span=wet?5:6;
        if(r.t==0){
            clear(w);w.setTimeOfDay(day?6000:18000);
            r.x=.5;r.dir=1;r.legs=0;r.firstSwing=r.firstHit=r.firstHurt=-1;r.hurts=0;r.lateSwings=0;r.nearest=Double.MAX_VALUE;
            var mob=CreatureCatalog.TYPES.get(id).create(w);
            if(mob==null){Aetheria.LOGGER.error("[ElementalQA] FAIL attacktest: {} could not be made",id);run=null;return;}
            double far=day?4:8;
            // In the tank it starts over the low wall, in plain sight of the player and clear of the two pillars.
            if(wet)mob.refreshPositionAndAngles(day?3.5:5.5,day?FLOOR+3:FLOOR+4,pz+(day?4:7),180,0);else mob.refreshPositionAndAngles(.5,spec.flying()?FLOOR+4:FLOOR+1,pz+far,180,0);
            mob.initialize(w,w.getLocalDifficulty(mob.getBlockPos()),SpawnReason.COMMAND,null);mob.setPersistent();mob.addCommandTag("elementalqa");mob.addCommandTag("attackqa");
            w.spawnEntity(mob);r.mob=mob;
            for(String key:List.of("melee_swing","melee_hit","melee_cancel","melee_lunge","disengage","memory_lost","pounce","pounce_hit"))r.base.put(key,QaCounters.get(key));
            r.casts=mob.spellsCast();
        }
        var mob=r.mob;
        // The player is whole and unhindered at the start of every tick; what the creature did to it last tick is read first.
        if(r.t>1&&p.getHealth()<p.getMaxHealth()){r.hurts++;if(r.firstHurt<0)r.firstHurt=r.t;}
        if(p.isDead()){Aetheria.LOGGER.error("[ElementalQA] FAIL attacktest: the player died to {}",id);run=null;return;}
        p.setHealth(p.getMaxHealth());p.getHungerManager().setFoodLevel(20);p.extinguish();p.setFrozenTicks(0);p.setAir(p.getMaxAir());
        p.clearStatusEffects();if(wet)p.addStatusEffect(new StatusEffectInstance(StatusEffects.WATER_BREATHING,200,0,false,false));
        if(strafe){
            // Each stretch ends somewhere else: the full width, then short of it by one of five different amounts.
            double far=span-new double[]{0,2.5,1,3.5,.5,2}[r.legs%6];
            r.x+=r.dir*(sprint?SPRINT_STEP:STEP);if(r.dir>0&&r.x>=far+.5){r.x=far+.5;r.dir=-1;r.legs++;}else if(r.dir<0&&r.x<=-far+.5){r.x=-far+.5;r.dir=1;r.legs++;}
        }
        double dx=mob.getX()-r.x,dz=mob.getZ()-pz,dy=mob.getBodyY(.5)-(py+p.getStandingEyeHeight());
        float yaw=(float)Math.toDegrees(Math.atan2(dz,dx))-90,pitch=(float)-Math.toDegrees(Math.atan2(dy,Math.max(.01,Math.hypot(dx,dz))));
        p.networkHandler.requestTeleport(r.x,py,pz,yaw,pitch);p.setVelocity(net.minecraft.util.math.Vec3d.ZERO);
        if(r.t==1){
            // By day it is the player who starts it, with one blow; by night the creature has seen the player.
            if(day)mob.damage(w.getDamageSources().playerAttack(p),1);
            mob.setTarget(p);
        }
        if(mob.isAlive())r.nearest=Math.min(r.nearest,Math.sqrt(mob.getBoundingBox().squaredMagnitude(p.getBoundingBox().getCenter())));
        if(r.firstSwing<0&&gained(r,"melee_swing")>0)r.firstSwing=r.t;
        if(r.firstHit<0&&gained(r,"melee_hit")>0)r.firstHit=r.t;
        int length=day?DAY:strafe?STRAFE:STILL;
        if(r.t==length-100)r.lateSwings=gained(r,"melee_swing")+mob.spellsCast()-r.casts;
        if(r.t<length){r.t++;return;}
        boolean engaged=mob.isAlive()&&mob.getTarget()==p;
        int late=gained(r,"melee_swing")+mob.spellsCast()-r.casts-r.lateSwings;
        var result=new Result(id,phase,r.firstSwing,r.firstHit,r.firstHurt,gained(r,"melee_swing"),gained(r,"melee_hit"),gained(r,"melee_cancel"),gained(r,"melee_lunge"),mob.spellsCast()-r.casts-gained(r,"pounce"),gained(r,"pounce"),gained(r,"pounce_hit"),r.hurts,
            gained(r,"disengage")+gained(r,"memory_lost"),engaged&&(!day||late>0),r.nearest);
        r.results.add(result);
        Aetheria.LOGGER.info("[ElementalQA] ATTACK {} role={} move={} phase={} firstSwing={} firstHit={} firstHurt={} swings={} hits={} cancels={} lunges={} casts={} pounces={} pounceHits={} hurts={} gaveUp={} engagedAtEnd={} nearest={} verdict={}",
            id,Tactics.role(spec.ability()),spec.movement(),phase,result.firstSwing,result.firstHit,result.firstHurt,result.swings,result.hits,result.cancels,result.lunges,result.casts,result.pounces,result.pounceHits,result.hurts,result.gaveUp,result.engaged,
            String.format(Locale.ROOT,"%.2f",result.nearest),verdict(result));
        if(!verdict(result).equals("PASS"))Aetheria.LOGGER.info("[ElementalQA] ATTACKSTATE {} {} {}",id,phase,mob.isAlive()?mob.qaState():"dead");
        r.t=0;clear(w);
        if(++r.phase<r.phases.size())return;
        r.phase=0;
        if(++r.index<r.ids.size())return;
        report(r);
        if(r.pool)MobBehaviourQa.pool(w,"off");
        w.setTimeOfDay(6000);p.changeGameMode(GameMode.CREATIVE);p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);
        run=null;Aetheria.LOGGER.info("[ElementalQA] ATTACKDONE");
        if(r.stop)server.stop(false);
    }

    /**
     * The goals of the Renascimento round. Standing prey is struck within six seconds (120 ticks) by a blow or by a
     * cast. Prey walking sideways is struck sometimes and missed sometimes: ALWAYS is five tries or more with every
     * one of them landing (a cast counts as landed once however long its fire burns). A creature engaged by day is still at it.
     */
    private static String verdict(Result x){
        return switch(x.phase()){
            case "still" -> x.firstHurt()>=0&&x.firstHurt()<=120?"PASS":x.firstHurt()>=0?"SLOW":"NEVER";
            case "strafe","sprint" -> {
                int tries=x.swings()+x.casts()+x.pounces(),landed=x.hits()+x.pounceHits()+Math.clamp(x.hurts()-x.hits()-x.pounceHits(),0,x.casts());
                yield x.hurts()==0?"NEVER":tries>=5&&landed>=tries&&x.cancels()==0?"ALWAYS":"PASS";
            }
            default -> x.engaged()?"PASS":"GAVEUP";
        };
    }
    private static void report(Run r){
        for(String phase:r.phases){
            int pass=0,n=0;var bad=new ArrayList<String>();
            for(var x:r.results)if(x.phase().equals(phase)){n++;String v=verdict(x);if(v.equals("PASS"))pass++;else bad.add(x.id()+"="+v);}
            Aetheria.LOGGER.info("[ElementalQA] ATTACKSUMMARY phase={} pass={}/{} failing={}",phase,pass,n,bad);
        }
    }
    private AttackTest(){}
}
