package com.aetheria.character;

import com.aetheria.Aetheria;
import com.aetheria.entity.CitizenEntity;
import com.aetheria.entity.ModEntities;
import com.aetheria.entity.RootStalkerEntity;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * {@code /behaviourqa delayblow [stop]}: whether the blows that land after their swing (F3) really give a foe the time
 * to get away. The Root Stalker bites {@link RootStalkerEntity#BITE_WINDUP} ticks after it draws back; a city guard and
 * an Atlantean guard land their blade {@link com.aetheria.util.GuardTactics#BLOW_DELAY} ticks after the arm starts.
 * Each is set on a zombie that cannot move or act (a dummy with plenty of health), on the arena platform, twice:
 * <ul>
 * <li>{@code stand}: the dummy stays put. Every swing should land, and the ticks from swing to hurt are logged.</li>
 * <li>{@code step}: from the tick a swing starts the dummy walks straight back at a player's walking pace (4.3 blocks a
 * second) for twenty ticks, the attacker free to follow; then it is set back beside the attacker. Most swings should
 * miss: one begun with the foe already pressed against the attacker may still land.</li>
 * </ul>
 * A swing is the bite starting for the stalker and the arm starting for a guard. Part of the isolated QA only.
 */
final class DelayedBlowTest {
    private static final int FLOOR=109,LENGTH=300,BACK=20;private static final double WALK=.2158;
    private static final List<String> SUBJECTS=List.of("stalker","city_guard","atlantean_guard");
    private static final List<String> PHASES=List.of("stand","step");
    private static final Box ARENA=new Box(-20,FLOOR-4,-20,20,FLOOR+12,20);
    private static Run run;

    private static final class Run {
        final boolean stop;int index,phase,t,swings,hits,stepped=-1,lastHurt,guardSwings;double dirX,dirZ;boolean wasSwinging;LivingEntity dummy;MobEntity subject;
        final List<Integer> delays=new ArrayList<>();final List<String> gaps=new ArrayList<>();double swingGap;final List<String> report=new ArrayList<>();int pendingSwing=-1;
        Run(boolean stop){this.stop=stop;}
    }

    static LiteralArgumentBuilder<ServerCommandSource> command(){
        return CommandManager.literal("delayblow").executes(c->start(false)).then(CommandManager.literal("stop").executes(c->start(true)));
    }
    private static int start(boolean stop){run=new Run(stop);Aetheria.LOGGER.info("[ElementalQA] DELAYSTART subjects={} phases={}",SUBJECTS,PHASES);return 1;}

    private static void clear(ServerWorld w){for(var e:w.getEntitiesByClass(MobEntity.class,ARENA,e->e.getCommandTags().contains("delayqa")))e.discard();}
    private static MobEntity make(ServerWorld w,String id){
        return switch(id){
            case "stalker"->ModEntities.ROOT_STALKER.create(w);
            case "city_guard"->{var g=ModEntities.CITIZEN.create(w);if(g!=null){g.setup(0,"qa",BlockPos.ofFloored(.5,FLOOR+1,.5));g.setSlot(0);}yield g;}
            default->{var a=com.aetheria.atlantis.Atlantis.ATLANTEAN.create(w);if(a!=null)a.qaGuard();yield a;}
        };
    }
    /** The stalker's bite is on its own tracker; a guard's swing is counted where its blow is set (the arm itself is moved for other reasons too). */
    private static boolean swinging(MobEntity m,Run r){
        if(m instanceof RootStalkerEntity s)return s.biteTicks(0)>0;
        int n=com.aetheria.util.QaCounters.get("guard_swing");boolean fresh=n>r.guardSwings;r.guardSwings=n;return fresh;
    }

    /** Horizontal space between two boxes (0 when they overlap). */
    private static double gap(LivingEntity a,LivingEntity b){
        var x=a.getBoundingBox();var y=b.getBoundingBox();
        return com.aetheria.util.GuardTactics.gap(x.minX,x.minZ,x.maxX,x.maxZ,y.minX,y.minZ,y.maxX,y.maxZ);
    }
    static void tick(MinecraftServer server){
        var r=run;if(r==null)return;
        ServerWorld w=server.getOverworld();String id=SUBJECTS.get(r.index),phase=PHASES.get(r.phase);boolean step=phase.equals("step");
        if(r.t==0){
            clear(w);w.setTimeOfDay(18000);
            r.swings=r.hits=0;r.delays.clear();r.gaps.clear();r.stepped=-1;r.pendingSwing=-1;r.wasSwinging=false;
            ZombieEntity dummy=EntityType.ZOMBIE.create(w);MobEntity subject=make(w,id);
            if(dummy==null||subject==null){Aetheria.LOGGER.error("[ElementalQA] FAIL delayblow: {} could not be made",id);run=null;return;}
            dummy.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(1000);dummy.setHealth(1000);
            dummy.setAiDisabled(true);dummy.setSilent(true);dummy.setPersistent();dummy.addCommandTag("delayqa");
            dummy.refreshPositionAndAngles(.5,FLOOR+1,.5,0,0);w.spawnEntity(dummy);
            subject.refreshPositionAndAngles(.5,FLOOR+1,2.2,180,0);
            subject.initialize(w,w.getLocalDifficulty(subject.getBlockPos()),SpawnReason.COMMAND,null);
            subject.setPersistent();subject.addCommandTag("delayqa");w.spawnEntity(subject);
            r.dummy=dummy;r.subject=subject;r.lastHurt=0;
        }
        var dummy=r.dummy;var subject=r.subject;
        if(!subject.isAlive()||!dummy.isAlive()){Aetheria.LOGGER.error("[ElementalQA] FAIL delayblow: {} or its dummy died",id);run=null;return;}
        subject.setTarget(dummy);subject.setHealth(subject.getMaxHealth());
        // The dummy's place: beside the attacker, except for the twenty ticks after a step back.
        boolean back=r.stepped>=0&&r.t-r.stepped<BACK;
        if(back)dummy.refreshPositionAndAngles(dummy.getX()+r.dirX*WALK,FLOOR+1,dummy.getZ()+r.dirZ*WALK,0,0);
        else{
            if(r.stepped>=0){r.stepped=-1;}
            double dx=dummy.getX()-subject.getX(),dz=dummy.getZ()-subject.getZ(),d=Math.max(.01,Math.hypot(dx,dz));
            if(d>1.6||r.t<=1)dummy.refreshPositionAndAngles(subject.getX()+dx/d*1.2,FLOOR+1,subject.getZ()+dz/d*1.2,0,0);
        }
        dummy.setVelocity(net.minecraft.util.math.Vec3d.ZERO);
        if(r.t==60||r.t==200)Aetheria.LOGGER.info("[ElementalQA] DELAYSTATE {} {} t={} target={} dist={} inRange={} navIdle={} swinging={} extra={}",id,phase,r.t,
            subject.getTarget()==null?"none":subject.getTarget().getType().getUntranslatedName(),String.format(java.util.Locale.ROOT,"%.2f",subject.distanceTo(dummy)),
            subject.isInAttackRange(dummy),subject.getNavigation().isIdle(),subject.handSwinging,
            subject instanceof CitizenEntity c?"guard="+c.guard()+" archer="+c.archer()+" sentinel="+c.sentinel()+" talking="+c.talking()+" retreating="+c.retreating()
            :subject instanceof com.aetheria.atlantis.AtlanteanEntity a?"guard="+a.guard():"-");
        // Hurt this tick (read before the swing, so a swing and its own hit are never the same tick).
        boolean hurt=dummy.hurtTime>0&&dummy.hurtTime>r.lastHurt;r.lastHurt=dummy.hurtTime;
        if(hurt){
            if(r.pendingSwing>=0){r.hits++;r.delays.add(r.t-r.pendingSwing);if(r.gaps.size()<8)r.gaps.add(String.format(java.util.Locale.ROOT,"%.2f>%.2f*",r.swingGap,gap(subject,dummy)));r.pendingSwing=-1;}
            dummy.setHealth(dummy.getMaxHealth());
        }
        boolean swing=swinging(subject,r);
        if(swing&&!r.wasSwinging&&r.t>1){
            r.swings++;r.pendingSwing=r.t;r.swingGap=gap(subject,dummy);
            if(step){
                double dx=dummy.getX()-subject.getX(),dz=dummy.getZ()-subject.getZ(),d=Math.max(.01,Math.hypot(dx,dz));
                r.dirX=dx/d;r.dirZ=dz/d;r.stepped=r.t;
            }
        }
        r.wasSwinging=swing&&subject instanceof RootStalkerEntity;
        // The gap between the two boxes when the swing started and when its blow was due (logged for the step phase).
        int due=subject instanceof RootStalkerEntity?RootStalkerEntity.BITE_WINDUP-1:com.aetheria.util.GuardTactics.BLOW_DELAY;
        if(r.pendingSwing>=0&&r.t-r.pendingSwing==due&&r.gaps.size()<8)r.gaps.add(String.format(java.util.Locale.ROOT,"%.2f>%.2f",r.swingGap,gap(subject,dummy)));
        if(r.pendingSwing>=0&&r.t-r.pendingSwing>15)r.pendingSwing=-1;
        if(r.t<LENGTH){r.t++;return;}
        // Stepping away: most swings must miss (one started with the foe already in its face can still land).
        String verdict=step?(r.swings>=3&&r.hits*2<r.swings?"PASS":r.swings<3?"FEW":"HIT"):(r.swings>=3&&r.hits==r.swings?"PASS":r.swings<3?"FEW":"MISSED");
        String line=String.format(java.util.Locale.ROOT,"DELAY %s phase=%s swings=%d hits=%d delays=%s gaps=%s verdict=%s",id,phase,r.swings,r.hits,r.delays,r.gaps,verdict);
        Aetheria.LOGGER.info("[ElementalQA] {}",line);r.report.add(line);
        r.t=0;clear(w);
        if(++r.phase<PHASES.size())return;
        r.phase=0;
        if(++r.index<SUBJECTS.size())return;
        long pass=r.report.stream().filter(s->s.endsWith("verdict=PASS")).count();
        Aetheria.LOGGER.info("[ElementalQA] DELAYSUMMARY pass={}/{}",pass,r.report.size());
        run=null;Aetheria.LOGGER.info("[ElementalQA] DELAYDONE");
        if(r.stop)server.stop(false);
    }
    private DelayedBlowTest(){}
}
