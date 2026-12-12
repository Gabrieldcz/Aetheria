package com.aetheria.character;

import com.aetheria.Aetheria;
import com.aetheria.resources.ResourcesAttachment;
import com.aetheria.skills.SkillDataAttachment;
import com.aetheria.skills.SkillService;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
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
import java.util.*;

/**
 * {@code /elementalqa bench <class|all> <seconds> [stop]}: what each class deals to one target standing in reach, the
 * measure of docs/BALANCE_CLASSES.md. The QA character of the class (level 30, its whole tree) stands 2.5 blocks from
 * a husk with the lock-on on it and casts, every moment it can, the ready ability it can pay for (the ones that give
 * nothing are cast first, then the strongest), with its real resources: nothing is refilled, so what a class can keep
 * up is what is measured. Its burning, poison, summons and turrets count: every point the dummy loses inside the
 * measured seconds is the class's.
 *
 * <p>One line per class: damage, damage a second, ticks to take 150 health off (an elite), mana and vigor spent a
 * second, and the casts of each ability. Part of the isolated QA commands only.</p>
 */
final class ClassBench {
    private static final int FLOOR=109,WARM=10,SETTLE=60;
    private static final float HEALTH=1000,TTK=150;
    private static final double REACH=2.5;
    /**
     * Casts that do nothing against one dummy that never strikes back: heals and wards with nothing to heal, ripostes
     * and skins that answer blows, a wall that would only stand between the two.
     */
    private static final Set<String> SKIP=Set.of("heal","secondwind","restoringtide","rewind","elixir","ballad","ward","aura","guard","counter",
        "basaltskin","crystalarmor","earthwall");
    private static Run run;
    private static final class Run {
        final UUID player;final List<String> classes;final int seconds;final boolean stop;
        int index,t,casts,ttk=-1;float dealt;double mana,vigor;HuskEntity dummy;final Map<String,Integer> by=new LinkedHashMap<>();
        /** Damage each ability put on the dummy by its own blows (burns, poison and summons are the rest). */
        final Map<String,Float> dealtBy=new TreeMap<>();final Map<String,Integer> sounds=new TreeMap<>();int poolSounds,fieldSounds;
        Run(UUID player,List<String> classes,int seconds,boolean stop){this.player=player;this.classes=classes;this.seconds=seconds;this.stop=stop;}
    }

