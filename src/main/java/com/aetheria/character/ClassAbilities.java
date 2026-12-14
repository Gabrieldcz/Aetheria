package com.aetheria.character;

import com.aetheria.resources.*;
import com.aetheria.skills.*;
import com.aetheria.util.AbilityMath;
import com.aetheria.util.ComboRules;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.*;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.*;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import java.util.*;
import java.util.function.Consumer;

/**
 * Habilidades das classes mais novas (Tempestário, Menestrel, Cronomante, Alquimista, Lanceiro Celeste) e as linhas do tempo
 * de que precisam: golpes atrasados, campos que pulsam ou seguem quem conjura, saltos que esmagam ao pousar, o passado
 * recente do cronomante e os lançamentos com desconto do catalisador. Tudo é limitado e descartado ao desconectar.
 */
final class ClassAbilities {
    /** A blow put off for later; {@code fizzle}, when there is one, is what is seen and heard if it is dropped (its caster dead, gone or elsewhere). */
    private record Task(UUID player,long due,RegistryKey<World> world,Consumer<ServerPlayerEntity> run,Runnable fizzle){}
    private record Field(UUID player,CharacterCatalog.Ability skill,Vec3d center,boolean follow,long start,int duration,int interval,double radius,RegistryKey<World> world){}
    /** A leap in the air; {@code prior} is a leap still in the air when this one was cast, which lands with it (F2). */
    private record Leap(UUID player,CharacterCatalog.Ability skill,long start,double peak,double radius,RegistryKey<World> world,Leap prior){
        Leap rise(double y){return new Leap(player,skill,start,y,radius,world,prior==null?null:prior.rise(Math.max(y,prior.peak)));}
    }
    /** A new leap keeps the one already in the air: each paid leap lands its own blow (the second used to take the first's). */
    private static void leap(ServerPlayerEntity p,CharacterCatalog.Ability a,long now,double radius){
        LEAPS.put(p.getUuid(),new Leap(p.getUuid(),a,now,p.getY(),radius,p.getServerWorld().getRegistryKey(),LEAPS.get(p.getUuid())));}
    private record Snapshot(Vec3d pos,float health,RegistryKey<World> world){}
    /** A mark that bursts later; fx is the sigil drawn on its bearer, taken back if the mark is dropped. */
    private record Delayed(UUID owner,CharacterCatalog.Ability skill,long due,float taken,RegistryKey<World> world,int fx){}
    /** Marks whose caster died, left or changed class: fizzled out on their bearers at the next tick (F2). */
    private static final Map<UUID,Delayed> ORPHANED=new HashMap<>();
    private record Catalyst(int charges,long until){}
    private record Last(CharacterCatalog.Ability skill,long tick){}
    private static final List<Task> TASKS=new ArrayList<>();
    private static final List<Field> FIELDS=new ArrayList<>();
    /** Fields that pulse the moment they appear, not one interval later. */
    private static final Set<String> EAGER=Set.of("anthem","ballad","staticfield","stasis","lullaby","cyclone","firepool","acidflask","frostflask");
    private static final Map<UUID,Leap> LEAPS=new HashMap<>();
    private static final Map<UUID,ArrayDeque<Snapshot>> HISTORY=new HashMap<>();
    private static final Map<UUID,Delayed> DELAYED=new HashMap<>();
    private static final Map<UUID,Catalyst> CATALYST=new HashMap<>();
    private static final Map<UUID,Last> LAST=new HashMap<>();
    /** The one before the last, so that a cast that came to nothing hands the echo back to the one that worked. */
    private static final Map<UUID,Last> BEFORE_LAST=new HashMap<>();
    /** Campos e bombas checam a linha de visão a partir do próprio centro, não de quem conjura. */
    static boolean unseenAllowed(CharacterCatalog.Ability a){return AbilityMath.augment(a.effect())==AbilityMath.Augment.ZONE||Set.of("paradox","delayedblast","jumpslam","skydive","whirl","cyclone","stormdash","echonote","chain").contains(a.effect())||ElementalAbilities.UNSEEN.contains(a.effect())
        // A shot or a flask that flew there itself stops on walls on the way: what it reaches, it hits.
        ||AbilityMath.isProjectile(a.effect())||AbilityMath.isFlask(a.effect());}
    static int catalystCharges(ServerPlayerEntity p){var c=CATALYST.get(p.getUuid());return c==null?0:c.charges();}
    static boolean catalystReady(ServerPlayerEntity p,CharacterCatalog.Ability a,long now){var c=CATALYST.get(p.getUuid());return c!=null&&c.until()>now&&c.charges()>0&&!a.effect().equals("catalyst");}
    static void consumeCatalyst(ServerPlayerEntity p){consumeCatalyst(p,null,0);}
    /** F2: the charge a cast took, kept so that a cast that fails or has no effect gives it back. */
    private record SpentCharge(String skill,long at,long until){}
    private static final Map<UUID,SpentCharge> SPENT=new HashMap<>();
    static void consumeCatalyst(ServerPlayerEntity p,CharacterCatalog.Ability a,long now){var c=CATALYST.get(p.getUuid());if(c==null)return;if(c.charges()<=1)CATALYST.remove(p.getUuid());else CATALYST.put(p.getUuid(),new Catalyst(c.charges()-1,c.until()));
        if(a!=null)SPENT.put(p.getUuid(),new SpentCharge(a.id(),now,c.until()));}
    /** A cast that came to nothing returns the Catalyst charge it took (if the catalyst has not run out meanwhile). */
    static void returnCatalyst(ServerPlayerEntity p,CharacterCatalog.Ability a){
        var s=SPENT.get(p.getUuid());long now=p.getServerWorld().getTime();if(s==null||!s.skill().equals(a.id())||now-s.at()>60)return;SPENT.remove(p.getUuid());
        if(now>=s.until())return;var c=CATALYST.get(p.getUuid());CATALYST.put(p.getUuid(),new Catalyst(c==null?1:c.charges()+1,s.until()));com.aetheria.util.QaCounters.bump("catalyst_returned");
    }
    static void remember(ServerPlayerEntity p,CharacterCatalog.Ability a,long now){if(a.effect().equals("recast"))return;var old=LAST.put(p.getUuid(),new Last(a,now));if(old!=null)BEFORE_LAST.put(p.getUuid(),old);
        // F2: the Instant's Echo shows what it would repeat and for how long (its 10 s window), when the chronomancer has learned it.
        if(a.owner().equals("chronomancer")&&SkillDataAttachment.get(p).isLearned("chronomancer_2_1")){
            p.sendMessage(net.minecraft.text.Text.translatable("message.aetheria.ability.echo_window",net.minecraft.text.Text.translatable("ability.aetheria."+a.id()+".name"),10),true);com.aetheria.util.QaCounters.bump("echo_window");}}
    /** F2: a cast that failed (refunded, no target, refused) is not the one the Temporal Echo repeats. */
    static void forgetFailed(ServerPlayerEntity p,CharacterCatalog.Ability a){
        returnCatalyst(p,a);
        var last=LAST.get(p.getUuid());if(last==null||!last.skill().id().equals(a.id()))return;
        var before=BEFORE_LAST.remove(p.getUuid());if(before!=null)LAST.put(p.getUuid(),before);else LAST.remove(p.getUuid());
    }
    private static void later(ServerPlayerEntity p,int ticks,Consumer<ServerPlayerEntity> run){TASKS.add(new Task(p.getUuid(),p.getServerWorld().getTime()+ticks,p.getWorld().getRegistryKey(),run,null));}
    /** A blast announced on the ground that will not go off when its caster dies or leaves: the warning is taken back and the charge fizzles out where it lay, in smoke, never in silence (F2). */
    private static void later(ServerPlayerEntity p,int ticks,Consumer<ServerPlayerEntity> run,int fx,Vec3d at,double radius,int color){
        var w=p.getServerWorld();
        TASKS.add(new Task(p.getUuid(),w.getTime()+ticks,p.getWorld().getRegistryKey(),run,()->{
            AbilityFx.end(w,fx,at.add(0,.5,0),Math.min(radius,1.5),color);w.spawnParticles(net.minecraft.particle.ParticleTypes.LARGE_SMOKE,at.x,at.y+.4,at.z,18,radius*.3,.2,radius*.3,.02);
            if(com.aetheria.registry.ModSounds.qaListener!=null)com.aetheria.registry.ModSounds.qaListener.accept("delayed_fizzle",at);
            w.playSound(null,at.x,at.y,at.z,net.minecraft.sound.SoundEvents.BLOCK_FIRE_EXTINGUISH,SoundCategory.PLAYERS,.7F,.8F);
        }));
    }
    private static void drop(Task t){if(t.fizzle()!=null)t.fizzle().run();}
    /** "Rastro de Choque": habilidades de movimento terminam com uma onda de choque onde o jogador pousa. */
    /** F2: a step through space is heard where it ends, not only where it began (the storm dash, the rewind, the paradox's return). */
    /** A step that did not happen (refused by a dungeon, nowhere to go back to): said, and half its cost back, as an empty aim is (F2). */
    static void denied(ServerPlayerEntity p,CharacterCatalog.Ability a,String message){ElementalAbilities.refundHalf(p,a,message);com.aetheria.util.QaCounters.bump("denied_refund");}
    /** The sound of setting off, played only when the step is taken. */
    static void departed(net.minecraft.server.world.ServerWorld w,Vec3d from,String effect){com.aetheria.registry.ModSounds.play(w,from,com.aetheria.registry.ModSounds.blow(effect),SoundCategory.PLAYERS,.85F,1);}
    /** QA: forgets where the player has been, as for someone who has only just become a Chronomancer. */
    static void forgetPast(UUID id){HISTORY.remove(id);}
    static void landed(net.minecraft.server.world.ServerWorld w,Vec3d at,String sound,float pitch){com.aetheria.registry.ModSounds.play(w,at.add(0,1,0),sound,SoundCategory.PLAYERS,.8F,pitch);}
    static void arrive(ServerPlayerEntity p,CharacterCatalog.Ability a,int after){
        if(!ClassCombat.augmented(p,a,AbilityMath.Augment.MOBILITY))return;
        later(p,after,q->shock(q,a));
    }
    /**
     * F2: for a leap, the shock waits for the landing itself: from `after` ticks on it goes off on the first tick the player
     * stands on the ground (or in water), and at the latest `after+120` ticks (a slow glide), wherever they are.
     */
    static void arriveOnLanding(ServerPlayerEntity p,CharacterCatalog.Ability a,int after){
        if(!ClassCombat.augmented(p,a,AbilityMath.Augment.MOBILITY))return;
        later(p,after,q->awaitLanding(q,a,120));
    }
    /** F2: the harpoon's line reels its catch in over the next ticks, so ground friction cannot leave it short; it stops 2.2 blocks away or after `left` ticks. */
    static void reel(ServerPlayerEntity p,LivingEntity t,int left){
        if(left<=0||!t.isAlive()||t.getWorld()!=p.getWorld())return;
        Vec3d to=p.getPos().subtract(t.getPos());double d=to.horizontalLength();
        if(d<2.2){t.setVelocity(t.getVelocity().multiply(.3,1,.3));t.velocityModified=true;com.aetheria.util.QaCounters.bump("reel_done");return;}
        Vec3d pull=new Vec3d(to.x,0,to.z).normalize().multiply(Math.min(.9,.2+d*.08));
        t.setVelocity(pull.x,Math.max(t.getVelocity().y,t.isOnGround()?.12:t.getVelocity().y),pull.z);t.velocityModified=true;
        if(t.isOnGround()||t.horizontalCollision)t.setVelocity(t.getVelocity().add(0,t.horizontalCollision?.42:0,0));
        later(p,1,q->reel(q,t,left-1));
    }
    private static void awaitLanding(ServerPlayerEntity q,CharacterCatalog.Ability a,int left){
        if(left<=0||q.isOnGround()||q.isTouchingWater()){com.aetheria.util.QaCounters.bump(q.isOnGround()?"shock_landed":"shock_airborne");shock(q,a);}else later(q,1,qq->awaitLanding(qq,a,left-1));
    }
    private static void shock(ServerPlayerEntity q,CharacterCatalog.Ability a){
        {var w=q.getServerWorld();for(var e:ClassCombat.around(q,q.getPos().add(0,.5,0),2.5))ClassCombat.hit(q,e,a,AbilityMath.MOBILITY_SHOCK_POWER);q.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED,60,0));AbilityFx.ring(w,q.getPos().add(0,.05,0),2.5,ClassCombat.color(a),12);}
    }
    private static int col(CharacterCatalog.Ability a){return ClassCombat.color(a);}
    private static Vec3d flat(Vec3d dir){var h=new Vec3d(dir.x,0,dir.z);return h.lengthSquared()<1e-6?new Vec3d(0,0,1):h.normalize();}
    private static Vec3d snap(ServerPlayerEntity p,Vec3d point){var w=p.getServerWorld();var floor=w.raycast(new RaycastContext(point.add(0,2,0),point.add(0,-8,0),RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,p));return floor.getType()==net.minecraft.util.hit.HitResult.Type.MISS?point:floor.getPos().add(0,.1,0);}
    private static double toSegment(Vec3d point,Vec3d a,Vec3d b){Vec3d ab=b.subtract(a);double t=ab.lengthSquared()<1e-6?0:Math.clamp(point.subtract(a).dotProduct(ab)/ab.lengthSquared(),0,1);return point.distanceTo(a.add(ab.multiply(t)));}
    private static void push(LivingEntity e,Vec3d from,double strength,double up){if(ClassCombat.boss(e))return;Vec3d d=e.getPos().subtract(from);d=new Vec3d(d.x,0,d.z);d=d.lengthSquared()<1e-4?new Vec3d(0,0,0):d.normalize();e.setVelocity(e.getVelocity().add(d.multiply(strength)).add(0,up,0));e.velocityModified=true;}
    private static void field(ServerPlayerEntity p,CharacterCatalog.Ability a,Vec3d center,boolean follow,int duration,int interval,double radius){
        if(AbilityMath.augment(a.effect())==AbilityMath.Augment.ZONE&&ClassCombat.augmented(p,a,AbilityMath.Augment.ZONE))duration+=interval;
        FIELDS.add(new Field(p.getUuid(),a,center,follow,p.getServerWorld().getTime(),duration,interval,radius,p.getWorld().getRegistryKey()));
        // Poças que ficam onde foram arremessadas são algo de que uma criatura com algum juízo sai andando.
        if(!follow&&HAZARDS.contains(a.effect()))com.aetheria.util.HazardZones.add(p.getServerWorld(),center,radius,duration,p.getUuid(),false);
    }
    private static final Set<String> HAZARDS=Set.of("tempest","firepool","acidflask","frostflask");
    /** Um golpe anunciado: os espertos (e uma criatura em cada três) saem do círculo antes que ele caia. */
    static void warn(ServerPlayerEntity p,Vec3d center,double radius,int ticks){com.aetheria.util.HazardZones.add(p.getServerWorld(),center,radius,ticks,p.getUuid(),true);}
    private static void strike(ServerPlayerEntity p,CharacterCatalog.Ability a,Vec3d center,double radius,float scale){
        var w=p.getServerWorld();AbilityFx.pillar(w,center,Math.max(.5,radius*.45),col(a),1,9);AbilityFx.burst(w,center.add(0,.6,0),radius,col(a));AbilityFx.ring(w,center.add(0,.05,0),radius*1.2,col(a),10);
        for(var e:ClassCombat.around(p,center.add(0,.5,0),radius))ClassCombat.hit(p,e,a,scale);
        com.aetheria.registry.ModSounds.play(w,center,"spark_zap",SoundCategory.PLAYERS,1,.8F);com.aetheria.registry.ModSounds.play(w,center,"stun_crash",SoundCategory.PLAYERS,.6F,1.3F);
        ClassCombat.shake(w,a.effect(),center,radius);
    }
    static boolean execute(ServerPlayerEntity p,ClassCombat.Cast cast,Vec3d o,Vec3d dir,double r){
        var a=cast.skill();var w=p.getServerWorld();long now=w.getTime();int c=col(a);String effect=a.effect();
        switch(effect){
            case "flask","firepool","acidflask","frostflask","bigbomb"->{
                // An arc that lands where the crosshair (or the mark) is, near or far: AimService.lob.
                Vec3d from=o.add(dir.multiply(.45));ClassCombat.launch(p,a,from,AimService.lob(p,cast,from,dir,r,AbilityMath.FLASK_GRAVITY),1,0);}
            case "balllightning"->ClassCombat.launch(p,a,o.add(dir.multiply(.7)),dir.multiply(.45),1,0);
            case "thunder"->{Vec3d center=AimService.ground(p,cast,o,dir,r);double radius=ClassCombat.zoneRadius(p,a,2.5);AbilityFx.telegraph(w,center,radius,c,18,3);warn(p,center,radius,18);later(p,18,q->strike(q,a,center,radius,1));}
            case "tempest"->{Vec3d center=AimService.ground(p,cast,o,dir,r);double radius=ClassCombat.zoneRadius(p,a,5);field(p,a,center,false,120,20,radius);int life=ClassCombat.augmented(p,a,AbilityMath.Augment.ZONE)?140:120;AbilityFx.vortex(w,center.add(0,6,0),radius,c,2,life);AbilityFx.sigil(w,null,center,radius,c,3,life);}
            case "stormdash"->{Vec3d from=p.getPos(),goal=ClassCombat.path(p,dir,r);if(!ClassCombat.teleport(p,goal)){denied(p,a,"message.aetheria.ability.teleport_denied");break;}departed(w,from,effect);Vec3d a1=from.add(0,1,0),b1=goal.add(0,1,0);
                for(var e:w.getEntitiesByClass(LivingEntity.class,new Box(a1,b1).expand(1.4),v->ClassCombat.enemy(p,v)))if(toSegment(e.getBoundingBox().getCenter(),a1,b1)<1.4)ClassCombat.hit(p,e,a,1);
                AbilityFx.streak(w,a1,b1,.7,c,true,12);AbilityFx.beam(w,a1,b1,.2,0xFFFFFF,true,6);AbilityFx.burst(w,b1,1.1,c);landed(w,goal,"spark_zap",1.2F);arrive(p,a,1);}
            // F2: the eye of the storm is the stormcaller: the field and its vortex go wherever they go, pulling foes to them and not to an empty spot.
            case "cyclone"->{double radius=ClassCombat.zoneRadius(p,a,6);field(p,a,p.getPos(),true,30,10,radius);AbilityFx.vortex(w,p,radius,c,0,32);}
            // F2: the aura walking with you is drawn as wide as the field strikes, so the 4 m limit is seen.
            case "staticfield"->{int t=ClassCombat.buffTicks(p,a,120);double radius=ClassCombat.zoneRadius(p,a,4);field(p,a,p.getPos(),true,t,15,radius);p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED,t,0));AbilityFx.aura(w,p,p.getPos(),radius,c,3,t);}
            case "anthem"->{int t=ClassCombat.buffTicks(p,a,160);field(p,a,p.getPos(),true,t,40,7);if(ClassCombat.augmented(p,a,AbilityMath.Augment.BUFF))ClassCombat.absorb(p,4);AbilityFx.aura(w,p,p.getPos(),1.2,c,2,t);}
            case "ballad"->{field(p,a,p.getPos(),true,120,20,6);AbilityFx.aura(w,p,p.getPos(),1.2,c,2,120);}
            case "dissonance"->{for(var e:ClassCombat.targets(p,p.getEyePos(),r)){Vec3d to=e.getBoundingBox().getCenter().subtract(p.getEyePos());if(to.lengthSquared()<.01||dir.dotProduct(to.normalize())>.45){ClassCombat.hit(p,e,a,1);push(e,p.getPos(),1.3,.35);}}AbilityFx.slash(w,p,dir,r,c,AbilityFx.SOUND_CONE,12);}
            case "lullaby"->{double radius=ClassCombat.zoneRadius(p,a,6);field(p,a,p.getPos(),false,100,10,radius);int life=ClassCombat.augmented(p,a,AbilityMath.Augment.ZONE)?110:100;AbilityFx.aura(w,null,p.getPos(),radius,c,2,life);AbilityFx.sigil(w,null,p.getPos(),radius,c,2,life);}
            case "crescendo"->{double radius=cast.echo()?a.range():3;
                // F2: the song grows: each wave (reach 3, 5, 7) is heard louder and higher than the one before.
                int wave=!cast.echo()?0:a.range()>6?2:1;Impact.tone(1+.15F*wave,.7F+.15F*wave);
                try{for(var e:ClassCombat.around(p,p.getPos().add(0,.6,0),ClassCombat.zoneRadius(p,a,radius)))ClassCombat.hit(p,e,a,cast.echo()?1:.6F);}finally{Impact.plain();}
                AbilityFx.ring(w,p.getPos().add(0,.05,0),ClassCombat.zoneRadius(p,a,radius),c,14);AbilityFx.burst(w,p.getEyePos(),radius*.35,c);
                if(!cast.echo()){var t=AbilityMath.followUpTicks(effect);ClassCombat.CASTS.add(new ClassCombat.Cast(p.getUuid(),ClassCombat.share(p,a,effect,5,.8F),o,dir,now,t.get(0),w.getRegistryKey(),true,cast.lock(),cast.assist()));ClassCombat.CASTS.add(new ClassCombat.Cast(p.getUuid(),ClassCombat.share(p,a,effect,7,1.2F),o,dir,now,t.get(1),w.getRegistryKey(),true,cast.lock(),cast.assist()));}}
            case "rewind"->{var past=HISTORY.get(p.getUuid());Snapshot back=past==null?null:past.stream().filter(s->s.world()==p.getWorld().getRegistryKey()).findFirst().orElse(null);Vec3d from=p.getPos();
                // Under a second of past (just arrived, just became a Chronomancer) is nowhere to go back to.
                if(back==null||past.size()<4||back.pos().squaredDistanceTo(from)>=64*64)denied(p,a,"message.aetheria.ability.no_past");
                // F2: where you stood may have been walled up since (a block placed, a door shut): going back into stone is refused, not suffered.
                else if(!w.isSpaceEmpty(p,p.getBoundingBox().offset(back.pos().subtract(from)).contract(.05)))denied(p,a,"message.aetheria.ability.past_blocked");
                else if(!ClassCombat.teleport(p,back.pos()))denied(p,a,"message.aetheria.ability.teleport_denied");
                else{departed(w,from,effect);AbilityFx.streak(w,from.add(0,1,0),back.pos().add(0,1,0),.5,c,false,14);AbilityFx.pillar(w,back.pos(),.8,c,0,14);AbilityFx.burst(w,from.add(0,1,0),1,c);
                    p.setHealth(Math.max(p.getHealth(),Math.min(back.health(),p.getHealth()+8)));landed(w,back.pos(),"blink",.75F);arrive(p,a,1);}
                ClassCombat.cleanse(p);}
            case "paradox"->{Vec3d anchor=p.getPos();double radius=ClassCombat.zoneRadius(p,a,3.5);int fx=AbilityFx.warning(w,anchor,radius,c,60,3,.45);warn(p,anchor,radius,60);
                later(p,60,q->{var qw=q.getServerWorld();for(var e:ClassCombat.around(q,anchor.add(0,.6,0),radius))ClassCombat.hit(q,e,a,1);AbilityFx.burst(qw,anchor.add(0,1,0),radius,c);AbilityFx.ring(qw,anchor.add(0,.05,0),radius*1.3,c,14);com.aetheria.registry.ModSounds.play(qw,anchor,"vacuum_pop",SoundCategory.PLAYERS,.9F,.8F);
                    if(q.getPos().squaredDistanceTo(anchor)<48*48){Vec3d from=q.getPos();if(ClassCombat.teleport(q,anchor)){AbilityFx.streak(qw,from.add(0,1,0),anchor.add(0,1,0),.45,c,false,12);landed(qw,anchor,"blink",.7F);arrive(q,a,1);}}},fx,anchor,radius,c);}
            case "stasis"->{Vec3d center=AimService.ground(p,cast,o,dir,r);double radius=ClassCombat.zoneRadius(p,a,4);field(p,a,center,false,80,10,radius);int life=ClassCombat.augmented(p,a,AbilityMath.Augment.ZONE)?90:80;AbilityFx.dome(w,null,center,radius,c,2,life);AbilityFx.sigil(w,null,center,radius,c,1,life);}
            case "delayedblast"->{var target=AimService.single(p,cast,o,dir,r,.93);if(target==null||!ClassCombat.enemy(p,target)){ElementalAbilities.refundHalf(p,a,"message.aetheria.elemental.no_target");break;}int mark=AbilityFx.sigil(w,target,target.getPos(),Math.max(.8,target.getWidth()),c,1,60);DELAYED.put(target.getUuid(),new Delayed(p.getUuid(),a,now+60,0,w.getRegistryKey(),mark));
                AbilityFx.beam(w,o,target.getEyePos(),.12,c,false,8);
                if(ClassCombat.augmented(p,a,AbilityMath.Augment.TARGETED)){var extra=ClassCombat.around(p,target.getPos(),6).stream().filter(e->e!=target&&!DELAYED.containsKey(e.getUuid())).findFirst().orElse(null);if(extra!=null){int second=AbilityFx.sigil(w,extra,extra.getPos(),Math.max(.8,extra.getWidth()),c,1,60);DELAYED.put(extra.getUuid(),new Delayed(p.getUuid(),ClassCombat.share(p,a,effect,a.range(),AbilityMath.TARGET_EXTRA_POWER),now+60,0,w.getRegistryKey(),second));}}}
            case "haste"->{int t=ClassCombat.buffTicks(p,a,120);p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED,t,1));p.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE,t,1));
                // F2: the hurry running out is heard (a low tick), unless a newer haste is still running.
                later(p,t,q->{var s=q.getStatusEffect(StatusEffects.SPEED);if(s==null||s.getDuration()<=2)com.aetheria.registry.ModSounds.play(q.getServerWorld(),q.getPos().add(0,1,0),"arcane_ping",SoundCategory.PLAYERS,.5F,.6F);});if(ClassCombat.augmented(p,a,AbilityMath.Augment.BUFF))ClassCombat.absorb(p,4);
                var d=SkillDataAttachment.get(p);for(var other:CharacterService.vocation(p).skills())if(!other.id().equals(a.id())&&d.cooldownEnd(other.id())>now)d=d.withCooldown(other.id(),Math.max(now,d.cooldownEnd(other.id())-60));SkillDataAttachment.set(p,d);CharacterService.sync(p);
                AbilityFx.aura(w,p,p.getPos(),1.1,c,1,t);AbilityFx.streak(w,p.getPos(),p.getPos().add(0,2.4,0),.4,c,false,10);}
            case "recast"->{var last=LAST.get(p.getUuid());
                if(last!=null&&now-last.tick()<=200&&last.skill().owner().equals(a.owner())&&!last.skill().effect().equals("recast")){var again=last.skill();
                    ClassCombat.CASTS.add(new ClassCombat.Cast(p.getUuid(),ClassCombat.share(p,again,again.effect(),again.range(),.7F),o,dir,now,0,w.getRegistryKey(),false,cast.lock(),cast.assist()));ClassCombat.replay(p,again,now);com.aetheria.util.QaCounters.bump("echo_"+again.effect());AbilityFx.burst(w,p.getEyePos(),1.2,c);AbilityFx.sigil(w,p,p.getPos(),1.4,c,1,14);}
                else ElementalAbilities.refundHalf(p,a,"message.aetheria.ability.no_echo");
                if(ClassCombat.augmented(p,a,AbilityMath.Augment.BUFF))ClassCombat.absorb(p,4);}
            case "elixir"->{boolean bless=ClassCombat.augmented(p,a,AbilityMath.Augment.HEAL);float amount=Math.min(6,ClassCombat.power(p,a))*(bless?AbilityMath.HEAL_BONUS:1);
                for(var friend:ClassCombat.alliesInView(p,p.getEyePos(),p.getPos(),Math.max(4,r))){friend.heal(amount);friend.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION,100,1));friend.removeStatusEffect(StatusEffects.POISON);friend.removeStatusEffect(StatusEffects.WITHER);if(bless)ClassCombat.cleanse(friend);}
                AbilityFx.aura(w,p,p.getPos(),1.1,c,1,30);AbilityFx.burst(w,p.getEyePos(),1,c);}
            case "catalyst"->{int t=ClassCombat.buffTicks(p,a,200);CATALYST.put(p.getUuid(),new Catalyst(2,now+t));p.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH,t,0));if(ClassCombat.augmented(p,a,AbilityMath.Augment.BUFF))ClassCombat.absorb(p,4);AbilityFx.aura(w,p,p.getPos(),1,c,4,t);AbilityFx.burst(w,p.getEyePos(),.9,c);}
            case "impale"->{Vec3d from=p.getEyePos().add(0,-.3,0),to=from.add(dir.multiply(r));for(var e:ClassCombat.targets(p,from.add(dir.multiply(r/2)),r/2+1.5))if(toSegment(e.getBoundingBox().getCenter(),from,to)<1.1)ClassCombat.hit(p,e,a,1);AbilityFx.slash(w,p,dir,r,c,AbilityFx.THRUST,8);}
            // F2: the leap covers the shown reach, or less to come down on the foe in the look (measured: each 0.1 of speed carries about 0.63 block, f2-jump-20261213-a1).
            case "jumpslam"->{var target=AimService.single(p,cast,o,dir,r,.93);double far=target!=null&&ClassCombat.enemy(p,target)?Math.clamp(Math.sqrt(Math.pow(target.getX()-p.getX(),2)+Math.pow(target.getZ()-p.getZ(),2)),2,r):r;
                var h=target!=null&&ClassCombat.enemy(p,target)?flat(target.getPos().subtract(p.getPos())):flat(dir);p.setVelocity(h.multiply(far/6.3).add(0,.95,0));p.velocityModified=true;leap(p,a,now,3.5);AbilityFx.streak(w,p.getPos(),p.getPos().add(0,1.5,0),.5,c,false,8);}
            case "skydive"->{var target=AimService.single(p,cast,o,dir,r,.93);double radius=ClassCombat.zoneRadius(p,a,2.8);
                // F2: with no foe in the look the dive is a leap ahead, and it says so instead of leaving it to be guessed.
                if(target==null||!ClassCombat.enemy(p,target)){var h=flat(dir);p.setVelocity(h.multiply(.9).add(0,1,0));p.velocityModified=true;
                    p.sendMessage(net.minecraft.text.Text.translatable("message.aetheria.ability.skydive_leap"),true);com.aetheria.util.QaCounters.bump("skydive_leap");}
                else{p.setVelocity(0,1.15,0);p.velocityModified=true;var mark=target.getPos();AbilityFx.telegraph(w,mark,radius,c,10,4);
                    later(p,9,q->{if(!LEAPS.containsKey(q.getUuid()))return;AbilityFx.streak(q.getServerWorld(),q.getPos().add(0,1,0),(target.isAlive()?target.getPos():mark).add(0,1,0),.5,c,false,10);});
                    // Steered every tick of the fall: each tick covers its share of what is left, across and down alike, so the
                    // dive meets the ground where the target stands (a descent faster than the glide landed it four tenths short).
                    // What is left is measured from where the dive itself has carried the player, not from the position the
                    // client last reported: that one is a tick late, and steering by it counted each push twice and overshot.
                    // The sixth push ends on the target and presses into the ground; the two after it hold the player there.
                    Vec3d[] plan={null};
                    for(int k=0;k<8;k++){int step=k;later(p,9+k,q->{if(!LEAPS.containsKey(q.getUuid()))return;Vec3d goal=target.isAlive()?target.getPos():mark;
                        if(plan[0]==null)plan[0]=q.getPos();Vec3d v=goal.subtract(plan[0]).multiply(1.0/Math.max(1,6-step));if(step>=5)v=v.add(0,-.5,0);
                        plan[0]=plan[0].add(v);q.setVelocity(v);q.velocityModified=true;});}}
                leap(p,a,now,radius);}
            case "spearrain"->{var h=flat(dir);double radius=ClassCombat.zoneRadius(p,a,1.8);
                for(int i=0;i<5;i++){double d=2.5+i*Math.max(1.5,(r-2.5)/4.6);Vec3d at=snap(p,p.getPos().add(h.multiply(d)));int delay=10+i*5;AbilityFx.telegraph(w,at,radius,c,delay,2);
                    // F2: creatures that heed danger read each spear's mark until it lands.
                    warn(p,at,radius,delay+1);
                    later(p,delay,q->{var qw=q.getServerWorld();AbilityFx.pillar(qw,at,.25,c,2,8);AbilityFx.burst(qw,at.add(0,.4,0),radius*.8,c);for(var e:ClassCombat.around(q,at.add(0,.6,0),radius))ClassCombat.hit(q,e,a,1);com.aetheria.registry.ModSounds.play(qw,at,"arrow_hit",SoundCategory.PLAYERS,.8F,.7F);
                        // F2: each spear that lands shakes the ground a little, the rumble its table always promised.
                        ClassCombat.shake(qw,"spearrain",at,radius);});}}
            case "whirl"->{double radius=Math.max(2.5,r);/* Balance 14/12: the spinning lance strikes whatever is within its reach, seen or not: one that slipped behind a corner between spins is still struck. */Vec3d mid=p.getPos().add(0,1,0);for(var e:w.getEntitiesByClass(LivingEntity.class,new net.minecraft.util.math.Box(mid,mid).expand(radius),e->ClassCombat.enemy(p,e)&&e.getBoundingBox().getCenter().squaredDistanceTo(mid)<radius*radius))ClassCombat.hit(p,e,a,1);AbilityFx.slash(w,p,dir,radius,c,AbilityFx.SPIN,7);
                if(!cast.echo())for(int after:AbilityMath.followUpTicks(effect))ClassCombat.CASTS.add(new ClassCombat.Cast(p.getUuid(),ClassCombat.derived(a,effect,a.range(),1),o,dir,now,after,w.getRegistryKey(),true,cast.lock(),cast.assist()));}
            // F2: the updraft's augment is Persistence (longer effects, absorption), not a wider zone: its 4 m stay as they are.
            case "updraft"->{double radius=4;for(var e:ClassCombat.targets(p,p.getPos().add(0,.6,0),radius)){ClassCombat.hit(p,e,a,1);if(!ClassCombat.boss(e)){e.setVelocity(e.getVelocity().x*.3,.95,e.getVelocity().z*.3);e.velocityModified=true;}}
                int t=ClassCombat.buffTicks(p,a,60);p.addStatusEffect(new StatusEffectInstance(StatusEffects.JUMP_BOOST,t,1));p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING,t,0));if(ClassCombat.augmented(p,a,AbilityMath.Augment.BUFF))ClassCombat.absorb(p,4);
                AbilityFx.vortex(w,p.getPos(),radius,c,1,18);AbilityFx.ring(w,p.getPos().add(0,.05,0),radius,c,12);}
            default->{return false;}
        }
        return true;
    }
    /** Um frasco arremessado se quebra onde cai. */
    static void shatter(ServerPlayerEntity p,CharacterCatalog.Ability a,Vec3d at,float scale){
        var w=p.getServerWorld();int c=col(a);Vec3d ground=snap(p,at);
        switch(a.effect()){
            case "flask"->{double radius=ClassCombat.zoneRadius(p,a,2);for(var e:ClassCombat.around(p,at,radius))ClassCombat.hit(p,e,a,scale);AbilityFx.burst(w,at,radius,c);AbilityFx.ring(w,ground.add(0,.05,0),radius,c,10);}
            // The pools bite the moment the flask breaks (the burst you hear is their first pulse), with the same pulses
            // as before: the last one a second sooner.
            case "firepool"->{double radius=ClassCombat.zoneRadius(p,a,3);field(p,a,ground,false,80,20,radius);AbilityFx.burst(w,at,1.4,c);AbilityFx.sigil(w,null,ground,radius,c,4,84);AbilityFx.aura(w,null,ground,radius,c,4,84);}
            case "acidflask"->{double radius=ClassCombat.zoneRadius(p,a,3);field(p,a,ground,false,60,20,radius);AbilityFx.burst(w,at,1.4,c);AbilityFx.sigil(w,null,ground,radius,c,0,64);AbilityFx.aura(w,null,ground,radius,c,2,64);}
            case "frostflask"->{double radius=ClassCombat.zoneRadius(p,a,3.5);field(p,a,ground,false,60,20,radius);AbilityFx.burst(w,at,1.4,c);AbilityFx.dome(w,null,ground,radius,c,2,64);}
            case "bigbomb"->{double radius=ClassCombat.zoneRadius(p,a,5);int fx=AbilityFx.warning(w,ground,radius,c,30,3,.35);warn(p,ground,radius,30);
                later(p,30,q->{var qw=q.getServerWorld();for(var e:ClassCombat.around(q,ground.add(0,.6,0),radius)){ClassCombat.hit(q,e,a,scale);push(e,ground,1,.45);}AbilityFx.burst(qw,ground.add(0,.8,0),radius,c);AbilityFx.ring(qw,ground.add(0,.05,0),radius*1.25,c,18);
                    qw.spawnParticles(net.minecraft.particle.ParticleTypes.EXPLOSION,ground.x,ground.y+.5,ground.z,4,radius*.3,.3,radius*.3,0);com.aetheria.registry.ModSounds.play(qw,ground,"stun_crash",SoundCategory.PLAYERS,1.1F,.7F);ClassCombat.shake(qw,a.effect(),ground,radius);},fx,ground,radius,c);}
            default->{}
        }
        // The bomb only thuds as it lands: its burst, sound and shake come with the blast, thirty ticks later.
        if(a.effect().equals("bigbomb")){com.aetheria.registry.ModSounds.play(w,at,"strike_thud",SoundCategory.PLAYERS,.6F,.8F);return;}
        com.aetheria.registry.ModSounds.play(w,at,ClassCombat.impactSound(a.effect()),SoundCategory.PLAYERS,.8F,1.1F);
        ClassCombat.shake(w,a.effect(),at,3);
    }
    /** O dano que um alvo de "Sentença Adiada" recebe de qualquer um alimenta a sua detonação. */
    static void damaged(LivingEntity victim,float amount){var d=DELAYED.get(victim.getUuid());if(d!=null)DELAYED.put(victim.getUuid(),new Delayed(d.owner(),d.skill(),d.due(),d.taken()+amount,d.world(),d.fx()));}
    private static void pulse(ServerPlayerEntity p,Field f,long age){
        var w=p.getServerWorld();var a=f.skill();int c=col(a);Vec3d center=f.follow()?p.getPos():f.center();double radius=f.radius();long now=w.getTime();
        // A flask's pool after the break (whose burst is its first pulse): each later pulse sizzles softly in its own sound,
        // so a bite is heard as well as seen (F2: the later pulses of the flasks were silent).
        if(age>0&&HAZARDS.contains(a.effect())&&!a.effect().equals("tempest"))
        {com.aetheria.registry.ModSounds.play(w,center,ClassCombat.impactSound(a.effect()),SoundCategory.PLAYERS,.35F,1.25F);com.aetheria.util.QaCounters.bump("pool_pulse_sound");}
        // The bard's songs renew (the anthem) or heal (the ballad) on every pulse after the first: a soft chime marks each.
        if(age>0&&(a.effect().equals("anthem")||a.effect().equals("ballad")))
        {com.aetheria.registry.ModSounds.play(w,center,"holy_chime",SoundCategory.PLAYERS,.3F,a.effect().equals("anthem")?1.35F:1.15F);com.aetheria.util.QaCounters.bump("field_pulse_sound");}
        switch(a.effect()){
            case "tempest"->{var found=ClassCombat.around(p,center.add(0,.6,0),radius);if(found.isEmpty())break;var e=found.get(w.random.nextInt(found.size()));Vec3d at=e.getPos();AbilityFx.telegraph(w,at,1.3,c,8,2);
                // F2: the bolt is called on the foe, not on the ground it left: one that walked a few steps from the mark is still struck where it stands.
                later(p,8,q->{Vec3d fall=e.isAlive()&&e.getWorld()==q.getWorld()&&e.squaredDistanceTo(at)<9?e.getPos():at;strike(q,a,fall,1.4,1);});}
            case "cyclone"->{if(age<30){for(var e:ClassCombat.around(p,center.add(0,.6,0),radius))if(!ClassCombat.boss(e)){Vec3d d=center.subtract(e.getPos());e.setVelocity(d.normalize().multiply(.35).add(0,.08,0));e.velocityModified=true;}}
                else{for(var e:ClassCombat.around(p,center.add(0,.6,0),radius)){ClassCombat.hit(p,e,a,1);push(e,center,1.1,.4);}AbilityFx.ring(w,center.add(0,.05,0),radius,c,14);AbilityFx.burst(w,center.add(0,1,0),2,c);com.aetheria.registry.ModSounds.play(w,center,"wind_gust",SoundCategory.PLAYERS,1,1);}}
            case "staticfield"->{var e=ClassCombat.around(p,center.add(0,1,0),radius).stream().min(Comparator.comparingDouble(v->v.squaredDistanceTo(p))).orElse(null);if(e!=null&&ClassCombat.hit(p,e,a,1)>0){AbilityFx.beam(w,p.getPos().add(0,1.2,0),e.getBoundingBox().getCenter(),.14,c,true,5);com.aetheria.registry.ModSounds.play(w,e.getPos(),"spark_zap",SoundCategory.PLAYERS,.5F,1.3F);}}
            case "anthem"->{for(var friend:ClassCombat.allies(p,center,radius)){friend.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH,50,0,false,true));friend.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED,50,0,false,true));}AbilityFx.ring(w,center.add(0,.05,0),radius,c,16);}
            case "ballad"->{boolean bless=ClassCombat.augmented(p,a,AbilityMath.Augment.HEAL);float heal=Math.min(3,ClassCombat.power(p,a)*.4F)*(bless?AbilityMath.HEAL_BONUS:1);for(var friend:ClassCombat.alliesInView(p,center.add(0,1,0),center,radius)){friend.heal(heal);friend.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION,30,0,false,true));if(bless)ClassCombat.cleanse(friend);}AbilityFx.ring(w,center.add(0,.05,0),radius,c,12);}
            case "lullaby"->{for(var e:ClassCombat.around(p,center.add(0,.6,0),radius)){ClassCombat.status(p,a,e,StatusEffects.SLOWNESS,age>=50?40:15,age>=50?4:1);ClassCombat.state(e,ComboRules.State.CHILL,now);if(age>=50)sleep(e,now);}if(age==50){AbilityFx.burst(w,center.add(0,1,0),radius*.5,c);com.aetheria.registry.ModSounds.play(w,center,"holy_chime",SoundCategory.PLAYERS,.7F,.6F);}}
            case "stasis"->{for(var e:ClassCombat.around(p,center.add(0,.6,0),radius)){ClassCombat.status(p,a,e,StatusEffects.SLOWNESS,15,3);ClassCombat.state(e,ComboRules.State.CHILL,now);}}
            case "firepool"->{for(var e:ClassCombat.around(p,center.add(0,.5,0),radius)){ClassCombat.hit(p,e,a,1);e.setOnFireFor(2);}w.spawnParticles(net.minecraft.particle.ParticleTypes.FLAME,center.x,center.y+.2,center.z,10,radius*.4,.05,radius*.4,.01);}
            case "acidflask"->{for(var e:ClassCombat.around(p,center.add(0,.5,0),radius)){ClassCombat.hit(p,e,a,.5F);ClassCombat.status(p,a,e,StatusEffects.WEAKNESS,40,0);}}
            case "frostflask"->{for(var e:ClassCombat.around(p,center.add(0,.5,0),radius))ClassCombat.hit(p,e,a,1);
                // F2: the Paralysing Mist is a mist: a low cold fog fills the dome on every pulse, not just the ice shell.
                w.spawnParticles(net.minecraft.particle.ParticleTypes.CLOUD,center.x,center.y+.35,center.z,(int)(radius*8),radius*.45,.15,radius*.45,.005);
                w.spawnParticles(net.minecraft.particle.ParticleTypes.SNOWFLAKE,center.x,center.y+.8,center.z,(int)(radius*5),radius*.45,.4,radius*.45,.01);com.aetheria.util.QaCounters.bump("frost_mist");}
            default->{}
        }
    }
    private static void finish(ServerPlayerEntity p,Field f){
        var w=p.getServerWorld();var a=f.skill();Vec3d center=f.follow()?p.getPos():f.center();
        if(a.effect().equals("stasis")){for(var e:ClassCombat.around(p,center.add(0,.6,0),f.radius()))ClassCombat.hit(p,e,a,1);AbilityFx.burst(w,center.add(0,1,0),f.radius()*.7,col(a));com.aetheria.registry.ModSounds.play(w,center,"frost_shatter",SoundCategory.PLAYERS,.9F,.8F);}
    }
    private static void slam(ServerPlayerEntity p,Leap l){
        var w=p.getServerWorld();var a=l.skill();int c=col(a);double height=Math.max(0,l.peak()-p.getY());float scale=(float)Math.min(1.6,1+.1*height);
        for(var e:ClassCombat.around(p,p.getPos().add(0,.6,0),l.radius())){ClassCombat.hit(p,e,a,scale);push(e,p.getPos(),.7,.3);}
        AbilityFx.ring(w,p.getPos().add(0,.05,0),l.radius()*1.15,c,14);AbilityFx.burst(w,p.getPos().add(0,.4,0),l.radius()*.8,c);AbilityFx.slash(w,p,p.getRotationVector(),l.radius(),c,AbilityFx.OVERHEAD,8);
        ClassCombat.shake(w,a.effect(),p.getPos(),l.radius());
        w.spawnParticles(new net.minecraft.particle.BlockStateParticleEffect(net.minecraft.particle.ParticleTypes.BLOCK,w.getBlockState(p.getBlockPos().down())),p.getX(),p.getY()+.1,p.getZ(),24,l.radius()*.4,.05,l.radius()*.4,.15);
        com.aetheria.registry.ModSounds.play(w,p.getPos(),"earth_quake",SoundCategory.PLAYERS,1,1);p.fallDistance=0;arrive(p,a,0);com.aetheria.util.QaCounters.bump("leap_slam");
    }
    /** F2: those the Lullaby puts to sleep: until when, the health they fell asleep with, and when a blow last woke them. */
    private record Asleep(net.minecraft.entity.mob.MobEntity mob,long until,float health){}
    private static final Map<UUID,Asleep> ASLEEP=new HashMap<>();
    private static final Map<UUID,Long> WOKEN=new HashMap<>();
    /** An ordinary creature falls asleep for 2 s (renewed by every pulse); a boss only keeps the slowness; one woken by a blow stays awake 3 s. */
    private static void sleep(LivingEntity e,long now){
        if(!(e instanceof net.minecraft.entity.mob.MobEntity mob)||ClassCombat.boss(e)||WOKEN.getOrDefault(e.getUuid(),Long.MIN_VALUE)>now)return;
        var before=ASLEEP.get(e.getUuid());ASLEEP.put(e.getUuid(),new Asleep(mob,now+40,before==null?e.getHealth():Math.min(before.health(),e.getHealth())));
    }
    static boolean asleep(LivingEntity e){return ASLEEP.containsKey(e.getUuid());}
    static void tick(net.minecraft.server.MinecraftServer server){
        // The sleepers: no target, no path, nothing drawn; a blow wakes them.
        if(!ASLEEP.isEmpty())for(var it=ASLEEP.values().iterator();it.hasNext();){var s=it.next();var mob=s.mob();long now=mob.getWorld().getTime();
            if(!mob.isAlive()||mob.isRemoved()||now>=s.until()){it.remove();continue;}
            if(mob.getHealth()<s.health()-.01F){it.remove();WOKEN.put(mob.getUuid(),now+60);com.aetheria.util.QaCounters.bump("lullaby_woken");continue;}
            mob.setTarget(null);mob.getNavigation().stop();if(mob.isUsingItem())mob.stopUsingItem();mob.setAttacking(false);
        }
        if(WOKEN.size()>256)WOKEN.clear();
        if(!TASKS.isEmpty()){var due=new ArrayList<Task>();for(var it=TASKS.iterator();it.hasNext();){var t=it.next();var p=ClassCombat.player(server,t.player());if(p==null||p.getWorld().getRegistryKey()!=t.world()){it.remove();drop(t);continue;}if(p.getServerWorld().getTime()>=t.due()){due.add(t);it.remove();}}
            for(var t:due){var p=ClassCombat.player(server,t.player());if(p!=null)t.run().accept(p);}}
        for(var it=FIELDS.iterator();it.hasNext();){var f=it.next();var p=ClassCombat.player(server,f.player());if(p==null||p.getWorld().getRegistryKey()!=f.world()||!CharacterService.get(p).vocation().equals(f.skill().owner())){it.remove();continue;}
            long age=p.getServerWorld().getTime()-f.start();boolean eager=EAGER.contains(f.skill().effect());
            if(age%f.interval()==0&&(age>0||eager)){Impact.pulsing=true;try{pulse(p,f,age);}finally{Impact.pulsing=false;}}if(age>=f.duration()){finish(p,f);it.remove();}}
        for(var it=LEAPS.values().iterator();it.hasNext();){var l=it.next();var p=ClassCombat.player(server,l.player());if(p==null||p.getWorld().getRegistryKey()!=l.world()){it.remove();continue;}long age=p.getServerWorld().getTime()-l.start();p.fallDistance=0;
            if(p.getY()>l.peak())LEAPS.put(p.getUuid(),l=l.rise(p.getY()));
            if(age>3&&(p.isOnGround()||p.isTouchingWater())){it.remove();for(var each=l;each!=null;each=each.prior())slam(p,each);}else if(age>80)it.remove();}
        if(server.getTicks()%5==0)for(var p:server.getPlayerManager().getPlayerList()){if(!"chronomancer".equals(CharacterService.get(p).vocation())){HISTORY.remove(p.getUuid());continue;}
            var past=HISTORY.computeIfAbsent(p.getUuid(),k->new ArrayDeque<>());past.addLast(new Snapshot(p.getPos(),p.getHealth(),p.getWorld().getRegistryKey()));while(past.size()>13)past.removeFirst();}
        if(!ORPHANED.isEmpty()){for(var e:ORPHANED.entrySet())fizzleMark(server,e.getKey(),e.getValue());ORPHANED.clear();}
        if(!DELAYED.isEmpty())for(var it=DELAYED.entrySet().iterator();it.hasNext();){var e=it.next();var d=e.getValue();var p=ClassCombat.player(server,d.owner());if(p==null||p.getWorld().getRegistryKey()!=d.world()){it.remove();fizzleMark(server,e.getKey(),d);continue;}
            if(p.getServerWorld().getTime()<d.due())continue;it.remove();
            if(!(p.getServerWorld().getEntity(e.getKey()) instanceof LivingEntity target)||!target.isAlive())continue;var w=p.getServerWorld();var a=d.skill();float base=Math.max(1,ClassCombat.power(p,a));float scale=1+.35F*d.taken()/base;
            Vec3d at=target.getBoundingBox().getCenter();ClassCombat.hit(p,target,a,scale);for(var other:ClassCombat.around(p,at,2.5))if(other!=target)ClassCombat.hit(p,other,a,.5F);
            ClassCombat.shake(w,a.effect(),at,2.5);
            AbilityFx.burst(w,at,2,col(a));AbilityFx.ring(w,target.getPos().add(0,.05,0),2.5,col(a),12);com.aetheria.registry.ModSounds.play(w,at,"fire_burst",SoundCategory.PLAYERS,1,.9F);}
    }
    /** Whether the player is in the air in a leap that ends in a landing blow (the bench lets it land before putting them back). */
    static boolean leaping(UUID id){return LEAPS.containsKey(id);}
    static void cancel(UUID id){TASKS.removeIf(t->{if(!t.player().equals(id))return false;drop(t);return true;});FIELDS.removeIf(f->f.player().equals(id));LEAPS.remove(id);HISTORY.remove(id);CATALYST.remove(id);SPENT.remove(id);LAST.remove(id);BEFORE_LAST.remove(id);for(var it=DELAYED.entrySet().iterator();it.hasNext();){var e=it.next();if(e.getValue().owner().equals(id)){ORPHANED.put(e.getKey(),e.getValue());it.remove();}}}
    /** A dropped mark: its sigil taken back and a puff of smoke with a hiss on the one who bore it, never a silent vanishing. */
    private static void fizzleMark(net.minecraft.server.MinecraftServer server,UUID bearer,Delayed d){
        var w=server.getWorld(d.world());if(w==null||!(w.getEntity(bearer) instanceof LivingEntity e))return;Vec3d at=e.getBoundingBox().getCenter();
        AbilityFx.end(w,d.fx(),at,.8,col(d.skill()));w.spawnParticles(net.minecraft.particle.ParticleTypes.LARGE_SMOKE,at.x,at.y,at.z,10,.25,.3,.25,.02);
        if(com.aetheria.registry.ModSounds.qaListener!=null)com.aetheria.registry.ModSounds.qaListener.accept("delayed_fizzle",at);
        w.playSound(null,at.x,at.y,at.z,net.minecraft.sound.SoundEvents.BLOCK_FIRE_EXTINGUISH,SoundCategory.PLAYERS,.6F,1);
    }
    static void clear(){ASLEEP.clear();WOKEN.clear();TASKS.clear();FIELDS.clear();LEAPS.clear();HISTORY.clear();DELAYED.clear();ORPHANED.clear();CATALYST.clear();SPENT.clear();LAST.clear();BEFORE_LAST.clear();com.aetheria.util.HazardZones.clear();}
    private ClassAbilities(){}
}