    static LiteralArgumentBuilder<ServerCommandSource> command(){
        return CommandManager.literal("bench").then(CommandManager.argument("classes",StringArgumentType.word()).then(CommandManager.argument("seconds",IntegerArgumentType.integer(5,600))
            .executes(c->start(c.getSource().getPlayerOrThrow(),StringArgumentType.getString(c,"classes"),IntegerArgumentType.getInteger(c,"seconds"),false))
            .then(CommandManager.literal("stop").executes(c->start(c.getSource().getPlayerOrThrow(),StringArgumentType.getString(c,"classes"),IntegerArgumentType.getInteger(c,"seconds"),true)))));
    }
    static void init(){
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim,source,base,taken,blocked)->{
            // Only what lands inside the measured seconds: summons and burns left over afterwards are not the window's.
            var r=run;if(r==null||victim!=r.dummy||taken<=0||r.t<WARM||r.t>=WARM+r.seconds*20)return;
            r.dealt+=taken;if(r.ttk<0&&r.dealt>=TTK)r.ttk=r.t-WARM;
        });
    }
    /** Told by ClassCombat of every ability blow that landed: what it took off whom. */
    static void struck(net.minecraft.entity.LivingEntity e,String ability,float amount){
        var r=run;if(r==null||e!=r.dummy||amount<=0||r.t<WARM||r.t>=WARM+r.seconds*20)return;
        r.dealtBy.merge(ability.substring(ability.indexOf('_')+1),amount,Float::sum);
    }
    private static int start(ServerPlayerEntity p,String which,int seconds,boolean stop){
        var ids=new ArrayList<String>();
        for(var v:CharacterCatalog.classes())if(which.equals("all")||Arrays.asList(which.split("\\+")).contains(v.id()))ids.add(v.id());
        if(ids.isEmpty()){Aetheria.LOGGER.error("[ClassQA] FAIL bench: no class {}",which);return 0;}
        run=new Run(p.getUuid(),ids,seconds,stop);
        Aetheria.LOGGER.info("[ClassQA] BENCHSTART classes={} seconds={}",ids,seconds);
        return 1;
    }
    private static HuskEntity spawn(ServerPlayerEntity p){
        var w=p.getServerWorld();var mob=EntityType.HUSK.create(w);if(mob==null)return null;
        mob.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(HEALTH);mob.setHealth(HEALTH);
        // No armour: blows of vigor (which armour softens) and of mana (which it does not) are weighed alike.
        mob.getAttributeInstance(EntityAttributes.GENERIC_ARMOR).setBaseValue(0);
        mob.setAiDisabled(true);mob.setPersistent();mob.setSilent(true);mob.addCommandTag("classqa");mob.addCommandTag("benchqa");
        mob.refreshPositionAndAngles(.5,FLOOR+1,.5+REACH,180,0);
        return w.spawnEntity(mob)?mob:null;
    }
    private static void face(ServerPlayerEntity p,HuskEntity e){
        Vec3d to=e.getPos().add(0,e.getHeight()*.55,0).subtract(.5,FLOOR+1+p.getStandingEyeHeight(),.5);
        float yaw=(float)Math.toDegrees(Math.atan2(to.z,to.x))-90,pitch=(float)-Math.toDegrees(Math.atan2(to.y,Math.sqrt(to.x*to.x+to.z*to.z)));
        p.networkHandler.requestTeleport(.5,FLOOR+1,.5,yaw,pitch);
    }
    /** The ready ability to cast now: the ones of no power (wards, furies, hastes) first, then the strongest. */
    private static List<CharacterCatalog.Ability> order(ServerPlayerEntity p,long now){
        var d=SkillDataAttachment.get(p);var v=CharacterService.vocation(p);
        var out=new ArrayList<CharacterCatalog.Ability>();
        for(var a:v.skills())if(d.isLearned(a.id())&&d.remainingCooldown(a.id(),now)<=0&&!SKIP.contains(a.effect()))out.add(a);
        out.sort(Comparator.<CharacterCatalog.Ability>comparingInt(a->a.power()<=0?0:1).thenComparing(Comparator.comparingDouble(CharacterCatalog.Ability::power).reversed()));
        return out;
    }
    static void tick(MinecraftServer server){
        var r=run;if(r==null)return;
        var p=server.getPlayerManager().getPlayer(r.player);
        if(p==null||!p.isAlive()){Aetheria.LOGGER.error("[ClassQA] FAIL bench: the player went away");finish(server,r);return;}
        var w=p.getServerWorld();long now=w.getTime();String id=r.classes.get(r.index);
        if(r.t==0){
            ClassCombat.cancelActions(p);
            ClassTestCommands.become(p,CharacterCatalog.vocation(id));
            if(r.dummy!=null)r.dummy.discard();
            r.dummy=spawn(p);if(r.dummy==null){Aetheria.LOGGER.error("[ClassQA] FAIL bench: no dummy");finish(server,r);return;}
            r.dealt=0;r.casts=0;r.ttk=-1;r.mana=0;r.vigor=0;r.by.clear();r.dealtBy.clear();p.setHealth(p.getMaxHealth());
            r.sounds.clear();r.poolSounds=com.aetheria.util.QaCounters.get("pool_pulse_sound");r.fieldSounds=com.aetheria.util.QaCounters.get("field_pulse_sound");var run0=r;
            com.aetheria.registry.ModSounds.qaListener=(name,at)->{if(run==run0)run0.sounds.merge(name,1,Integer::sum);};
        }
        // The dummy stands where it stood and never dies; the player is put back if a dash carried them off, but a leap
        // that ends in a landing blow (the lancer's two) is let land first: put back every tick, the dive never came down.
        if(r.dummy.getHealth()<HEALTH*.4F)r.dummy.setHealth(HEALTH);
        r.dummy.setPosition(.5,FLOOR+1,.5+REACH);r.dummy.setVelocity(Vec3d.ZERO);
        if(!ClassAbilities.leaping(p.getUuid())){
            if(p.squaredDistanceTo(.5,FLOOR+1,.5)>1)p.setVelocity(Vec3d.ZERO);
            face(p,r.dummy);
        }
        int end=WARM+r.seconds*20;
        // Nothing is cast in the air of a leap: a second leap would take over the landing blow of the first (the dive's
        // landing went out as the dragon leap's, and the dive measured nothing).
        if(r.t>=WARM&&r.t<end&&!ClassAbilities.leaping(p.getUuid())){
            var before=ResourcesAttachment.get(p);
            for(var a:order(p,now)){
                var result=ClassCombat.cast(p,a,now,r.dummy.getId(),true);
                if(result==SkillService.CastResult.OK){r.casts++;r.by.merge(a.id().substring(a.id().indexOf('_')+1),1,Integer::sum);break;}
                if(result==SkillService.CastResult.ON_COOLDOWN)break;
            }
            var after=ResourcesAttachment.get(p);r.mana+=Math.max(0,before.mana()-after.mana());r.vigor+=Math.max(0,before.vigor()-after.vigor());
        }
        if(++r.t<end+SETTLE)return;
        var share=new StringBuilder();float direct=0;for(var e:r.dealtBy.entrySet()){direct+=e.getValue();share.append(share.length()==0?"":",").append(e.getKey()).append('=').append(String.format(Locale.ROOT,"%.0f",e.getValue()));}
        share.append(share.length()==0?"":",").append("other=").append(String.format(Locale.ROOT,"%.0f",Math.max(0,r.dealt-direct)));
        Aetheria.LOGGER.info("[ClassQA] BENCHDAMAGE {} {}",id,share);
        Aetheria.LOGGER.info("[ClassQA] BENCH {} group={} seconds={} damage={} dps={} ttk150={} manaPerSec={} vigorPerSec={} casts={} by={}",id,CharacterGroups.ofClass(id).name().toLowerCase(Locale.ROOT),r.seconds,
            String.format(Locale.ROOT,"%.1f",r.dealt),String.format(Locale.ROOT,"%.2f",r.dealt/r.seconds),r.ttk<0?"-":String.format(Locale.ROOT,"%.1f",r.ttk/20.0),
            String.format(Locale.ROOT,"%.2f",r.mana/r.seconds),String.format(Locale.ROOT,"%.2f",r.vigor/r.seconds),r.casts,r.by);
        // What the class sounded like (F2: the later pulses of the flask pools had no sound): every sound the server played, by name.
        Aetheria.LOGGER.info("[ClassQA] BENCHSOUNDS {} poolPulses={} songPulses={} {}",id,com.aetheria.util.QaCounters.get("pool_pulse_sound")-r.poolSounds,com.aetheria.util.QaCounters.get("field_pulse_sound")-r.fieldSounds,r.sounds);
        r.t=0;
        if(++r.index<r.classes.size())return;
        finish(server,r);
    }
    private static void finish(MinecraftServer server,Run r){
        if(r.dummy!=null)r.dummy.discard();run=null;
        com.aetheria.registry.ModSounds.qaListener=null;Aetheria.LOGGER.info("[ClassQA] BENCHDONE");
        if(r.stop)server.stop(false);
    }
    private ClassBench(){}
}
