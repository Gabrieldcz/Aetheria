package com.aetheria.character;

import com.aetheria.Aetheria;
import com.aetheria.resources.ResourceService;
import com.aetheria.skills.SkillDataAttachment;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;
import java.util.List;
import java.util.UUID;

/**
 * {@code /elementalqa foes [stop]}: what answers to "hostile" (F2). A cow and a zombie stand side by side, still, in
 * front of the caster, and four abilities whose text says "hostile" are cast at them: the warrior's shout (weakens),
 * the ranger's trap (springs), the artificer's chain (jumps on) and the warrior's guard (taunts, seen as the zombie's
 * target). Each case first with the cow alone and then with both: the cow must never be weakened, spring or be hurt by the trap, or
 * take a jump of the chain, and the zombie must. Then shots that touch nobody, into a wall and at the sky, must be heard
 * where they end (an arrow out of reach stays silent). Isolated QA commands only.
 */
final class FoeTest {
    private static final int FLOOR=109;
    /** Under the 200 at which a creature counts as a boss (and has its statuses shortened). */
    private static final float HEALTH=100;
    private record Case(String name,String vocation,String ability){}
    private static final List<Case> CASES=List.of(new Case("rally","warrior","warrior_2_1"),new Case("trap","ranger","ranger_1_0"),
        new Case("chain","artificer","artificer_1_1"),new Case("guard","warrior","warrior_2_0"));
    /** Cast with nothing under the aim, looking at the sky: half the cost must come back, with the word on the action bar. */
    private static final List<Case> EMPTY=List.of(new Case("mark","ranger","ranger_2_1"),new Case("curse","necromancer","necromancer_1_0"),
        new Case("drain","necromancer","necromancer_2_0"),new Case("chain","mage","mage_2_0"));
    /** F2: shots that touch nobody. Into a stone wall ahead and up at the sky: the server must say where each ended, or stay silent for an arrow out of reach. */
    private record Shot(String name,String vocation,String ability,float pitch,String expect){}
    private static final List<Shot> WALL=List.of(new Shot("bolt-wall","mage","mage_initiate",0,"shot_wall"),new Shot("arrow-wall","ranger","ranger_initiate",0,"shot_wall"),
        new Shot("bolt-sky","mage","mage_initiate",-40,"shot_fizzle"),new Shot("arrow-sky","ranger","ranger_initiate",-40,null));
    /** F2: steps through space must be heard where they end. `move` ticks after the start the player is moved away first, so
     * the rewind and the paradox's return really travel; the sounds asked for must be heard within 3 blocks of the end. */
    private record Arrive(String name,String vocation,String ability,int move,int cast,int settle,List<String> expect){}
    private static final List<Arrive> ARRIVE=List.of(new Arrive("stormdash","stormcaller","stormcaller_1_0",-1,6,30,List.of("spark_zap")),
        new Arrive("rewind","chronomancer","chronomancer_0_0",20,30,30,List.of("blink")),
        new Arrive("paradox","chronomancer","chronomancer_0_1",-1,6,90,List.of("vacuum_pop","blink")));
    /** F2: a gesture with no real wind-up that sounds at the caster is heard once: no family wind-up sound ("cast_*") before its own. */
    private static final List<String[]> ONCE=List.of(new String[]{"fury","berserker","berserker_0_0"},new String[]{"aspect","druid","druid_1_0"},
        new String[]{"dash","monk","monk_1_0"},new String[]{"lunge","assassin","assassin_2_0"},new String[]{"basaltskin","geomancer","geomancer_1_1"},
        new String[]{"firedash","pyromancer","pyromancer_1_0"},new String[]{"tidesurf","hydromancer","hydromancer_1_0"},new String[]{"ashmantle","pyromancer","pyromancer_1_1"},new String[]{"voidstep","voidblade","voidblade_0_0"},
        new String[]{"restoringtide","hydromancer","hydromancer_2_0"});
    /** F2: an elemental blow is heard where it lands, not on the caster; a line that cannot be born (a wall against the caster) is silent. */
    private record Land(String name,String vocation,String ability,boolean blocked){}
    private static final List<Land> LAND=List.of(new Land("fissure","geomancer","geomancer_1_0",false),new Land("fissure-blocked","geomancer","geomancer_1_0",true),
        new Land("frostspikes","cryomancer","cryomancer_0_0",false),new Land("frostspikes-blocked","cryomancer","cryomancer_0_0",true),
        new Land("waterwhip","hydromancer","hydromancer_initiate",false),new Land("tidalwave","hydromancer","hydromancer_0_0",false),
        new Land("galebarrage","aeromancer","aeromancer_2_0",false),new Land("blizzard","cryomancer","cryomancer_0_1",false),
        new Land("absolutezero","cryomancer","cryomancer_2_1",false));
    private static Run run;
    private static final class Run {
        final UUID player;final boolean stop;int index,t,pass,fail,refunds0;double before;LivingEntity cow,zombie;boolean withZombie;final List<String> heard=new java.util.ArrayList<>();
        Run(UUID player,boolean stop){this.player=player;this.stop=stop;}
    }
    static LiteralArgumentBuilder<ServerCommandSource> command(){
        return CommandManager.literal("foes").executes(c->start(c.getSource().getPlayerOrThrow(),false))
            .then(CommandManager.literal("stop").executes(c->start(c.getSource().getPlayerOrThrow(),true)));
    }
    private static int start(ServerPlayerEntity p,boolean stop){run=new Run(p.getUuid(),stop);Aetheria.LOGGER.info("[ClassQA] FOESTART cases={}",CASES.size()*2);return 1;}
    private static LivingEntity spawn(ServerPlayerEntity p,EntityType<? extends MobEntity> type,double x){
        var w=p.getServerWorld();var mob=type.create(w);if(mob==null)return null;
        mob.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(HEALTH);mob.setHealth(HEALTH);
        mob.setAiDisabled(true);mob.setPersistent();mob.setSilent(true);mob.addCommandTag("classqa");
        // Under the sky a zombie burns: a helmet keeps the sun's damage out of what the test reads as the ability's.
        mob.equipStack(net.minecraft.entity.EquipmentSlot.HEAD,new net.minecraft.item.ItemStack(net.minecraft.item.Items.LEATHER_HELMET));
        mob.refreshPositionAndAngles(x,FLOOR+1,4.5,180,0);w.spawnEntity(mob);return mob;
    }
    static void tick(MinecraftServer server){
        var r=run;if(r==null)return;
        var p=server.getPlayerManager().getPlayer(r.player);
        if(p==null||!p.isAlive()){Aetheria.LOGGER.error("[ClassQA] FAIL foes: the player went away");finish(server,r);return;}
        var w=p.getServerWorld();long now=w.getTime();
        if(r.index>=CASES.size()*2){empty(server,p,r,now);return;}
        var c=CASES.get(r.index/2);r.withZombie=r.index%2==1;
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation(c.vocation()));ClassCombat.cancelActions(p);
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.zombie=null;
            // The cow straight ahead, under the aim; the zombie a step and a half beside it.
            r.cow=spawn(p,EntityType.COW,.5);if(r.withZombie)r.zombie=spawn(p,EntityType.ZOMBIE,2);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,c.name().equals("trap")?35:12);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(c.ability(),0));
            // The chain is aimed at the zombie when it stands there (its first target is the aimed one): the cow may only be a jump.
            int lock=c.name().equals("chain")&&r.zombie!=null?r.zombie.getId():-1;
            var result=ClassCombat.cast(p,CharacterCatalog.ability(c.ability()),now,lock,true);
            Aetheria.LOGGER.info("[ClassQA] FOECAST {} zombie={} result={}",c.name(),r.withZombie,result);
        }
        if(++r.t<50)return;
        boolean cowTouched=touched(c.name(),r.cow,p),zombieTouched=r.zombie!=null&&touched(c.name(),r.zombie,p);
        // The chain has no first target with the cow alone (aimed at, a cow is a valid target: that blow is the player's choice).
        boolean ok=c.name().equals("chain")&&!r.withZombie?true:!cowTouched&&(!r.withZombie||zombieTouched);
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE {} zombie={} cowTouched={} zombieTouched={} cowHealth={} verdict={}",c.name(),r.withZombie,cowTouched,zombieTouched,
            String.format(java.util.Locale.ROOT,"%.1f",r.cow.getHealth()),ok?"PASS":"FAIL");
        r.t=0;++r.index;
    }
    private static void empty(MinecraftServer server,ServerPlayerEntity p,Run r,long now){
        int i=r.index-CASES.size()*2;
        if(i>=EMPTY.size()){wall(server,p,r,now,i-EMPTY.size());return;}
        var c=EMPTY.get(i);var a=CharacterCatalog.ability(c.ability());
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation(c.vocation()));ClassCombat.cancelActions(p);
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,-40);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(c.ability(),0));
            var res=com.aetheria.resources.ResourcesAttachment.get(p);r.before=a.mana()?res.mana():res.vigor();r.refunds0=com.aetheria.util.QaCounters.get("no_target_refund");
            Aetheria.LOGGER.info("[ClassQA] FOECAST empty-{} result={}",c.name(),ClassCombat.cast(p,a,now,-1,true));
        }
        if(++r.t<40)return;
        var res=com.aetheria.resources.ResourcesAttachment.get(p);double spent=r.before-(a.mana()?res.mana():res.vigor());
        int refunds=com.aetheria.util.QaCounters.get("no_target_refund")-r.refunds0;
        // What a full cast costs this character (flow, talents) is not a.cost(); the refund is half the listed cost.
        boolean ok=refunds==1&&spent<a.cost();
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE empty-{} listedCost={} spent={} refunds={} verdict={}",c.name(),a.cost(),String.format(java.util.Locale.ROOT,"%.1f",spent),refunds,ok?"PASS":"FAIL");
        r.t=0;++r.index;
    }
    private static void wall(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>=WALL.size()){arrive(server,p,r,now,i-WALL.size());return;}
        var c=WALL.get(i);var w=p.getServerWorld();
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation(c.vocation()));ClassCombat.cancelActions(p);
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;
            for(int x=-3;x<=3;x++)for(int y=FLOOR+1;y<=FLOOR+5;y++)w.setBlockState(new net.minecraft.util.math.BlockPos(x,y,7),net.minecraft.block.Blocks.STONE.getDefaultState());
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,c.pitch());p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(c.ability(),0));
            r.heard.clear();com.aetheria.registry.ModSounds.qaListener=(name,at)->{if(name.startsWith("shot_"))r.heard.add(name);};
            Aetheria.LOGGER.info("[ClassQA] FOECAST {} result={}",c.name(),ClassCombat.cast(p,CharacterCatalog.ability(c.ability()),now,-1,true));
        }
        if(++r.t<60)return;
        com.aetheria.registry.ModSounds.qaListener=null;
        boolean ok=c.expect()==null?r.heard.isEmpty():r.heard.equals(List.of(c.expect()));
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE {} heard={} expected={} verdict={}",c.name(),r.heard,c.expect()==null?"nothing":c.expect(),ok?"PASS":"FAIL");
        if(i==WALL.size()-1)for(int x=-3;x<=3;x++)for(int y=FLOOR+1;y<=FLOOR+5;y++)w.setBlockState(new net.minecraft.util.math.BlockPos(x,y,7),net.minecraft.block.Blocks.AIR.getDefaultState());
        r.t=0;++r.index;
    }
    private static void arrive(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>=ARRIVE.size()){once(server,p,r,now,i-ARRIVE.size());return;}
        var c=ARRIVE.get(i);
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation(c.vocation()));ClassCombat.cancelActions(p);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,180,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==c.move())p.networkHandler.requestTeleport(.5,FLOOR+1,-3.5,180,0);
        if(r.t==c.cast()){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(c.ability(),0));
            r.heard.clear();com.aetheria.registry.ModSounds.qaListener=(name,at)->r.heard.add(name+"@"+at.x+","+at.y+","+at.z);
            Aetheria.LOGGER.info("[ClassQA] FOECAST {} result={}",c.name(),ClassCombat.cast(p,CharacterCatalog.ability(c.ability()),now,-1,true));
        }
        // The paradox drops its anchor where it was cast: walk away so its return is a real step.
        if(c.name().equals("paradox")&&r.t==c.cast()+10)p.networkHandler.requestTeleport(.5,FLOOR+1,-3.5,180,0);
        if(++r.t<c.cast()+c.settle())return;
        com.aetheria.registry.ModSounds.qaListener=null;
        Vec3d end=p.getPos();var near=new java.util.ArrayList<String>();
        for(var h:r.heard){var at=h.substring(h.indexOf('@')+1).split(",");if(new Vec3d(Double.parseDouble(at[0]),Double.parseDouble(at[1]),Double.parseDouble(at[2])).distanceTo(end)<3)near.add(h.substring(0,h.indexOf('@')));}
        boolean ok=near.containsAll(c.expect());
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE arrive-{} end={} heardNearEnd={} expected={} verdict={}",c.name(),String.format(java.util.Locale.ROOT,"%.1f,%.1f,%.1f",end.x,end.y,end.z),near,c.expect(),ok?"PASS":"FAIL");
        r.t=0;++r.index;
    }
    private static void once(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>=ONCE.size()){land(server,p,r,now,i-ONCE.size());return;}
        var c=ONCE.get(i);
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation(c[1]));ClassCombat.cancelActions(p);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,180,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(c[2],0));
            r.heard.clear();com.aetheria.registry.ModSounds.qaListener=(name,at)->r.heard.add(name);
            Aetheria.LOGGER.info("[ClassQA] FOECAST once-{} result={}",c[0],ClassCombat.cast(p,CharacterCatalog.ability(c[2]),now,-1,true));
        }
        if(++r.t<30)return;
        com.aetheria.registry.ModSounds.qaListener=null;
        // The Restoring Tide's mist pulses with its own veil every second (measured in the pulse stage); only the cast is judged here.
        if(c[0].equals("restoringtide"))r.heard.removeIf(n->n.equals("mist_veil"));
        // Heard once: no sound twice, and a family sound ("cast_*") only when it is the gesture's own (a dash's whoosh, beside the swing of its blow).
        long family=r.heard.stream().filter(n->n.startsWith("cast_")).count();
        boolean ok=!r.heard.isEmpty()&&new java.util.HashSet<>(r.heard).size()==r.heard.size()&&(family==0||family==1&&r.heard.stream().allMatch(n->n.startsWith("cast_")||n.equals("strike_swing")));
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE once-{} heard={} verdict={}",c[0],r.heard,ok?"PASS":"FAIL");
        r.t=0;++r.index;
    }
    private static void land(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>=LAND.size()){nopast(server,p,r,now,i-LAND.size());return;}
        var c=LAND.get(i);var w=p.getServerWorld();
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation(c.vocation()));ClassCombat.cancelActions(p);
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;
            for(int x=-3;x<=3;x++)for(int y=FLOOR+1;y<=FLOOR+5;y++)w.setBlockState(new net.minecraft.util.math.BlockPos(x,y,1),(c.blocked()?net.minecraft.block.Blocks.STONE:net.minecraft.block.Blocks.AIR).getDefaultState());
            if(!c.blocked())r.zombie=spawn(p,EntityType.ZOMBIE,.5);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,12);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(c.ability(),0));
            r.heard.clear();
            // Each sound of the blow is filed by where it plays: on the zombie, on the caster, or elsewhere (the tip of a lash, the line's start).
            com.aetheria.registry.ModSounds.qaListener=(name,at)->{
                if(name.startsWith("cast_"))return;
                String where=r.zombie!=null&&at.distanceTo(r.zombie.getBoundingBox().getCenter())<1.6?"target":at.distanceTo(p.getPos())<1.2||at.distanceTo(p.getEyePos())<1.2?"caster":"away";
                r.heard.add(where+":"+name);
            };
            Aetheria.LOGGER.info("[ClassQA] FOECAST land-{} result={}",c.name(),ClassCombat.cast(p,CharacterCatalog.ability(c.ability()),now,-1,true));
        }
        if(++r.t<80)return;
        com.aetheria.registry.ModSounds.qaListener=null;
        boolean atCaster=r.heard.stream().anyMatch(n->n.startsWith("caster:")),onTarget=r.heard.stream().anyMatch(n->n.startsWith("target:"));
        // A nova centred on the caster (absolute zero) bursts there once; the rest is heard on those it catches.
        long casterSounds=r.heard.stream().filter(n->n.startsWith("caster:")).count();
        boolean ok=c.blocked()?r.heard.isEmpty():onTarget&&(c.name().equals("absolutezero")?casterSounds<=1:!atCaster);
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE land-{} heard={} hurt={} verdict={}",c.name(),r.heard,r.zombie!=null&&r.zombie.getHealth()<HEALTH,ok?"PASS":"FAIL");
        if(i==LAND.size()-1)for(int x=-3;x<=3;x++)for(int y=FLOOR+1;y<=FLOOR+5;y++)w.setBlockState(new net.minecraft.util.math.BlockPos(x,y,1),net.minecraft.block.Blocks.AIR.getDefaultState());
        r.t=0;++r.index;
    }
    /** F2: a Rewind with nowhere to go back to says so, gives half its cost back and makes no sound of a step. */
    private static void nopast(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){drop(server,p,r,now,i-1);return;}
        var a=CharacterCatalog.ability("chronomancer_0_0");
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("chronomancer"));ClassCombat.cancelActions(p);
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(a.id(),0));
            ClassAbilities.forgetPast(p.getUuid());
            var res=com.aetheria.resources.ResourcesAttachment.get(p);r.before=a.mana()?res.mana():res.vigor();r.refunds0=com.aetheria.util.QaCounters.get("denied_refund");
            r.heard.clear();com.aetheria.registry.ModSounds.qaListener=(name,at)->{if(!name.startsWith("cast_"))r.heard.add(name);};
            Aetheria.LOGGER.info("[ClassQA] FOECAST nopast-rewind result={}",ClassCombat.cast(p,a,now,-1,true));
        }
        if(++r.t<40)return;
        com.aetheria.registry.ModSounds.qaListener=null;
        var res=com.aetheria.resources.ResourcesAttachment.get(p);double spent=r.before-(a.mana()?res.mana():res.vigor());
        int refunds=com.aetheria.util.QaCounters.get("denied_refund")-r.refunds0;
        boolean ok=refunds==1&&spent<a.cost()&&r.heard.isEmpty();
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE nopast-rewind listedCost={} spent={} refunds={} heard={} verdict={}",a.cost(),String.format(java.util.Locale.ROOT,"%.1f",spent),refunds,r.heard,ok?"PASS":"FAIL");
        r.t=0;++r.index;
    }
    /** F2: a blast left on the ground whose caster dies (the caster's actions cancelled) fizzles out where it lay instead of vanishing. */
    private static final List<String[]> DROP=List.of(new String[]{"bigbomb","alchemist","alchemist_0_1","stun_crash"},new String[]{"paradox","chronomancer","chronomancer_0_1","vacuum_pop"},
        new String[]{"delayedblast","chronomancer","chronomancer_1_1","fire_burst","zombie"});
    private static void drop(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>=DROP.size()){fade(server,p,r,now,i-DROP.size());return;}
        var c=DROP.get(i);
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation(c[1]));ClassCombat.cancelActions(p);
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;
            boolean marked=c.length>4;if(marked)r.zombie=spawn(p,EntityType.ZOMBIE,.5);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,marked?8:30);p.setVelocity(Vec3d.ZERO);r.before=-1;
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(c[2],0));
            r.heard.clear();com.aetheria.registry.ModSounds.qaListener=(name,at)->{if(!name.startsWith("cast_"))r.heard.add(name);};
            Aetheria.LOGGER.info("[ClassQA] FOECAST drop-{} result={}",c[0],ClassCombat.cast(p,CharacterCatalog.ability(c[2]),now,-1,true));
        }
        // The bomb is cut off once it has landed (its thud), the paradox once its anchor is down; as a death would.
        boolean armed=c[0].equals("bigbomb")?r.heard.contains("strike_thud"):r.t>=20;
        if(r.t>6&&armed&&r.before<0){r.before=r.t;ClassCombat.cancelActions(p);Aetheria.LOGGER.info("[ClassQA] FOE drop-{} cancelled at t={}",c[0],r.t);}
        if(++r.t<100)return;
        com.aetheria.registry.ModSounds.qaListener=null;
        boolean ok=r.before>0&&r.heard.contains("delayed_fizzle")&&!r.heard.contains(c[3]);
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE drop-{} heard={} verdict={}",c[0],r.heard,ok?"PASS":"FAIL");
        r.t=0;++r.index;
    }
    /** F2: the end of a buff is heard: a glide touching down, the crystal armour falling away, the haste running out. */
    private static final List<String[]> FADE=List.of(new String[]{"zephyrstep","aeromancer","aeromancer_0_1","dodge_whoosh"},
        new String[]{"crystalarmor","cryomancer","cryomancer_1_1","frost_shatter"},new String[]{"haste","chronomancer","chronomancer_2_0","arcane_ping"});
    private static void fade(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>=FADE.size()){pulse(server,p,r,now,i-FADE.size());return;}
        var c=FADE.get(i);
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation(c[1]));ClassCombat.cancelActions(p);p.clearStatusEffects();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,180,0);p.setVelocity(Vec3d.ZERO);r.before=-1;
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(c[2],0));
            r.heard.clear();int start=r.t;com.aetheria.registry.ModSounds.qaListener=(name,at)->{if(name.equals(c[3])&&r.before<0&&run.t-start>=15)r.before=run.t-start;};
            Aetheria.LOGGER.info("[ClassQA] FOECAST fade-{} result={}",c[0],ClassCombat.cast(p,CharacterCatalog.ability(c[2]),now,-1,true));
        }
        // The leap goes straight up and comes down on the platform: off its edge the fall would be the end of the test.
        if(r.t>6&&c[0].equals("zephyrstep")){var v=p.getVelocity();p.setVelocity(0,v.y,0);p.velocityModified=true;}
        if(++r.t<320&&r.before<0)return;
        com.aetheria.registry.ModSounds.qaListener=null;
        // Heard, and only once the buff has had time to run (not as it is cast).
        boolean ok=r.before>=15;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE fade-{} endSound={} heardAfterTicks={} verdict={}",c[0],c[3],r.before,ok?"PASS":"FAIL");
        p.clearStatusEffects();r.t=0;++r.index;
    }
    /** F2: pulses that were silent are heard: the monk's breaths, the veil's wound on the one inside, the blade's drain on the one struck. */
    private static final List<String[]> PULSE=List.of(new String[]{"meditate","monk","monk_2_0"},new String[]{"silenceveil","voidblade","voidblade_2_0"},
        new String[]{"drainblade","voidblade","voidblade_1_1"},new String[]{"restoringtide","hydromancer","hydromancer_2_0"});
    private static void pulse(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>=PULSE.size()){tone(server,p,r,now,i-PULSE.size());return;}
        var c=PULSE.get(i);
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation(c[1]));ClassCombat.cancelActions(p);p.clearStatusEffects();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;
            r.zombie=c[0].equals("meditate")||c[0].equals("restoringtide")?null:spawn(p,EntityType.ZOMBIE,.5);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,12);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(c[2],0));
            r.heard.clear();int start=r.t;
            com.aetheria.registry.ModSounds.qaListener=(name,at)->{if(run.t-start<10)return;
                r.heard.add((r.zombie!=null&&at.distanceTo(r.zombie.getBoundingBox().getCenter())<1.6?"target:":"")+name);};
            Aetheria.LOGGER.info("[ClassQA] FOECAST pulse-{} result={}",c[0],ClassCombat.cast(p,CharacterCatalog.ability(c[2]),now,-1,true));
        }
        // The drain is the blade's: a blow struck while it is held.
        if(r.t==30&&c[0].equals("drainblade")&&r.zombie!=null)ClassCombat.hit(p,r.zombie,CharacterCatalog.ability("voidblade_initiate"),1);
        if(++r.t<90)return;
        com.aetheria.registry.ModSounds.qaListener=null;
        boolean ok=switch(c[0]){
            case "meditate"->r.heard.stream().filter(n->n.equals("heal_sparkle")).count()>=2;
            case "silenceveil"->r.heard.stream().anyMatch(n->n.startsWith("target:void_echo"));
            case "restoringtide"->r.heard.stream().filter(n->n.equals("mist_veil")).count()>=2;
            default->r.heard.contains("target:shadow_drain");
        };
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE pulse-{} heard={} verdict={}",c[0],r.heard,ok?"PASS":"FAIL");
        p.clearStatusEffects();r.t=0;++r.index;
    }
    /** F2: a song that grows and a note that climbs: the pitch of each blow's sound rises from one to the next. */
    private static final List<String[]> TONE=List.of(new String[]{"crescendo","bard","bard_2_1"},new String[]{"echonote","bard","bard_2_0"});
    private static final List<LivingEntity> BAND=new java.util.ArrayList<>();
    private static void tone(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>=TONE.size()){family(server,p,r,now,i-TONE.size());return;}
        var c=TONE.get(i);
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation(c[1]));ClassCombat.cancelActions(p);
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;BAND.forEach(LivingEntity::discard);BAND.clear();
            if(c[0].equals("crescendo")){var z=spawn(p,EntityType.ZOMBIE,.5);if(z!=null){z.refreshPositionAndAngles(.5,FLOOR+1,2,180,0);BAND.add(z);}}
            else for(double x:new double[]{.5,3,5.5}){var z=spawn(p,EntityType.ZOMBIE,x);if(z!=null)BAND.add(z);}
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,12);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(c[2],0));
            r.heard.clear();com.aetheria.registry.ModSounds.qaPitchListener=(name,pitch)->{if(name.equals("holy_chime"))r.heard.add(String.format(java.util.Locale.ROOT,"%.2f",pitch));};
            Aetheria.LOGGER.info("[ClassQA] FOECAST tone-{} result={}",c[0],ClassCombat.cast(p,CharacterCatalog.ability(c[2]),now,-1,true));
        }
        if(++r.t<70)return;
        com.aetheria.registry.ModSounds.qaPitchListener=null;
        boolean rising=r.heard.size()>=3;
        for(int k=1;k<r.heard.size();k++)if(Float.parseFloat(r.heard.get(k))<=Float.parseFloat(r.heard.get(k-1)))rising=false;
        if(rising)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE tone-{} pitches={} verdict={}",c[0],r.heard,rising?"PASS":"FAIL");
        if(i==TONE.size()-1){BAND.forEach(LivingEntity::discard);BAND.clear();}
        r.t=0;++r.index;
    }
    /** F2: each gesture sounds like what it is: a snare bites, a wolf snarls, runes ring, a catalyst hisses, a shock wave winds up heavy.
     *  name, vocation, ability, pitch, the zombie's distance ahead (0: none), the sound expected, a sound that must not play. */
    private record Family(String name,String vocation,String ability,float pitch,double zombie,String expect,String never){}
    private static final List<Family> FAMILY=List.of(new Family("trap","ranger","ranger_1_0",35,2.8,"strike_bite","arcane_ping"),
        new Family("aspect","druid","druid_1_0",0,0,"strike_snarl_medium","power_up"),new Family("enchant","artificer","artificer_2_0",0,0,"arcane_ping","heal_sparkle"),
        new Family("catalyst","alchemist","alchemist_2_1",0,0,"react_steam","heal_sparkle"),new Family("wave","berserker","berserker_1_1",0,0,"cast_heavy","cast_ritual"),
        new Family("haste","chronomancer","chronomancer_2_0",0,0,"arcane_ping","cast_restore"));
    private static void family(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>=FAMILY.size()){replica(server,p,r,now,i-FAMILY.size());return;}
        var c=FAMILY.get(i);
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation(c.vocation()));ClassCombat.cancelActions(p);p.clearStatusEffects();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;
            if(c.zombie()>0){r.zombie=spawn(p,EntityType.ZOMBIE,.5);if(r.zombie!=null)r.zombie.refreshPositionAndAngles(.5,FLOOR+1,.5+c.zombie(),180,0);}
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,c.pitch());p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(c.ability(),0));
            r.heard.clear();com.aetheria.registry.ModSounds.qaListener=(name,at)->r.heard.add(name);
            Aetheria.LOGGER.info("[ClassQA] FOECAST family-{} result={}",c.name(),ClassCombat.cast(p,CharacterCatalog.ability(c.ability()),now,-1,true));
        }
        if(++r.t<70)return;
        com.aetheria.registry.ModSounds.qaListener=null;
        boolean ok=r.heard.stream().filter(n->n.equals(c.expect())).count()==1&&!r.heard.contains(c.never());
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE family-{} heard={} expected={} never={} verdict={}",c.name(),r.heard,c.expect(),c.never(),ok?"PASS":"FAIL");
        p.clearStatusEffects();r.t=0;++r.index;
    }
    /** F2: a Recast's replica winds up as the blow it repeats (its sound, its motion), and leaves that blow's cooldown as it was. */
    private static void replica(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){room(server,p,r,now,i-1);return;}
        var first=CharacterCatalog.ability("chronomancer_initiate");var recast=CharacterCatalog.ability("chronomancer_2_1");
        String windup=com.aetheria.registry.ModSounds.cast(first.effect());
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("chronomancer"));ClassCombat.cancelActions(p);
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(first.id(),0).withCooldown(recast.id(),0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST replica-first result={}",ClassCombat.cast(p,first,now,-1,true));
        }
        if(r.t==26){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);r.before=SkillDataAttachment.get(p).cooldownEnd(first.id());
            r.heard.clear();com.aetheria.registry.ModSounds.qaListener=(name,at)->r.heard.add(name);
            Aetheria.LOGGER.info("[ClassQA] FOECAST replica-recast result={}",ClassCombat.cast(p,recast,now,-1,true));
        }
        if(++r.t<70)return;
        com.aetheria.registry.ModSounds.qaListener=null;
        boolean same=SkillDataAttachment.get(p).cooldownEnd(first.id())==(long)r.before;
        boolean ok=r.heard.contains(windup)&&same;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE replica heard={} expected={} firstCooldownUnchanged={} verdict={}",r.heard,windup,same,ok?"PASS":"FAIL");
        r.t=0;++r.index;
    }
    /** F2: a companion stands up ahead of where the caster looks; walled in on every side, the call says so and gives half its cost back. */
    private static void room(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>=2){broken(server,p,r,now,i-2);return;}
        boolean walled=i==1;var w=p.getServerWorld();var a=CharacterCatalog.ability("ranger_2_0");
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("ranger"));ClassCombat.cancelActions(p);ClassCompanions.dismiss(p);
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;
            for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++)for(int y=FLOOR+1;y<=FLOOR+3;y++)
                w.setBlockState(new net.minecraft.util.math.BlockPos(x,y,z),(walled&&!(x==0&&z==0)?net.minecraft.block.Blocks.STONE:net.minecraft.block.Blocks.AIR).getDefaultState());
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(a.id(),0));
            r.refunds0=com.aetheria.util.QaCounters.get("denied_refund");
            r.heard.clear();Aetheria.LOGGER.info("[ClassQA] FOECAST room-{} result={}",walled?"walled":"open",ClassCombat.cast(p,a,now,-1,true));
        }
        // Where it first stands, before the wolf walks off on its own to follow or sniff about.
        if(r.t>6&&r.heard.isEmpty()&&!ClassCompanions.standing(p).isEmpty())r.heard.add(String.valueOf(ClassCompanions.standing(p).getFirst().z));
        if(++r.t<30)return;
        var stood=ClassCompanions.standing(p);int refunds=com.aetheria.util.QaCounters.get("denied_refund")-r.refunds0;
        // Looking along +z: the first one stands ahead of the caster, not at a fixed corner of the world.
        boolean ok=walled?stood.isEmpty()&&refunds==1:stood.size()==1&&!r.heard.isEmpty()&&Double.parseDouble(r.heard.getFirst())>p.getZ()+.8&&refunds==0;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE room-{} standing={} firstZ={} refunds={} verdict={}",walled?"walled":"open",stood,r.heard,refunds,ok?"PASS":"FAIL");
        ClassCompanions.dismiss(p);
        if(walled)for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++)for(int y=FLOOR+1;y<=FLOOR+3;y++)w.setBlockState(new net.minecraft.util.math.BlockPos(x,y,z),net.minecraft.block.Blocks.AIR.getDefaultState());
        r.t=0;++r.index;
    }
    /** F2: a meditation broken off by a step takes its aura back at once; a blow taken just before it began does not break it, a new one does. */
    private static void broken(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>1){sentry(server,p,r,now,i-2);return;}
        if(i==1){hurtBefore(p,r,now);return;}
        var a=CharacterCatalog.ability("monk_2_0");
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("monk"));ClassCombat.cancelActions(p);
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(a.id(),0));
            r.refunds0=com.aetheria.util.QaCounters.get("meditate_broken");
            Aetheria.LOGGER.info("[ClassQA] FOECAST broken-meditate result={}",ClassCombat.cast(p,a,now,-1,true));
        }
        if(r.t==30)p.networkHandler.requestTeleport(2.5,FLOOR+1,.5,0,0);
        if(++r.t<50)return;
        int broken=com.aetheria.util.QaCounters.get("meditate_broken")-r.refunds0;
        boolean ok=broken==1;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE broken-meditate auraTakenBack={} verdict={}",broken,ok?"PASS":"FAIL");
        r.t=0;++r.index;
    }
    private static void hurtBefore(ServerPlayerEntity p,Run r,long now){
        var a=CharacterCatalog.ability("monk_2_0");var w=p.getServerWorld();
        if(r.t==0){ClassCombat.cancelActions(p);p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);p.setHealth(p.getMaxHealth());}
        if(r.t==5){p.timeUntilRegen=0;p.damage(w.getDamageSources().generic(),1);}
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(a.id(),0));
            r.refunds0=com.aetheria.util.QaCounters.get("meditate_broken");
            Aetheria.LOGGER.info("[ClassQA] FOECAST hurtbefore-meditate result={} hurtTime={}",ClassCombat.cast(p,a,now,-1,true),p.hurtTime);
        }
        if(r.t==35)r.before=com.aetheria.util.QaCounters.get("meditate_broken")-r.refunds0;
        if(r.t==36){p.timeUntilRegen=0;p.damage(w.getDamageSources().generic(),1);}
        if(++r.t<50)return;
        int after=com.aetheria.util.QaCounters.get("meditate_broken")-r.refunds0;
        boolean ok=r.before==0&&after==1;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE hurtbefore-meditate brokenByOldBlow={} brokenByNewBlow={} verdict={}",(int)r.before,after,ok?"PASS":"FAIL");
        p.setHealth(p.getMaxHealth());r.t=0;++r.index;
    }
    /** F2: a sentry with no one about keeps its shots, and once foes come it shoots the nearest. */
    private static void sentry(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){runes(server,p,r,now,i-1);return;}
        var a=CharacterCatalog.ability("artificer_1_0");
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("artificer"));ClassCombat.cancelActions(p);
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;BAND.forEach(LivingEntity::discard);BAND.clear();
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,35);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(a.id(),0));
            r.refunds0=com.aetheria.util.QaCounters.get("turret_shot");r.heard.clear();
            Aetheria.LOGGER.info("[ClassQA] FOECAST sentry result={}",ClassCombat.cast(p,a,now,-1,true));
        }
        if(r.t==56){
            r.before=com.aetheria.util.QaCounters.get("turret_shot")-r.refunds0;
            // The near one three blocks off the sentry (it stands where the look meets the floor, about z 3), the far one seven.
            var near=spawn(p,EntityType.ZOMBIE,.5);var far=spawn(p,EntityType.ZOMBIE,.5);
            if(near!=null){near.refreshPositionAndAngles(3.5,FLOOR+1,3,180,0);BAND.add(near);}if(far!=null){far.refreshPositionAndAngles(-6.5,FLOOR+1,3,180,0);BAND.add(far);}
        }
        // The first blow decides which one it chose: the near one hurt while the far one is still whole.
        if(r.t>56&&r.heard.isEmpty()&&BAND.size()==2&&(BAND.get(0).getHealth()<HEALTH||BAND.get(1).getHealth()<HEALTH))
            // The spark leaps on from its target at once: the one it was aimed at is the one that took the blow itself, the heavier.
            r.heard.add("first:"+(HEALTH-BAND.get(0).getHealth()>=HEALTH-BAND.get(1).getHealth()?"near":"far"));
        if(++r.t<120)return;
        int after=com.aetheria.util.QaCounters.get("turret_shot")-r.refunds0-(int)r.before;
        boolean nearHurt=BAND.size()==2&&(BAND.get(0).getHealth()<HEALTH||!BAND.get(0).isAlive()),farUntouched=r.heard.contains("first:near");
        boolean ok=r.before==0&&after>=1&&nearHurt&&farUntouched;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE sentry shotsBeforeFoes={} shotsAfter={} nearHurt={} firstBlow={} health={} verdict={}",(int)r.before,after,nearHurt,r.heard,BAND.stream().map(LivingEntity::getHealth).toList(),ok?"PASS":"FAIL");
        BAND.forEach(LivingEntity::discard);BAND.clear();r.t=0;++r.index;
    }
    /** F2: a rune is spent per blow (three struck at once: one rune), and none is left once the enchantment has faded. */
    private static void runes(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){dome(server,p,r,now,i-1);return;}
        var a=CharacterCatalog.ability("artificer_2_0");var blow=CharacterCatalog.ability("artificer_initiate");
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("artificer"));ClassCombat.cancelActions(p);p.clearStatusEffects();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;BAND.forEach(LivingEntity::discard);BAND.clear();
            for(double x:new double[]{-2,.5,3}){var z=spawn(p,EntityType.ZOMBIE,x);if(z!=null)BAND.add(z);}
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(a.id(),0));
            r.refunds0=com.aetheria.util.QaCounters.get("rune_spent");r.heard.clear();
            Aetheria.LOGGER.info("[ClassQA] FOECAST runes result={}",ClassCombat.cast(p,a,now,-1,true));
        }
        int spent=com.aetheria.util.QaCounters.get("rune_spent")-r.refunds0;
        if(r.t==20){for(var z:BAND)ClassCombat.hit(p,z,blow,.1F);r.heard.add("together:"+(com.aetheria.util.QaCounters.get("rune_spent")-r.refunds0));}
        if(r.t==26){ClassCombat.hit(p,BAND.get(1),blow,.1F);r.heard.add("next:"+(com.aetheria.util.QaCounters.get("rune_spent")-r.refunds0));}
        // The enchantment lasts six seconds (more with talents): well past it, a blow finds no rune left to spend.
        if(r.t==260){ClassCombat.hit(p,BAND.get(1),blow,.1F);r.heard.add("faded:"+(com.aetheria.util.QaCounters.get("rune_spent")-r.refunds0));}
        if(++r.t<265)return;
        boolean ok=r.heard.equals(List.of("together:1","next:2","faded:2"));
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE runes spent={} verdict={}",r.heard,ok?"PASS":"FAIL");
        BAND.forEach(LivingEntity::discard);BAND.clear();p.clearStatusEffects();r.t=0;++r.index;
    }
    /** F2: a guard's dome lasts as long as the guard holds (three seconds), and a skin with its own dome shows one, not two over each other. */
    private static final List<String[]> DOMES=List.of(new String[]{"guard","warrior","warrior_2_0"},new String[]{"counter","warrior","warrior_1_1"},new String[]{"crystalarmor","cryomancer","cryomancer_1_1"});
    private static void dome(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>=DOMES.size()){reflect(server,p,r,now,i-DOMES.size());return;}
        var c=DOMES.get(i);
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation(c[1]));ClassCombat.cancelActions(p);p.clearStatusEffects();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(c[2],0));
            r.heard.clear();AbilityFx.qaListener=(kind,duration)->{if(kind==AbilityFx.DOME)r.heard.add(String.valueOf(duration));};
            Aetheria.LOGGER.info("[ClassQA] FOECAST dome-{} result={}",c[0],ClassCombat.cast(p,CharacterCatalog.ability(c[2]),now,-1,true));
        }
        if(++r.t<30)return;
        AbilityFx.qaListener=null;
        int longest=r.heard.stream().mapToInt(Integer::parseInt).max().orElse(0);
        boolean ok=c[0].equals("crystalarmor")?r.heard.size()==1:longest>=60;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE dome-{} domes={} verdict={}",c[0],r.heard,ok?"PASS":"FAIL");
        p.clearStatusEffects();r.t=0;++r.index;
    }
    /** F2: what a skin gives back is heard on the attacker it strikes, not on its wearer. */
    private static final List<String[]> REFLECT=List.of(new String[]{"basaltskin","geomancer","geomancer_1_1","rock_impact"},
        new String[]{"ashmantle","pyromancer","pyromancer_1_1","fire_burst"},new String[]{"crystalarmor","cryomancer","cryomancer_1_1","frost_shatter"});
    private static void reflect(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>=REFLECT.size()){echo(server,p,r,now,i-REFLECT.size());return;}
        var c=REFLECT.get(i);var w=p.getServerWorld();
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation(c[1]));ClassCombat.cancelActions(p);p.clearStatusEffects();p.setHealth(p.getMaxHealth());
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;
            r.zombie=spawn(p,EntityType.ZOMBIE,.5);if(r.zombie!=null)r.zombie.refreshPositionAndAngles(.5,FLOOR+1,2,180,0);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(c[2],0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST reflect-{} result={}",c[0],ClassCombat.cast(p,CharacterCatalog.ability(c[2]),now,-1,true));
        }
        if(r.t==20&&r.zombie!=null){
            r.heard.clear();com.aetheria.registry.ModSounds.qaListener=(name,at)->{if(!name.equals(c[3]))return;
                r.heard.add(at.distanceTo(r.zombie.getBoundingBox().getCenter())<1.6?"attacker":at.distanceTo(p.getPos())<1.2?"wearer":"away");};
            p.damage(w.getDamageSources().mobAttack(r.zombie),1);
        }
        if(++r.t<35)return;
        com.aetheria.registry.ModSounds.qaListener=null;
        boolean ok=r.heard.contains("attacker")&&!r.heard.contains("wearer");
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE reflect-{} heard={} verdict={}",c[0],r.heard,ok?"PASS":"FAIL");
        p.clearStatusEffects();p.setHealth(p.getMaxHealth());r.t=0;++r.index;
    }
    /** F2: the Temporal Echo repeats the last cast that worked, not one that failed and was refunded. */
    private static int echoWindow0;
    private static void echo(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){reach(server,p,r,now,i-1);return;}
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("chronomancer"));ClassCombat.cancelActions(p);p.clearStatusEffects();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);echoWindow0=com.aetheria.util.QaCounters.get("echo_window");
        }
        String[] order={"chronomancer_initiate","chronomancer_0_0","chronomancer_2_1"};
        for(int k=0;k<3;k++)if(r.t==6+k*25){
            if(k==1)ClassAbilities.forgetPast(p.getUuid());
            if(k==2)r.refunds0=com.aetheria.util.QaCounters.get("echo_chronobolt");
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(order[k],0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST echo-{} result={}",order[k],ClassCombat.cast(p,CharacterCatalog.ability(order[k]),now,-1,true));
        }
        if(++r.t<90)return;
        int echoed=com.aetheria.util.QaCounters.get("echo_chronobolt")-r.refunds0;
        int windows=com.aetheria.util.QaCounters.get("echo_window")-echoWindow0;
        boolean ok=echoed==1&&windows>=1;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE echo-after-failure repeatedNeedle={} windowShown={} verdict={}",echoed,windows,ok?"PASS":"FAIL");
        r.t=0;++r.index;
    }
    /** F2: the Rhythm Fists' follow-up palms reach as far as the first blow, the technique's bonus counted once. */
    private static void reach(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){riposte(server,p,r,now,i-1);return;}
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("monk"));ClassCombat.cancelActions(p);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("monk_0_0",0));
            r.heard.clear();ClassCombat.qaRangeListener=(effect,range)->r.heard.add(effect+"="+String.format(java.util.Locale.ROOT,"%.2f",range));
            Aetheria.LOGGER.info("[ClassQA] FOECAST reach-flurry result={}",ClassCombat.cast(p,CharacterCatalog.ability("monk_0_0"),now,-1,true));
        }
        if(++r.t<60)return;
        ClassCombat.qaRangeListener=null;
        var reaches=r.heard.stream().map(h->h.substring(h.indexOf('=')+1)).distinct().toList();
        boolean ok=r.heard.size()>=2&&r.heard.stream().anyMatch(h->h.startsWith("palm="))&&reaches.size()==1;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE reach-flurry reaches={} verdict={}",r.heard,ok?"PASS":"FAIL");
        r.t=0;++r.index;
    }
    /** F2: the riposte answers a blow in reach, not an arrow; the arrow is told of once and the guard holds for the blow. */
    private static void riposte(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){healRing(server,p,r,now,i-1);return;}
        var w=p.getServerWorld();
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("warrior"));ClassCombat.cancelActions(p);p.clearStatusEffects();p.setHealth(p.getMaxHealth());
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;
            r.zombie=spawn(p,EntityType.ZOMBIE,.5);if(r.zombie!=null)r.zombie.refreshPositionAndAngles(.5,FLOOR+1,2.5,180,0);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("warrior_1_1",0));
            r.refunds0=com.aetheria.util.QaCounters.get("counter_shot_told");
            Aetheria.LOGGER.info("[ClassQA] FOECAST riposte result={}",ClassCombat.cast(p,CharacterCatalog.ability("warrior_1_1"),now,-1,true));
        }
        if(r.zombie==null){if(++r.t>=60){r.fail++;r.t=0;++r.index;}return;}
        if(r.t==20){var arrow=new net.minecraft.entity.projectile.ArrowEntity(w,r.zombie,new net.minecraft.item.ItemStack(net.minecraft.item.Items.ARROW),null);
            p.timeUntilRegen=0;p.damage(w.getDamageSources().arrow(arrow,r.zombie),1);r.before=r.zombie.getHealth();}
        if(r.t==30){p.timeUntilRegen=0;p.damage(w.getDamageSources().mobAttack(r.zombie),1);}
        if(++r.t<40)return;
        int told=com.aetheria.util.QaCounters.get("counter_shot_told")-r.refunds0;
        boolean arrowUnanswered=r.before>=HEALTH,blowAnswered=r.zombie.getHealth()<r.before;
        boolean ok=told==1&&arrowUnanswered&&blowAnswered;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE riposte told={} arrowUnanswered={} blowAnswered={} health={} verdict={}",told,arrowUnanswered,blowAnswered,r.zombie.getHealth(),ok?"PASS":"FAIL");
        p.setHealth(p.getMaxHealth());p.clearStatusEffects();r.t=0;++r.index;
    }
    /** F2: the druid's heal draws its ring as wide as it reaches. */
    private static void healRing(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){fieldAura(server,p,r,now,i-1);return;}
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("druid"));ClassCombat.cancelActions(p);
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("druid_2_0",0));
            r.heard.clear();ClassCombat.qaRangeListener=(effect,range)->{if(effect.equals("heal"))r.heard.add("reach="+String.format(java.util.Locale.ROOT,"%.2f",range));};
            AbilityFx.qaRadiusListener=(kind,radius)->{if(kind==AbilityFx.RING)r.heard.add("ring="+String.format(java.util.Locale.ROOT,"%.2f",radius));};
            Aetheria.LOGGER.info("[ClassQA] FOECAST healring result={}",ClassCombat.cast(p,CharacterCatalog.ability("druid_2_0"),now,-1,true));
        }
        if(++r.t<40)return;
        ClassCombat.qaRangeListener=null;AbilityFx.qaRadiusListener=null;
        var reach=r.heard.stream().filter(h->h.startsWith("reach=")).map(h->h.substring(6)).findFirst().orElse("?");
        boolean ok=r.heard.contains("ring="+reach);
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE healring seen={} verdict={}",r.heard,ok?"PASS":"FAIL");
        r.t=0;++r.index;
    }
    /** F2: the Static Field's aura is drawn as wide as the field strikes (4 m, or more with the zone talent). */
    private static void fieldAura(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){novaWarning(server,p,r,now,i-1);return;}
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("stormcaller"));ClassCombat.cancelActions(p);p.clearStatusEffects();
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("stormcaller_2_1",0));
            r.heard.clear();AbilityFx.qaRadiusListener=(kind,radius)->{if(kind==AbilityFx.AURA)r.heard.add(String.format(java.util.Locale.ROOT,"%.2f",radius));};
            Aetheria.LOGGER.info("[ClassQA] FOECAST fieldaura result={}",ClassCombat.cast(p,CharacterCatalog.ability("stormcaller_2_1"),now,-1,true));
        }
        if(++r.t<30)return;
        AbilityFx.qaRadiusListener=null;
        boolean ok=r.heard.stream().anyMatch(h->Double.parseDouble(h)>=4);
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE fieldaura auras={} verdict={}",r.heard,ok?"PASS":"FAIL");
        ClassCombat.cancelActions(p);p.clearStatusEffects();r.t=0;++r.index;
    }
    /** F2: the Supernova warns as far as its pillars strike, not only the blast's own circle. */
    private static void novaWarning(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){vacuumWarning(server,p,r,now,i-1);return;}
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("pyromancer"));ClassCombat.cancelActions(p);p.clearStatusEffects();
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,35);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("pyromancer_2_1",0));
            r.heard.clear();AbilityFx.qaRadiusListener=(kind,radius)->{if(kind==AbilityFx.TELEGRAPH)r.heard.add(String.format(java.util.Locale.ROOT,"%.2f",radius));};
            Aetheria.LOGGER.info("[ClassQA] FOECAST novawarning result={}",ClassCombat.cast(p,CharacterCatalog.ability("pyromancer_2_1"),now,-1,true));
        }
        if(++r.t<80)return;
        AbilityFx.qaRadiusListener=null;
        var radii=r.heard.stream().map(Double::parseDouble).sorted().toList();
        // The pillars stand at the blast's radius plus 0.6 and strike 1.7 around: the widest warning must reach that far.
        boolean ok=radii.size()>=2&&radii.getLast()>=radii.getFirst()+2.3-1e-6;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE novawarning telegraphs={} verdict={}",r.heard,ok?"PASS":"FAIL");
        ClassCombat.cancelActions(p);r.t=0;++r.index;
    }
    /** F2: the Vacuum shows where its blow will land (balance 14/12: 70% of its pull, 3.5 m of 5 before the Technique). */
    private static void vacuumWarning(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){maelstromWarning(server,p,r,now,i-1);return;}
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("aeromancer"));ClassCombat.cancelActions(p);p.clearStatusEffects();
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,35);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("aeromancer_1_1",0));
            r.heard.clear();AbilityFx.qaRadiusListener=(kind,radius)->{if(kind==AbilityFx.TELEGRAPH)r.heard.add(String.format(java.util.Locale.ROOT,"%.2f",radius));};
            Aetheria.LOGGER.info("[ClassQA] FOECAST vacuumwarning result={}",ClassCombat.cast(p,CharacterCatalog.ability("aeromancer_1_1"),now,-1,true));
        }
        if(++r.t<40)return;
        AbilityFx.qaRadiusListener=null;
        boolean ok=r.heard.stream().anyMatch(v->{try{return Double.parseDouble(v)>=3.4;}catch(NumberFormatException x){return false;}});
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE vacuumwarning telegraphs={} verdict={}",r.heard,ok?"PASS":"FAIL");
        ClassCombat.cancelActions(p);r.t=0;++r.index;
    }
    /** F2: the Maelstrom shows its implosion's circle from the start (balance 14/12: the whole whirl, 6 m before the Technique). */
    private static void maelstromWarning(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){quake(server,p,r,now,i-1);return;}
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("hydromancer"));ClassCombat.cancelActions(p);p.clearStatusEffects();
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,35);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("hydromancer_2_1",0));
            r.heard.clear();AbilityFx.qaRadiusListener=(kind,radius)->{if(kind==AbilityFx.TELEGRAPH||kind==AbilityFx.RING)r.heard.add((kind==AbilityFx.RING?"ring=":"warn=")+String.format(java.util.Locale.ROOT,"%.2f",radius));};
            Aetheria.LOGGER.info("[ClassQA] FOECAST maelstromwarning result={}",ClassCombat.cast(p,CharacterCatalog.ability("hydromancer_2_1"),now,-1,true));
        }
        if(++r.t<100)return;
        AbilityFx.qaRadiusListener=null;
        String warn=r.heard.stream().filter(v->v.startsWith("warn=")).findFirst().orElse("warn=0").substring(5);
        boolean ok=Double.parseDouble(warn)>=6&&r.heard.contains("ring="+warn);
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE maelstromwarning seen={} verdict={}",r.heard,ok?"PASS":"FAIL");
        ClassCombat.cancelActions(p);r.t=0;++r.index;
    }
    /** F2: the storm sphere and the rain of spears shake the camera, as their shake values always said. */
    private static final List<String[]> QUAKE=List.of(new String[]{"balllightning","stormcaller","stormcaller_2_0"},new String[]{"spearrain","lancer","lancer_1_1"});
    private static void quake(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>=QUAKE.size()){embers(server,p,r,now,i-QUAKE.size());return;}
        var c=QUAKE.get(i);
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation(c[1]));ClassCombat.cancelActions(p);p.clearStatusEffects();
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,c[0].equals("spearrain")?20:0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(c[2],0));
            r.refunds0=com.aetheria.util.QaCounters.get("shake_sent");
            Aetheria.LOGGER.info("[ClassQA] FOECAST quake-{} result={}",c[0],ClassCombat.cast(p,CharacterCatalog.ability(c[2]),now,-1,true));
        }
        if(++r.t<90)return;
        int shakes=com.aetheria.util.QaCounters.get("shake_sent")-r.refunds0;
        boolean ok=shakes>=1;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE quake-{} shakes={} verdict={}",c[0],shakes,ok?"PASS":"FAIL");
        ClassCombat.cancelActions(p);r.t=0;++r.index;
    }
    /** F2: the ember trail is heard on the one it burns. */
    private static final List<String[]> TRAILS=List.of(new String[]{"pyromancer","pyromancer_1_0","amb_ember"},new String[]{"hydromancer","hydromancer_1_0","water_splash"});
    private static void embers(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>=TRAILS.size()){tuned(server,p,r,now,i-TRAILS.size());return;}
        var c=TRAILS.get(i);
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation(c[0]));ClassCombat.cancelActions(p);p.clearStatusEffects();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;
            r.zombie=spawn(p,EntityType.ZOMBIE,.5);if(r.zombie!=null)r.zombie.refreshPositionAndAngles(.5,FLOOR+1,2.5,180,0);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(c[1],0));
            // The listener follows the zombie as the wave throws it aside.
            r.heard.clear();com.aetheria.registry.ModSounds.qaListener=(name,at)->{if(r.zombie!=null&&at.distanceTo(r.zombie.getBoundingBox().getCenter())<1.6)r.heard.add(name);};
            Aetheria.LOGGER.info("[ClassQA] FOECAST trail-{} result={}",c[1],ClassCombat.cast(p,CharacterCatalog.ability(c[1]),now,-1,true));
        }
        if(++r.t<70)return;
        com.aetheria.registry.ModSounds.qaListener=null;
        boolean ok=r.heard.contains(c[2]);
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE trail-{} heardOnTarget={} health={} verdict={}",c[1],r.heard,r.zombie==null?-1:r.zombie.getHealth(),ok?"PASS":"FAIL");
        ClassCombat.cancelActions(p);p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);r.t=0;++r.index;
    }
    /** Balance 14/12: the tuned values seen on a zombie: the monk's wave slows, the Vital Bond is paid by its own mark, the Holy Wave pushes. */
    private static final List<String[]> TUNED=List.of(new String[]{"monk","monk_0_1"},new String[]{"necromancer","necromancer_2_0"},new String[]{"paladin","paladin_1_1"},new String[]{"aeromancer","aeromancer_0_0"},new String[]{"aeromancer","aeromancer_1_1"},new String[]{"monk","monk_0_0"},new String[]{"cryomancer","cryomancer_1_0"},new String[]{"berserker","berserker_0_1"},new String[]{"lancer","lancer_2_0"},new String[]{"pyromancer","pyromancer_1_1"},new String[]{"voidblade","voidblade_0_1"});
    private static double tunedFar;private static int ashTries;
    private static void tuned(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>=TUNED.size()){pastBlocked(server,p,r,now,i-TUNED.size());return;}
        var c=TUNED.get(i);var a=CharacterCatalog.ability(c[1]);
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation(c[0]));ClassCombat.cancelActions(p);p.clearStatusEffects();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;
            r.zombie=spawn(p,EntityType.ZOMBIE,.5);if(r.zombie!=null){r.zombie.refreshPositionAndAngles(.5,FLOOR+1,2.5,180,0);
                // Tough enough that no blow kills it: a dead zombie takes no push.
                var hp=r.zombie.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MAX_HEALTH);if(hp!=null)hp.setBaseValue(200);r.zombie.setHealth(200);
                // A mob without its mind ignores every push, so the push is measured on one that has it.
                if(c[0].equals("paladin")&&r.zombie instanceof MobEntity m)m.setAiDisabled(false);}
            // The Crystal Lances measured at 10 m; the berserker's execution with both its own health and the foe's low.
            if(c[1].equals("cryomancer_1_0")&&r.zombie!=null)r.zombie.refreshPositionAndAngles(.5,FLOOR+1,10.5,180,0);
            // The Whirl: a stone wall between you and the zombie, 1 m in front of you.
            if(c[1].equals("lancer_2_0"))for(int y=1;y<=2;y++)p.getServerWorld().setBlockState(new net.minecraft.util.math.BlockPos(0,FLOOR+y,1),net.minecraft.block.Blocks.STONE.getDefaultState());
            // The Ash Mantle: a second zombie beside the first; both strike you every few ticks once the mantle is up.
            if(c[1].equals("pyromancer_1_1")){r.cow=spawn(p,EntityType.ZOMBIE,1.5);if(r.cow!=null)r.cow.refreshPositionAndAngles(1.5,FLOOR+1,1.5,180,0);if(r.zombie!=null)r.zombie.refreshPositionAndAngles(-.5,FLOOR+1,1.5,180,0);}
            if(c[1].equals("berserker_0_1")&&r.zombie!=null){r.zombie.setHealth(50);p.setHealth(p.getMaxHealth()*.3F);}
            // The Vacuum: a second zombie 4 m beside the one aimed at, pulled in and then struck by the implosion.
            if(!c[1].equals("pyromancer_1_1")){if(r.cow!=null)r.cow.discard();r.cow=null;}
            // The Gravity Well: a pig 3 m from the centre with its mind on, told every few ticks to walk away from it.
            if(c[1].equals("voidblade_0_1")){r.cow=spawn(p,EntityType.PIG,3.5);if(r.cow!=null){r.cow.refreshPositionAndAngles(3.5,FLOOR+1,2.5,0,0);if(r.cow instanceof MobEntity m)m.setAiDisabled(false);}}
            if(c[1].equals("aeromancer_1_1")){r.cow=spawn(p,EntityType.ZOMBIE,4.5);if(r.cow!=null){r.cow.refreshPositionAndAngles(4.5,FLOOR+1,2.5,180,0);if(r.cow instanceof MobEntity m)m.setAiDisabled(false);}}
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6&&!c[1].equals("monk_0_0")){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(c[1],0));
            r.before=ClassCombat.power(p,a);r.refunds0=com.aetheria.util.QaCounters.get(c[0].equals("aeromancer")?"gust_late_deflect":"monk_wave_slow");
            Aetheria.LOGGER.info("[ClassQA] FOECAST tuned-{} result={}",c[1],ClassCombat.cast(p,a,now,-1,true));
        }
        // The farthest the zombie is thrown from where it stood (it walks back afterwards).
        if(r.t>6&&r.zombie!=null&&c[0].equals("paladin"))tunedFar=Math.max(tunedFar,Math.hypot(r.zombie.getX()-.5,r.zombie.getZ()-2.5));
        if(r.t==0)tunedFar=0;
        // Half a second after the gust, the zombie looses an arrow at you: the window should still turn it.
        if(r.t==16&&c[0].equals("aeromancer")&&r.zombie!=null){var w=p.getServerWorld();var arrow=new net.minecraft.entity.projectile.ArrowEntity(w,r.zombie,new net.minecraft.item.ItemStack(net.minecraft.item.Items.ARROW),null);
            arrow.refreshPositionAndAngles(.5,FLOOR+1.7,5.5,180,0);arrow.setNoGravity(true);arrow.setVelocity(0,0,-.5);w.spawnEntity(arrow);}
        // The cadence: the Opening Palm lands first, then the Cadence Fists spend its beat.
        if(c[1].equals("pyromancer_1_1")&&r.t==7)ashTries=com.aetheria.util.QaCounters.get("ash_burnback");
        if(c[1].equals("pyromancer_1_1")&&r.t>10&&r.t<=50&&r.t%4==0){for(var z2:new LivingEntity[]{r.zombie,r.cow})if(z2 instanceof MobEntity m){p.timeUntilRegen=0;p.damage(p.getDamageSources().mobAttack(m),1);p.setVelocity(Vec3d.ZERO);p.velocityModified=true;p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);}}
        if(c[1].equals("voidblade_0_1")&&r.t>6&&r.t%5==0&&r.cow instanceof net.minecraft.entity.mob.PathAwareEntity m)m.getNavigation().startMovingTo(30.5,FLOOR+1,2.5,1.4);
        if(c[1].equals("voidblade_0_1")&&r.t==62&&r.cow!=null)tunedFar=Math.hypot(r.cow.getX()-.5,r.cow.getZ()-2.5);
        if(c[1].equals("monk_0_0")&&r.t==6){ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);r.refunds0=com.aetheria.util.QaCounters.get("monk_cadence_spent");var palm=CharacterCatalog.ability("monk_initiate");SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("monk_initiate",0));Aetheria.LOGGER.info("[ClassQA] FOECAST tuned-palm result={}",ClassCombat.cast(p,palm,now,-1,true));}
        if(c[1].equals("monk_0_0")&&r.t==30){ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("monk_0_0",0));Aetheria.LOGGER.info("[ClassQA] FOECAST tuned-fists result={}",ClassCombat.cast(p,a,now,-1,true));}
        if(++r.t<70)return;
        var z=r.zombie;boolean ok;String seen;
        if(c[1].equals("voidblade_0_1")){ok=tunedFar>0&&tunedFar<4.5;seen=String.format(java.util.Locale.ROOT,"pigFromCentre=%.2f after 3 s walking out",tunedFar);if(r.cow!=null)r.cow.discard();r.cow=null;}
        else if(c[1].equals("lancer_2_0")){float loss=z==null?0:200-z.getHealth();ok=loss>0;seen=String.format(java.util.Locale.ROOT,"behindWallLoss=%.2f",loss);for(int y=1;y<=2;y++)p.getServerWorld().setBlockState(new net.minecraft.util.math.BlockPos(0,FLOOR+y,1),net.minecraft.block.Blocks.AIR.getDefaultState());}
        else if(c[1].equals("pyromancer_1_1")){int n=com.aetheria.util.QaCounters.get("ash_burnback")-ashTries;ok=n>=2&&n<=6;seen="burnedBack="+n+" (2 attackers, 10 blows each in 2 s)";if(r.cow!=null)r.cow.discard();r.cow=null;p.setHealth(p.getMaxHealth());}
        else if(c[1].equals("cryomancer_1_0")){float loss=z==null?0:200-z.getHealth();float one=(float)r.before*com.aetheria.util.AbilityMath.shotScale("icelance");ok=loss>=one*2.5F;seen=String.format(java.util.Locale.ROOT,"loss=%.2f oneLance=%.2f",loss,one);}
        else if(c[1].equals("berserker_0_1")){float loss=z==null?0:50-Math.max(0,z.getHealth());ok=loss>0&&loss<=r.before*1.5F*1.15F;seen=String.format(java.util.Locale.ROOT,"loss=%.2f power=%.2f",loss,r.before);p.setHealth(p.getMaxHealth());}
        else if(c[1].equals("monk_0_0")){int n=com.aetheria.util.QaCounters.get("monk_cadence_spent")-r.refunds0;ok=n>=1;seen="cadenceSpent="+n;}
        else if(c[0].equals("monk")){var slow=z==null?null:z.getStatusEffect(net.minecraft.entity.effect.StatusEffects.SLOWNESS);int n=com.aetheria.util.QaCounters.get("monk_wave_slow")-r.refunds0;
            ok=n>=1;seen="slowed="+n+" slownessNow="+(slow==null?"none":slow.getAmplifier());}
        else if(c[0].equals("necromancer")){float loss=z==null?0:z.getMaxHealth()-Math.max(0,z.getHealth());
            ok=loss>=r.before*1.2F;seen=String.format(java.util.Locale.ROOT,"loss=%.2f power=%.2f",loss,r.before);}
        else if(c[1].equals("aeromancer_1_1")){var edge=r.cow;float lost=edge==null?0:edge.getMaxHealth()-edge.getHealth();ok=lost>0;seen=String.format(java.util.Locale.ROOT,"edgeLost=%.1f",lost);if(edge!=null)edge.discard();r.cow=null;}
        else if(c[0].equals("aeromancer")){int n=com.aetheria.util.QaCounters.get("gust_late_deflect")-r.refunds0;ok=n>=1;seen="lateDeflected="+n;}
        else{ok=tunedFar>=1;seen=String.format(java.util.Locale.ROOT,"thrown=%.2f health=%.1f",tunedFar,z==null?-1:z.getHealth());}
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE tuned-{} {} verdict={}",c[1],seen,ok?"PASS":"FAIL");
        ClassCombat.cancelActions(p);p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);r.t=0;++r.index;
    }
    /** F2: a Rewind whose old spot has been walled up since is refused (half back), and you stay where you are. */
    private static void pastBlocked(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){leapNotice(server,p,r,now,i-1);return;}
        var w=p.getServerWorld();var spot=new net.minecraft.util.math.BlockPos(0,FLOOR+1,0);
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("chronomancer"));ClassCombat.cancelActions(p);p.clearStatusEffects();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);ClassAbilities.forgetPast(p.getUuid());
        }
        // A while standing on the old spot, then a step aside, then the old spot is filled with stone.
        if(r.t==70){p.networkHandler.requestTeleport(3.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);}
        if(r.t==76){w.setBlockState(spot,net.minecraft.block.Blocks.STONE.getDefaultState());w.setBlockState(spot.up(),net.minecraft.block.Blocks.STONE.getDefaultState());}
        if(r.t==78){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("chronomancer_0_0",0));
            r.refunds0=com.aetheria.util.QaCounters.get("denied_refund");
            Aetheria.LOGGER.info("[ClassQA] FOECAST pastblocked result={}",ClassCombat.cast(p,CharacterCatalog.ability("chronomancer_0_0"),now,-1,true));
        }
        if(++r.t<110)return;
        int refunds=com.aetheria.util.QaCounters.get("denied_refund")-r.refunds0;boolean stayed=p.getX()>2.5;
        boolean ok=refunds==1&&stayed;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE pastblocked refunds={} stayed={} at={} verdict={}",refunds,stayed,p.getPos(),ok?"PASS":"FAIL");
        w.setBlockState(spot,net.minecraft.block.Blocks.AIR.getDefaultState());w.setBlockState(spot.up(),net.minecraft.block.Blocks.AIR.getDefaultState());
        p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);r.t=0;++r.index;
    }
    /** F2: the Sky Dive with no foe in the look says it is leaping ahead instead. */
    private static void leapNotice(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){upDash(server,p,r,now,i-1);return;}
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("lancer"));ClassCombat.cancelActions(p);p.clearStatusEffects();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;BAND.forEach(LivingEntity::discard);BAND.clear();
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("lancer_0_1",0));
            r.refunds0=com.aetheria.util.QaCounters.get("skydive_leap");
            Aetheria.LOGGER.info("[ClassQA] FOECAST leapnotice result={}",ClassCombat.cast(p,CharacterCatalog.ability("lancer_0_1"),now,-1,true));
        }
        if(++r.t<50)return;
        int told=com.aetheria.util.QaCounters.get("skydive_leap")-r.refunds0;
        boolean ok=told==1;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE leapnotice told={} verdict={}",told,ok?"PASS":"FAIL");
        ClassCombat.cancelActions(p);p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);r.t=0;++r.index;
    }
    /** F2: the Wind Step taken looking straight up still carries you across, along the way you face. */
    private static void upDash(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){upBlink(server,p,r,now,i-1);return;}
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("monk"));ClassCombat.cancelActions(p);p.clearStatusEffects();
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,-90);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("monk_1_0",0));
            r.before=0;Aetheria.LOGGER.info("[ClassQA] FOECAST updash pitch={} result={}",p.getPitch(),ClassCombat.cast(p,CharacterCatalog.ability("monk_1_0"),now,-1,true));
        }
        if(++r.t<40)return;
        double moved=Math.hypot(p.getX()-.5,p.getZ()-.5);
        boolean ok=moved>=2;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE updash movedAcross={} verdict={}",String.format(java.util.Locale.ROOT,"%.2f",moved),ok?"PASS":"FAIL");
        ClassCombat.cancelActions(p);p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);r.t=0;++r.index;
    }
    /** F2: the Veiled Step taken looking almost straight up lands on the floor, not up in the air. */
    private static void upBlink(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){skyAim(server,p,r,now,i-1);return;}
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("assassin"));ClassCombat.cancelActions(p);p.clearStatusEffects();
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,-75);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("assassin_0_0",0));
            r.heard.clear();Aetheria.LOGGER.info("[ClassQA] FOECAST upblink result={}",ClassCombat.cast(p,CharacterCatalog.ability("assassin_0_0"),now,-1,true));
        }
        // Read on every tick after the cast, before gravity has time to bring a hanging player down.
        if(r.t>6&&r.t<30&&r.heard.isEmpty()&&Math.hypot(p.getX()-.5,p.getZ()-.5)>.6)r.heard.add(String.format(java.util.Locale.ROOT,"%.2f",p.getY()-(FLOOR+1)));
        if(++r.t<40)return;
        boolean ok=!r.heard.isEmpty()&&Double.parseDouble(r.heard.getFirst())<.6;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE upblink heightOnArrival={} at={} verdict={}",r.heard,p.getPos(),ok?"PASS":"FAIL");
        ClassCombat.cancelActions(p);p.clearStatusEffects();p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);r.t=0;++r.index;
    }
    /** F2: the Ember Rain aimed up into the sky still draws its circle on the floor below, not in the air. */
    private static void skyAim(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){hiddenAsh(server,p,r,now,i-1);return;}
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("mage"));ClassCombat.cancelActions(p);p.clearStatusEffects();
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,-60);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("mage_0_1",0));
            r.heard.clear();AbilityFx.qaPlaceListener=(kind,at)->{if(kind==AbilityFx.TELEGRAPH)r.heard.add(String.format(java.util.Locale.ROOT,"%.2f",at.y-(FLOOR+1)));};
            Aetheria.LOGGER.info("[ClassQA] FOECAST skyaim result={}",ClassCombat.cast(p,CharacterCatalog.ability("mage_0_1"),now,-1,true));
        }
        if(++r.t<40)return;
        AbilityFx.qaPlaceListener=null;
        boolean ok=!r.heard.isEmpty()&&r.heard.stream().allMatch(h->Math.abs(Double.parseDouble(h))<.6);
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE skyaim heightsOverFloor={} verdict={}",r.heard,ok?"PASS":"FAIL");
        ClassCombat.cancelActions(p);p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);r.t=0;++r.index;
    }
    /** F2: the Ash Mantle does not set alight an attacker hidden behind a wall, whom its blow cannot reach. */
    private static void hiddenAsh(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){whipFire(server,p,r,now,i-1);return;}
        var w=p.getServerWorld();
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("pyromancer"));ClassCombat.cancelActions(p);p.clearStatusEffects();p.setHealth(p.getMaxHealth());
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;
            for(int x=-2;x<=2;x++)for(int y=FLOOR+1;y<=FLOOR+3;y++)w.setBlockState(new net.minecraft.util.math.BlockPos(x,y,2),net.minecraft.block.Blocks.STONE.getDefaultState());
            r.zombie=spawn(p,EntityType.ZOMBIE,.5);if(r.zombie!=null){r.zombie.refreshPositionAndAngles(.5,FLOOR+1,3.5,180,0);r.zombie.extinguish();}
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("pyromancer_1_1",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST hiddenash result={}",ClassCombat.cast(p,CharacterCatalog.ability("pyromancer_1_1"),now,-1,true));
        }
        if(r.t==20&&r.zombie!=null){p.timeUntilRegen=0;p.damage(w.getDamageSources().mobAttack(r.zombie),1);}
        if(++r.t<26)return;
        boolean burning=r.zombie!=null&&r.zombie.isOnFire(),hurt=r.zombie!=null&&r.zombie.getHealth()<HEALTH;
        boolean ok=r.zombie!=null&&!burning&&!hurt;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE hiddenash burning={} hurt={} verdict={}",burning,hurt,ok?"PASS":"FAIL");
        for(int x=-2;x<=2;x++)for(int y=FLOOR+1;y<=FLOOR+3;y++)w.setBlockState(new net.minecraft.util.math.BlockPos(x,y,2),net.minecraft.block.Blocks.AIR.getDefaultState());
        ClassCombat.cancelActions(p);p.clearStatusEffects();p.setHealth(p.getMaxHealth());r.t=0;++r.index;
    }
    /** F2: the Water Whip leaves a burning foe burning (an allied pyromancer's fire is not undone). */
    private static void whipFire(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){rendAim(server,p,r,now,i-1);return;}
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("hydromancer"));ClassCombat.cancelActions(p);p.clearStatusEffects();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;
            r.zombie=spawn(p,EntityType.ZOMBIE,.5);if(r.zombie!=null)r.zombie.refreshPositionAndAngles(.5,FLOOR+1,2.5,180,0);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,10);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==4&&r.zombie!=null){r.zombie.setFireTicks(200);}
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("hydromancer_initiate",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST whipfire result={}",ClassCombat.cast(p,CharacterCatalog.ability("hydromancer_initiate"),now,-1,true));
        }
        if(++r.t<24)return;
        boolean hurt=r.zombie!=null&&r.zombie.getHealth()<HEALTH,burning=r.zombie!=null&&r.zombie.getFireTicks()>0;
        boolean ok=hurt&&burning;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE whipfire hurt={} stillBurning={} fireTicks={} verdict={}",hurt,burning,r.zombie==null?-1:r.zombie.getFireTicks(),ok?"PASS":"FAIL");
        if(r.zombie!=null)r.zombie.extinguish();ClassCombat.cancelActions(p);r.t=0;++r.index;
    }
    /** F2: the Void Rend opens on the foe in the look, not on whichever stands nearest. */
    private static void rendAim(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){noteLead(server,p,r,now,i-1);return;}
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("voidblade"));ClassCombat.cancelActions(p);p.clearStatusEffects();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;BAND.forEach(LivingEntity::discard);BAND.clear();
            var ahead=spawn(p,EntityType.ZOMBIE,.5);var aside=spawn(p,EntityType.ZOMBIE,.5);
            if(ahead!=null){ahead.refreshPositionAndAngles(.5,FLOOR+1,6.5,180,0);BAND.add(ahead);}if(aside!=null){aside.refreshPositionAndAngles(3.5,FLOOR+1,1.5,180,0);BAND.add(aside);}
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,8);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("voidblade_2_1",0));
            r.heard.clear();Aetheria.LOGGER.info("[ClassQA] FOECAST rendaim result={}",ClassCombat.cast(p,CharacterCatalog.ability("voidblade_2_1"),now,-1,true));
        }
        if(r.t>6&&r.heard.isEmpty()&&BAND.size()==2){boolean a0=BAND.get(0).getHealth()<HEALTH,a1=BAND.get(1).getHealth()<HEALTH;if(a0||a1)r.heard.add(a0&&!a1?"ahead":a1&&!a0?"aside":"both");}
        if(++r.t<50)return;
        boolean ok=r.heard.contains("ahead");
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE rendaim firstStruck={} verdict={}",r.heard,ok?"PASS":"FAIL");
        BAND.forEach(LivingEntity::discard);BAND.clear();ClassCombat.cancelActions(p);p.clearStatusEffects();p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);r.t=0;++r.index;
    }
    /** F2: the Echoing Note's leap leads a foe on the move, so a runner across its path is still struck. */
    private static void noteLead(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){boltFollow(server,p,r,now,i-1);return;}
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("bard"));ClassCombat.cancelActions(p);p.clearStatusEffects();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;BAND.forEach(LivingEntity::discard);BAND.clear();
            var first=spawn(p,EntityType.ZOMBIE,.5);var runner=spawn(p,EntityType.ZOMBIE,.5);
            if(first!=null){first.refreshPositionAndAngles(.5,FLOOR+1,4.5,180,0);BAND.add(first);}if(runner!=null){runner.refreshPositionAndAngles(-2.5,FLOOR+1,10.5,180,0);BAND.add(runner);}
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,10);p.setVelocity(Vec3d.ZERO);
        }
        // The runner crosses the field sideways the whole time, as fast as a sprinting foe.
        // A test zombie has no AI and so no motion of its own: it is carried along a step a tick, its velocity telling the same.
        if(BAND.size()==2&&r.t<60){var run=BAND.get(1);run.refreshPositionAndAngles(run.getX()+.35,run.getY(),run.getZ(),180,0);run.setVelocity(.35,0,0);}
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("bard_2_0",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST notelead result={}",ClassCombat.cast(p,CharacterCatalog.ability("bard_2_0"),now,-1,true));
        }
        if(++r.t<60)return;
        boolean firstHurt=BAND.size()==2&&BAND.get(0).getHealth()<HEALTH,runnerHurt=BAND.size()==2&&BAND.get(1).getHealth()<HEALTH;
        boolean ok=firstHurt&&runnerHurt;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE notelead firstHurt={} runnerHurt={} runnerAt={} verdict={}",firstHurt,runnerHurt,BAND.size()==2?BAND.get(1).getPos():null,ok?"PASS":"FAIL");
        BAND.forEach(LivingEntity::discard);BAND.clear();ClassCombat.cancelActions(p);r.t=0;++r.index;
    }
    /** F2: the Summoned Tempest's bolts fall on a foe that keeps walking, not on the spot it left 0.4 s before. */
    private static void boltFollow(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){eruptFollow(server,p,r,now,i-1);return;}
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("stormcaller"));ClassCombat.cancelActions(p);p.clearStatusEffects();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;BAND.forEach(LivingEntity::discard);BAND.clear();
            r.zombie=spawn(p,EntityType.ZOMBIE,.5);if(r.zombie!=null)r.zombie.refreshPositionAndAngles(.5,FLOOR+1,6.5,180,0);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,20);p.setVelocity(Vec3d.ZERO);
        }
        // Walking back and forth across the storm at a sprinter's pace (up to 0.4 block a tick), carried as it has no AI.
        if(r.zombie!=null&&r.t>=6){double x=.5+3.2*Math.sin((r.t-6)/8.0);r.zombie.refreshPositionAndAngles(x,FLOOR+1,6.5,180,0);r.zombie.setVelocity(3.2/8*Math.cos((r.t-6)/8.0),0,0);}
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("stormcaller_0_1",0));
            r.heard.clear();Aetheria.LOGGER.info("[ClassQA] FOECAST boltfollow result={}",ClassCombat.cast(p,CharacterCatalog.ability("stormcaller_0_1"),now,-1,true));
        }
        if(r.zombie!=null&&r.t>6){float h=r.zombie.getHealth();if(r.heard.isEmpty()||Float.parseFloat(r.heard.getLast())>h+.01)r.heard.add(String.valueOf(h));}
        if(++r.t<140)return;
        int struck=Math.max(0,r.heard.size()-1);
        boolean ok=struck>=3;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE boltfollow blowsLanded={} health={} verdict={}",struck,r.heard,ok?"PASS":"FAIL");
        if(r.zombie!=null)r.zombie.discard();r.zombie=null;ClassCombat.cancelActions(p);r.heard.clear();r.t=0;++r.index;
    }
    /** F2: an eruption called on a foe bursts under it where it has walked to, not on the mark it left. */
    private static final List<String[]> ERUPT=List.of(new String[]{"magmaeruption","pyromancer","pyromancer_0_1"},new String[]{"geyser","hydromancer","hydromancer_0_1"});
    private static void eruptFollow(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>=ERUPT.size()){burstFollow(server,p,r,now,i-ERUPT.size());return;}
        var c=ERUPT.get(i);
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation(c[1]));ClassCombat.cancelActions(p);p.clearStatusEffects();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;
            r.zombie=spawn(p,EntityType.ZOMBIE,.5);if(r.zombie!=null)r.zombie.refreshPositionAndAngles(.5,FLOOR+1,6.5,180,0);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,10);p.setVelocity(Vec3d.ZERO);
        }
        // From the cast on it walks sideways, carried (no AI), 0.17 block a tick: past the geyser's 2.2 m before it bursts.
        if(r.zombie!=null&&r.t>6&&r.t<40){r.zombie.refreshPositionAndAngles(r.zombie.getX()+.17,FLOOR+1,6.5,180,0);r.zombie.setVelocity(.17,0,0);}
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(c[2],0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST erupt-{} result={}",c[0],ClassCombat.cast(p,CharacterCatalog.ability(c[2]),now,-1,true));
        }
        if(++r.t<50)return;
        boolean hurt=r.zombie!=null&&r.zombie.getHealth()<HEALTH;
        if(hurt)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE erupt-{} walkedTo={} hurt={} verdict={}",c[0],r.zombie==null?null:r.zombie.getPos(),hurt,hurt?"PASS":"FAIL");
        if(r.zombie!=null)r.zombie.discard();r.zombie=null;ClassCombat.cancelActions(p);r.t=0;++r.index;
    }
    /** F2: a burst raised around its caster goes off around them after they step away, not on the spot they left. */
    private static final List<String[]> BURSTS=List.of(new String[]{"nova","mage","mage_2_1"},new String[]{"curseburst","necromancer","necromancer_1_1"},new String[]{"roots","druid","druid_0_0"});
    private static void burstFollow(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>=BURSTS.size()){burstWarn(server,p,r,now,i-BURSTS.size());return;}
        var c=BURSTS.get(i);
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation(c[1]));ClassCombat.cancelActions(p);p.clearStatusEffects();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;
            // The foe stands where the caster will step to, well outside the burst around the spot the cast was made on.
            r.zombie=spawn(p,EntityType.ZOMBIE,.5);if(r.zombie!=null)r.zombie.refreshPositionAndAngles(7.5,FLOOR+1,.5,90,0);
            p.networkHandler.requestTeleport(-1.5,FLOOR+1,.5,-90,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(c[2],0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST burst-{} result={}",c[0],ClassCombat.cast(p,CharacterCatalog.ability(c[2]),now,-1,true));
        }
        // Right after the cast, a step of six blocks towards the foe.
        if(r.t==10){p.networkHandler.requestTeleport(4.5,FLOOR+1,.5,-90,0);p.setVelocity(Vec3d.ZERO);}
        if(++r.t<60)return;
        boolean hurt=r.zombie!=null&&r.zombie.getHealth()<HEALTH;
        if(hurt)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE burst-{} hurtAfterStep={} verdict={}",c[0],hurt,hurt?"PASS":"FAIL");
        if(r.zombie!=null)r.zombie.discard();r.zombie=null;ClassCombat.cancelActions(p);p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);r.t=0;++r.index;
    }
    /** F2: the bursts raised around their caster mark a danger zone that wary creatures read, for the second before they go off. */
    private static final List<String[]> WARNED=List.of(new String[]{"wave","warrior","warrior_0_1"},new String[]{"nova","mage","mage_2_1"},new String[]{"harvest","necromancer","necromancer_2_1"},new String[]{"spearrain","lancer","lancer_1_1"});
    private static void burstWarn(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>=WARNED.size()){trapArm(server,p,r,now,i-WARNED.size());return;}
        var c=WARNED.get(i);var w=p.getServerWorld();
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation(c[1]));ClassCombat.cancelActions(p);p.clearStatusEffects();com.aetheria.util.HazardZones.clear();r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(c[2],0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST warn-{} result={}",c[0],ClassCombat.cast(p,CharacterCatalog.ability(c[2]),now,-1,true));
        }
        // Three blocks off the caster, inside the burst: is the spot marked as dangerous before it goes off?
        // (The spears fall ahead of the lancer, along the look: the first lands 2.5 blocks in front.)
        boolean ahead=c[0].equals("spearrain");
        if(r.t>6&&r.heard.isEmpty()&&com.aetheria.util.HazardZones.at(w,p.getX()+(ahead?0:3),p.getY(),p.getZ()+(ahead?2.5:0),0)!=null)r.heard.add("t"+r.t);
        if(++r.t<50)return;
        boolean ok=!r.heard.isEmpty();
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE warn-{} markedAt={} verdict={}",c[0],r.heard,ok?"PASS":"FAIL");
        r.heard.clear();ClassCombat.cancelActions(p);r.t=0;++r.index;
    }
    /** F2: a glyph laid on a foe already standing there waits half a second before it springs (not spent the instant it lands). */
    private static void trapArm(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){wallBurst(server,p,r,now,i-1);return;}
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("artificer"));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;
            r.zombie=spawn(p,EntityType.ZOMBIE,.5);if(r.zombie!=null)r.zombie.refreshPositionAndAngles(.5,FLOOR+1,2.8,180,0);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,35);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("artificer_0_0",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST traparm result={}",ClassCombat.cast(p,CharacterCatalog.ability("artificer_0_0"),now,-1,true));
        }
        if(r.zombie!=null&&r.t>6&&r.heard.isEmpty()&&r.zombie.getHealth()<HEALTH)r.heard.add(String.valueOf(r.t-6));
        if(++r.t<60)return;
        int after=r.heard.isEmpty()?-1:Integer.parseInt(r.heard.getFirst());
        boolean ok=after>=ClassCombat.TRAP_ARM;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE traparm sprungTicksAfterCast={} verdict={}",after,ok?"PASS":"FAIL");
        if(r.zombie!=null)r.zombie.discard();r.zombie=null;r.heard.clear();ClassCombat.cancelActions(p);r.t=0;++r.index;
    }
    /** F2: the Fire Orb bursts on the wall it strikes, splashing a foe that stands beside the spot without being struck itself. */
    private static void wallBurst(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){eyeFollow(server,p,r,now,i-1);return;}
        var w=p.getServerWorld();
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("mage"));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;
            for(int x=-2;x<=3;x++)for(int y=FLOOR+1;y<=FLOOR+3;y++)w.setBlockState(new net.minecraft.util.math.BlockPos(x,y,6),net.minecraft.block.Blocks.STONE.getDefaultState());
            r.zombie=spawn(p,EntityType.ZOMBIE,.5);if(r.zombie!=null)r.zombie.refreshPositionAndAngles(1.5,FLOOR+1,5.5,180,0);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,8);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("mage_0_0",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST wallburst result={}",ClassCombat.cast(p,CharacterCatalog.ability("mage_0_0"),now,-1,true));
        }
        if(++r.t<40)return;
        boolean hurt=r.zombie!=null&&r.zombie.getHealth()<HEALTH;
        if(hurt)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE wallburst splashed={} health={} verdict={}",hurt,r.zombie==null?-1:r.zombie.getHealth(),hurt?"PASS":"FAIL");
        for(int x=-2;x<=3;x++)for(int y=FLOOR+1;y<=FLOOR+3;y++)w.setBlockState(new net.minecraft.util.math.BlockPos(x,y,6),net.minecraft.block.Blocks.AIR.getDefaultState());
        if(r.zombie!=null)r.zombie.discard();r.zombie=null;ClassCombat.cancelActions(p);r.t=0;++r.index;
    }
    /** F2: the Eye of the Storm goes with the stormcaller: after a long step, its closing blast strikes a foe by the new spot. */
    private static void eyeFollow(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){shockLand(server,p,r,now,i-1);return;}
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("stormcaller"));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;
            r.zombie=spawn(p,EntityType.ZOMBIE,.5);if(r.zombie!=null)r.zombie.refreshPositionAndAngles(10.5,FLOOR+1,.5,90,0);
            p.networkHandler.requestTeleport(-.5,FLOOR+1,.5,-90,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("stormcaller_1_1",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST eyefollow result={}",ClassCombat.cast(p,CharacterCatalog.ability("stormcaller_1_1"),now,-1,true));
        }
        // A step of eight blocks towards the foe right after the cast: it then stands 3 blocks off, 11 from where the storm was raised.
        if(r.t==10){p.networkHandler.requestTeleport(7.5,FLOOR+1,.5,-90,0);p.setVelocity(Vec3d.ZERO);}
        if(++r.t<70)return;
        boolean hurt=r.zombie!=null&&r.zombie.getHealth()<HEALTH;
        if(hurt)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE eyefollow hurtAfterStep={} verdict={}",hurt,hurt?"PASS":"FAIL");
        if(r.zombie!=null)r.zombie.discard();r.zombie=null;ClassCombat.cancelActions(p);p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);r.t=0;++r.index;
    }
    /** F2: with the "Shock Trail" augment, a leap's shockwave goes off on the landing, not in mid-flight. */
    private static final List<String[]> SHOCK=List.of(new String[]{"leap","monk","monk_1_1","monk_b1_b"},new String[]{"zephyrstep","aeromancer","aeromancer_0_1","aeromancer_b0_b"});
    private static void shockLand(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>=SHOCK.size()){rockReach(server,p,r,now,i-SHOCK.size());return;}
        var c=SHOCK.get(i);
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation(c[1]));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,-10);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==2){var d=SkillDataAttachment.get(p);var nodes=new java.util.ArrayList<>(d.nodes());nodes.add(c[3]);
            SkillDataAttachment.set(p,new com.aetheria.skills.PlayerSkillData(d.skillPoints(),d.learned(),d.toggles(),d.cooldowns(),nodes));}
        if(r.t==6){
            r.refunds0=com.aetheria.util.QaCounters.get("shock_landed");r.before=com.aetheria.util.QaCounters.get("shock_airborne");
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(c[2],0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST shock-{} augmented={} result={}",c[0],CharacterService.summary(p).augmented(c[2]),ClassCombat.cast(p,CharacterCatalog.ability(c[2]),now,-1,true));
        }
        if(++r.t<200)return;
        int landed=com.aetheria.util.QaCounters.get("shock_landed")-r.refunds0,airborne=com.aetheria.util.QaCounters.get("shock_airborne")-(int)r.before;
        boolean ok=landed==1&&airborne==0;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE shock-{} landed={} airborne={} verdict={}",c[0],landed,airborne,ok?"PASS":"FAIL");
        var d=SkillDataAttachment.get(p);var nodes=new java.util.ArrayList<>(d.nodes());nodes.remove(c[3]);
        SkillDataAttachment.set(p,new com.aetheria.skills.PlayerSkillData(d.skillPoints(),d.learned(),d.toggles(),d.cooldowns(),nodes));
        ClassCombat.cancelActions(p);p.clearStatusEffects();p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);r.t=0;++r.index;
    }
    /** F2: a rock thrown at a locked foe beyond its 22 blocks falls short at the reach instead of flying on to 48. */
    private static void rockReach(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){jumpReach(server,p,r,now,i-1);return;}
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("geomancer"));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;
            r.zombie=spawn(p,EntityType.ZOMBIE,.5);if(r.zombie!=null)r.zombie.refreshPositionAndAngles(.5,FLOOR+1,36.5,180,0);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6&&r.zombie!=null){
            r.refunds0=com.aetheria.util.QaCounters.get("rock_cut");
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("geomancer_initiate",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST rockreach result={}",ClassCombat.cast(p,CharacterCatalog.ability("geomancer_initiate"),now,r.zombie.getId(),true));
        }
        if(++r.t<90)return;
        int cut=com.aetheria.util.QaCounters.get("rock_cut")-r.refunds0;boolean hurt=r.zombie!=null&&r.zombie.getHealth()<HEALTH;
        boolean ok=cut==1&&!hurt;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE rockreach cut={} farFoeHurt={} verdict={}",cut,hurt,ok?"PASS":"FAIL");
        if(r.zombie!=null)r.zombie.discard();r.zombie=null;ClassCombat.cancelActions(p);r.t=0;++r.index;
    }
    /** F2: the Dragon Leap covers its shown reach with nobody in the look, and comes down on a nearer foe that is aimed at. */
    private static void jumpReach(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>1){wallReach(server,p,r,now,i-2);return;}
        boolean aimed=i==1;
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("lancer"));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;
            if(aimed){r.zombie=spawn(p,EntityType.ZOMBIE,.5);if(r.zombie!=null)r.zombie.refreshPositionAndAngles(.5,FLOOR+1,4.5,180,0);}
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,10);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            r.before=p.getZ();
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("lancer_0_0",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST jump-{} result={}",aimed?"aimed":"open",ClassCombat.cast(p,CharacterCatalog.ability("lancer_0_0"),now,-1,true));
        }
        if(r.t>16&&r.heard.isEmpty()&&p.isOnGround())r.heard.add(String.format(java.util.Locale.ROOT,"%.2f",p.getZ()-r.before));
        if(++r.t<80)return;
        double d=r.heard.isEmpty()?-1:Double.parseDouble(r.heard.getFirst()),reach=ClassCombat.range(p,CharacterCatalog.ability("lancer_0_0"));
        boolean ok=aimed?d>=2.5&&d<=5.2:Math.abs(d-reach)<=1.2;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE jump-{} travelled={} reach={} verdict={}",aimed?"aimed":"open",d,reach,ok?"PASS":"FAIL");
        if(r.zombie!=null)r.zombie.discard();r.zombie=null;r.heard.clear();ClassCombat.cancelActions(p);p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);r.t=0;++r.index;
    }
    /** F2: the Earth Wall rises where the look meets the ground, up to its shown reach, instead of always 2.6 m off. */
    private static void wallReach(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>1){surfReach(server,p,r,now,i-2);return;}
        var w=p.getServerWorld();float pitch=i==0?20:0;
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("geomancer"));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,pitch);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("geomancer_0_0",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST wall-{} result={}",(int)pitch,ClassCombat.cast(p,CharacterCatalog.ability("geomancer_0_0"),now,-1,true));
        }
        if(++r.t<50)return;
        // The wall's middle column stands on x=0; its first block along the look (z) is where it rose.
        int at=-1;for(int z=1;z<=10&&at<0;z++)if(!w.getBlockState(new net.minecraft.util.math.BlockPos(0,FLOOR+2,z)).isAir())at=z;
        double reach=ClassCombat.range(p,CharacterCatalog.ability("geomancer_0_0")),expect=Math.min(reach,pitch>0?1.62/Math.tan(Math.toRadians(pitch)):reach);
        boolean ok=at>=0&&Math.abs(at-expect)<=1.2;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE wall-{} wallAtZ={} expected={} reach={} verdict={}",(int)pitch,at,String.format(java.util.Locale.ROOT,"%.2f",expect),reach,ok?"PASS":"FAIL");
        ClassCombat.cancelActions(p);p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);r.t=0;++r.index;
    }
    /** F2: dry, the Tide Surf covers its shown reach; turning the look mid-ride turns the crest with it. */
    private static void surfReach(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>1){prisonRing(server,p,r,now,i-2);return;}
        boolean turn=i==1;var w=p.getServerWorld();
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("hydromancer"));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;
            for(int x=-1;x<=1;x++)for(int z=4;z<=6;z++)w.setBlockState(new net.minecraft.util.math.BlockPos(x,FLOOR+2,z),net.minecraft.block.Blocks.AIR.getDefaultState());
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            r.before=p.getZ();
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("hydromancer_1_0",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST surf-{} wet={} result={}",turn?"turn":"straight",p.isTouchingWaterOrRain(),ClassCombat.cast(p,CharacterCatalog.ability("hydromancer_1_0"),now,-1,true));
        }
        // Partway through, the rider turns to face east (+x, where it had not moved before): the crest must bend that way.
        // (Turned the way the client would turn it: a look sent back to the player, so its next packets agree.)
        if(turn&&r.t>6&&r.heard.isEmpty()&&p.getZ()-r.before>2){r.heard.add("turned");p.networkHandler.requestTeleport(p.getX(),p.getY(),p.getZ(),-90,0);}
        if(++r.t<50)return;
        double along=p.getZ()-r.before,across=p.getX()-.5,reach=ClassCombat.range(p,CharacterCatalog.ability("hydromancer_1_0"));
        boolean ok=turn?!r.heard.isEmpty()&&across>1.5:Math.abs(along-reach)<=1.2;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE surf-{} along={} across={} reach={} verdict={}",turn?"turn":"straight",String.format(java.util.Locale.ROOT,"%.2f",along),String.format(java.util.Locale.ROOT,"%.2f",across),reach,ok?"PASS":"FAIL");
        r.heard.clear();ClassCombat.cancelActions(p);p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);r.t=0;++r.index;
    }
    /** F2: the Rock Prison's warning ring is drawn at the 2.6 m within which the cage follows its foe; a foe that walks 2 m inside it is still caged. */
    private static void prisonRing(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){riftBite(server,p,r,now,i-1);return;}
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("geomancer"));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;
            r.zombie=spawn(p,EntityType.ZOMBIE,.5);if(r.zombie!=null)r.zombie.refreshPositionAndAngles(.5,FLOOR+1,5.5,180,0);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,10);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            AbilityFx.qaRadiusListener=(kind,radius)->{if(kind==AbilityFx.TELEGRAPH)r.heard.add(String.format(java.util.Locale.ROOT,"%.2f",radius));};
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("geomancer_2_0",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST prisonring result={}",ClassCombat.cast(p,CharacterCatalog.ability("geomancer_2_0"),now,-1,true));
        }
        // Once warned, the foe steps 2 m aside, still inside the ring: the cage must follow and crush it there.
        if(r.t==14&&r.zombie!=null){r.before=r.zombie.getHealth();r.zombie.refreshPositionAndAngles(2.5,FLOOR+1,5.5,180,0);}
        if(++r.t<50)return;
        AbilityFx.qaRadiusListener=null;
        boolean ring=r.heard.contains(String.format(java.util.Locale.ROOT,"%.2f",ElementalAbilities.PRISON_RING)),crushed=r.zombie!=null&&r.zombie.getHealth()<r.before;
        boolean ok=ring&&crushed;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE prisonring telegraphs={} crushedAfterStep={} verdict={}",r.heard,crushed,ok?"PASS":"FAIL");
        if(r.zombie!=null)r.zombie.discard();r.zombie=null;r.heard.clear();ClassCombat.cancelActions(p);r.t=0;++r.index;
    }
    /** F2: the open rift bites a second time what still stands in it, even once a wall has come between the foe and its caster. */
    private static void riftBite(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){hiddenFlames(server,p,r,now,i-1);return;}
        var w=p.getServerWorld();
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("voidblade"));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();r.before=0;
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;
            r.zombie=spawn(p,EntityType.ZOMBIE,.5);if(r.zombie!=null)r.zombie.refreshPositionAndAngles(.5,FLOOR+1,3.5,180,0);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,10);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("voidblade_initiate",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST riftbite result={}",ClassCombat.cast(p,CharacterCatalog.ability("voidblade_initiate"),now,-1,true));
        }
        // As soon as the opening cut lands, a wall rises right in front of the knight (z 1-2), between them and the foe, before the
        // rift's second bite; the rift's middle, from which the bite is judged, lies beyond it (z about 3).
        if(r.t>6&&r.before==0&&r.zombie!=null&&r.zombie.getHealth()<HEALTH){r.before=r.zombie.getHealth();r.zombie.timeUntilRegen=0;
            for(int x=-1;x<=1;x++)for(int y=FLOOR+1;y<=FLOOR+3;y++)w.setBlockState(new net.minecraft.util.math.BlockPos(x,y,1),net.minecraft.block.Blocks.STONE.getDefaultState());}
        if(++r.t<50)return;
        boolean bitten=r.before>0&&r.zombie!=null&&r.zombie.getHealth()<r.before;
        if(bitten)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE riftbite firstCut={} afterBite={} verdict={}",r.before,r.zombie==null?-1:r.zombie.getHealth(),bitten?"PASS":"FAIL");
        for(int x=-1;x<=1;x++)for(int y=FLOOR+1;y<=FLOOR+3;y++)w.setBlockState(new net.minecraft.util.math.BlockPos(x,y,1),net.minecraft.block.Blocks.AIR.getDefaultState());
        if(r.zombie!=null)r.zombie.discard();r.zombie=null;r.before=0;ClassCombat.cancelActions(p);r.t=0;++r.index;
    }
    /** F2: Chain Combustion sets off a burning foe behind a wall too: the flames answer, not the sight. */
    private static void hiddenFlames(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){longFall(server,p,r,now,i-1);return;}
        var w=p.getServerWorld();
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("pyromancer"));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;
            for(int x=-2;x<=2;x++)for(int y=FLOOR+1;y<=FLOOR+3;y++)w.setBlockState(new net.minecraft.util.math.BlockPos(x,y,2),net.minecraft.block.Blocks.STONE.getDefaultState());
            r.zombie=spawn(p,EntityType.ZOMBIE,.5);if(r.zombie!=null)r.zombie.refreshPositionAndAngles(.5,FLOOR+1,4.5,180,0);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==4&&r.zombie!=null)r.zombie.setFireTicks(200);
        if(r.t==6){
            r.before=r.zombie==null?0:r.zombie.getHealth();
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("pyromancer_2_0",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST hiddenflames seen={} result={}",r.zombie!=null&&p.canSee(r.zombie),ClassCombat.cast(p,CharacterCatalog.ability("pyromancer_2_0"),now,-1,true));
        }
        if(++r.t<40)return;
        // The fire itself takes a little each second; the detonation takes far more than that in these 34 ticks.
        float lost=r.zombie==null?0:(float)r.before-r.zombie.getHealth();boolean ok=lost>3;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE hiddenflames lost={} verdict={}",lost,ok?"PASS":"FAIL");
        for(int x=-2;x<=2;x++)for(int y=FLOOR+1;y<=FLOOR+3;y++)w.setBlockState(new net.minecraft.util.math.BlockPos(x,y,2),net.minecraft.block.Blocks.AIR.getDefaultState());
        if(r.zombie!=null){r.zombie.extinguish();r.zombie.discard();}r.zombie=null;r.before=0;ClassCombat.cancelActions(p);r.t=0;++r.index;
    }
    /** F2: the Fire Dash's soft landing lasts until the ground is reached: off a 60-block drop, the fall still does not hurt. */
    private static void longFall(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){rallyAbsorb(server,p,r,now,i-1);return;}
        var w=p.getServerWorld();var ledge=new net.minecraft.util.math.BlockPos(0,FLOOR+59,0);
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("pyromancer"));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;
            w.setBlockState(ledge,net.minecraft.block.Blocks.STONE.getDefaultState());
            p.setHealth(p.getMaxHealth());p.networkHandler.requestTeleport(.5,FLOOR+60,.5,0,0);p.setVelocity(Vec3d.ZERO);p.fallDistance=0;
        }
        if(r.t==8){
            r.before=p.getHealth();
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("pyromancer_1_0",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST longfall result={}",ClassCombat.cast(p,CharacterCatalog.ability("pyromancer_1_0"),now,-1,true));
        }
        if(r.t>8&&r.heard.isEmpty()&&p.isOnGround()&&p.getY()<FLOOR+5)r.heard.add(String.valueOf(r.t-8));
        if(++r.t<240)return;
        float lost=(float)r.before-p.getHealth();boolean landed=!r.heard.isEmpty();boolean ok=landed&&lost<.01F&&Integer.parseInt(r.heard.getFirst())>50;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE longfall landedAfterTicks={} healthLost={} verdict={}",r.heard,lost,ok?"PASS":"FAIL");
        w.setBlockState(ledge,net.minecraft.block.Blocks.AIR.getDefaultState());
        p.setHealth(p.getMaxHealth());r.heard.clear();ClassCombat.cancelActions(p);p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);r.t=0;++r.index;
    }
    /** F2: with Persistence, the Last Breath shout grants the 4 absorption the augment promises. */
    private static void rallyAbsorb(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){broadReach(server,p,r,now,i-1);return;}
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("berserker"));ClassCombat.cancelActions(p);p.clearStatusEffects();p.setAbsorptionAmount(0);r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==2){var d=SkillDataAttachment.get(p);var nodes=new java.util.ArrayList<>(d.nodes());nodes.add("berserker_b2_b");
            SkillDataAttachment.set(p,new com.aetheria.skills.PlayerSkillData(d.skillPoints(),d.learned(),d.toggles(),d.cooldowns(),nodes));}
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("berserker_2_1",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST rallyabsorb augmented={} result={}",CharacterService.summary(p).augmented("berserker_2_1"),ClassCombat.cast(p,CharacterCatalog.ability("berserker_2_1"),now,-1,true));
        }
        if(++r.t<30)return;
        float absorbed=p.getAbsorptionAmount();boolean ok=absorbed>=3.9F;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE rallyabsorb absorption={} verdict={}",absorbed,ok?"PASS":"FAIL");
        var d=SkillDataAttachment.get(p);var nodes=new java.util.ArrayList<>(d.nodes());nodes.remove("berserker_b2_b");
        SkillDataAttachment.set(p,new com.aetheria.skills.PlayerSkillData(d.skillPoints(),d.learned(),d.toggles(),d.cooldowns(),nodes));
        p.setAbsorptionAmount(0);p.clearStatusEffects();ClassCombat.cancelActions(p);r.t=0;++r.index;
    }
    /** F2: a sword's reach meets a broad creature's body: a ravager whose middle is half a block past the reach, its flank well inside, is struck. */
    private static void broadReach(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){bandBody(server,p,r,now,i-1);return;}
        double reach=ClassCombat.range(p,CharacterCatalog.ability("warrior_initiate"));
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("warrior"));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;
            r.zombie=spawn(p,EntityType.RAVAGER,.5);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==2&&r.zombie!=null)r.zombie.refreshPositionAndAngles(.5,FLOOR+1,.5+ClassCombat.range(p,CharacterCatalog.ability("warrior_initiate"))+.5,180,0);
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("warrior_initiate",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST broadreach reach={} centreAt={} edgeAt={} result={}",reach,r.zombie==null?-1:r.zombie.getZ()-.5,r.zombie==null?-1:ClassCombat.reachTo(p.getEyePos(),r.zombie),ClassCombat.cast(p,CharacterCatalog.ability("warrior_initiate"),now,-1,true));
        }
        if(++r.t<30)return;
        boolean hurt=r.zombie!=null&&r.zombie.getHealth()<HEALTH;
        if(hurt)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE broadreach struck={} verdict={}",hurt,hurt?"PASS":"FAIL");
        if(r.zombie!=null)r.zombie.discard();r.zombie=null;ClassCombat.cancelActions(p);r.t=0;++r.index;
    }
    /** F2: the Rift Slash's band meets a body: aimed 20 degrees up, the line passes over a zombie's middle by 1.4 but its head by 0.5, and it is cut. */
    private static void bandBody(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){veilHush(server,p,r,now,i-1);return;}
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("voidblade"));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;
            r.zombie=spawn(p,EntityType.ZOMBIE,.5);if(r.zombie!=null)r.zombie.refreshPositionAndAngles(.5,FLOOR+1,3.5,180,0);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,-20);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("voidblade_initiate",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST bandbody result={}",ClassCombat.cast(p,CharacterCatalog.ability("voidblade_initiate"),now,-1,true));
        }
        if(++r.t<30)return;
        boolean hurt=r.zombie!=null&&r.zombie.getHealth()<HEALTH;
        if(hurt)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE bandbody struck={} verdict={}",hurt,hurt?"PASS":"FAIL");
        if(r.zombie!=null)r.zombie.discard();r.zombie=null;ClassCombat.cancelActions(p);p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);r.t=0;++r.index;
    }
    /** F2: inside the Veil of Silence a creature that turns back to the caster loses them on the next tick, not at the next half-second pulse. */
    private static void veilHush(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){harpoonReel(server,p,r,now,i-1);return;}
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("voidblade"));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;
            r.zombie=spawn(p,EntityType.ZOMBIE,.5);if(r.zombie!=null)r.zombie.refreshPositionAndAngles(.5,FLOOR+1,3.5,180,0);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("voidblade_2_0",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST veilhush result={}",ClassCombat.cast(p,CharacterCatalog.ability("voidblade_2_0"),now,-1,true));
        }
        // Every 3 ticks the zombie turns back to the caster; 3 ticks later it must have lost them again (with pulses only every
        // 10 ticks, most of these checks would find it still locked on).
        if(r.zombie instanceof net.minecraft.entity.mob.MobEntity mob&&r.t>=21&&r.t<=60&&(r.t-21)%3==0){
            if(r.t>21){r.heard.add(mob.getTarget()==p?"stale":"lost");}
            mob.setTarget(p);
        }
        if(++r.t<70)return;
        long stale=r.heard.stream().filter("stale"::equals).count(),lost=r.heard.stream().filter("lost"::equals).count();
        boolean ok=stale==0&&lost>=10;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE veilhush lost={} stale={} verdict={}",lost,stale,ok?"PASS":"FAIL");
        if(r.zombie!=null)r.zombie.discard();r.zombie=null;r.heard.clear();ClassCombat.cancelActions(p);p.clearStatusEffects();r.t=0;++r.index;
    }
    /** F2: the Harpoon reels a foe struck from far off all the way in, despite ground friction. The zombie keeps its AI (a mob
     *  without it ignores velocity) but is slowed to a standstill, so only the line can move it. */
    private static void harpoonReel(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){spikeJump(server,p,r,now,i-1);return;}
        double range=ClassCombat.range(p,CharacterCatalog.ability("lancer_1_0"));
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("lancer"));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;
            r.zombie=spawn(p,EntityType.ZOMBIE,.5);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==2&&r.zombie instanceof net.minecraft.entity.mob.MobEntity mob){
            ClassTestCommands.become(p,CharacterCatalog.vocation("lancer"));
            mob.refreshPositionAndAngles(.5,FLOOR+1,.5+Math.min(14,ClassCombat.range(p,CharacterCatalog.ability("lancer_1_0"))-1),180,0);
            mob.setAiDisabled(false);mob.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(StatusEffects.SLOWNESS,200,9,false,false));
        }
        if(r.zombie instanceof net.minecraft.entity.mob.MobEntity mob&&r.t>2)mob.setTarget(null);
        if(r.t==8){
            r.before=r.zombie==null?0:r.zombie.distanceTo(p);
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("lancer_1_0",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST harpoonreel range={} from={} result={}",range,r.before,ClassCombat.cast(p,CharacterCatalog.ability("lancer_1_0"),now,-1,true));
        }
        if(++r.t<70)return;
        double end=r.zombie==null?99:r.zombie.distanceTo(p);boolean ok=r.zombie!=null&&r.zombie.getHealth()<HEALTH&&end<4&&r.before>8;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE harpoonreel from={} to={} verdict={}",r.before,end,ok?"PASS":"FAIL");
        if(r.zombie!=null)r.zombie.discard();r.zombie=null;r.before=0;ClassCombat.cancelActions(p);r.t=0;++r.index;
    }
    /** F2: Frost Spikes catch a foe in the air over the line: a zombie held 1.6 m up (feet), past the old 1.3 m ball, is struck. */
    private static void spikeJump(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){geyserWater(server,p,r,now,i-1);return;}
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("cryomancer"));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;
            r.zombie=spawn(p,EntityType.ZOMBIE,.5);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);
        }
        // Held in the air above the line, as one caught mid-jump.
        if(r.zombie!=null&&r.t>=2){r.zombie.setNoGravity(true);r.zombie.refreshPositionAndAngles(.5,FLOOR+1+1.6,4.5,180,0);}
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("cryomancer_0_0",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST spikejump result={}",ClassCombat.cast(p,CharacterCatalog.ability("cryomancer_0_0"),now,-1,true));
        }
        if(++r.t<30)return;
        boolean hurt=r.zombie!=null&&r.zombie.getHealth()<HEALTH;
        if(hurt)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE spikejump struck={} verdict={}",hurt,hurt?"PASS":"FAIL");
        if(r.zombie!=null)r.zombie.discard();r.zombie=null;ClassCombat.cancelActions(p);r.t=0;++r.index;
    }
    /** F2: the Geyser's second blow still comes for a foe that will not land: one held aloft (no gravity) takes it a second into its climb. */
    private static void geyserWater(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){glideSteer(server,p,r,now,i-1);return;}
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("hydromancer"));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;
            r.zombie=spawn(p,EntityType.ZOMBIE,.5);if(r.zombie!=null){r.zombie.refreshPositionAndAngles(.5,FLOOR+1,5.5,180,0);((net.minecraft.entity.mob.MobEntity)r.zombie).setAiDisabled(false);
                r.zombie.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(StatusEffects.SLOWNESS,300,9,false,false));}
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,10);p.setVelocity(Vec3d.ZERO);
            r.before=com.aetheria.util.QaCounters.get("geyser_flyer");
        }
        if(r.zombie instanceof net.minecraft.entity.mob.MobEntity mob&&r.t>0)mob.setTarget(null);
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("hydromancer_0_1",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST geyserapex result={}",ClassCombat.cast(p,CharacterCatalog.ability("hydromancer_0_1"),now,-1,true));
        }
        // Once thrown up, it stops falling: a flyer that will never come down to the ground.
        if(r.zombie!=null&&r.t>6&&!r.zombie.hasNoGravity()&&r.zombie.getY()>FLOOR+2){r.zombie.setNoGravity(true);r.heard.add("aloft");}
        if(++r.t<90)return;
        double apex=com.aetheria.util.QaCounters.get("geyser_flyer")-r.before;boolean aloft=r.heard.contains("aloft");
        boolean ok=aloft&&apex>=1&&r.zombie!=null&&!r.zombie.isOnGround();
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE geyserapex aloft={} apexBlows={} y={} verdict={}",aloft,apex,r.zombie==null?-1:r.zombie.getY()-FLOOR,ok?"PASS":"FAIL");
        if(r.zombie!=null)r.zombie.discard();r.zombie=null;r.before=0;r.heard.clear();ClassCombat.cancelActions(p);p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);r.t=0;++r.index;
    }
    /** F2: the Zephyr Step's glide turns all the way round toward the look, and crouching brakes it. */
    private static final String[] GLIDE={"turn","brake"};
    private static void glideSteer(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>=GLIDE.length){comboHold(server,p,r,now,i-GLIDE.length);return;}
        String kind=GLIDE[i];
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("aeromancer"));ClassCombat.cancelActions(p);p.clearStatusEffects();p.setSneaking(false);r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("aeromancer_0_1",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST glide-{} result={}",kind,ClassCombat.cast(p,CharacterCatalog.ability("aeromancer_0_1"),now,-1,true));
        }
        // Turn: look back the way you came 6 ticks in. Brake: crouch 6 ticks in.
        if(r.t==12){if(kind.equals("turn")){p.setYaw(180);p.setHeadYaw(180);}else p.setSneaking(true);}
        if(r.t==30){Vec3d v=p.getVelocity();r.heard.add(String.format(java.util.Locale.ROOT,"vz=%.3f h=%.3f air=%s",v.z,Math.hypot(v.x,v.z),!p.isOnGround()));
            r.before=v.z;r.heard.add(Math.hypot(v.x,v.z)<.08?"slow":"fast");r.heard.add(p.isOnGround()?"ground":"air");}
        if(++r.t<60)return;
        boolean air=r.heard.contains("air");
        boolean ok=air&&(kind.equals("turn")?r.before<-.15:r.heard.contains("slow"));
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE glide-{} {} verdict={}",kind,r.heard,ok?"PASS":"FAIL");
        p.setSneaking(false);r.before=0;r.heard.clear();ClassCombat.cancelActions(p);p.clearStatusEffects();p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);r.t=0;++r.index;
    }
    /** F2: during the Cadence Fists' combo no other ability can start; one tick after its last blow, one can. */
    private static void comboHold(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){lanceShatter(server,p,r,now,i-1);return;}
        int last=ClassCombat.recoveryFor("flurry");
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("monk"));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);
            SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("monk_0_0",0).withCooldown("monk_initiate",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST combohold holdTicks={} result={}",last,ClassCombat.cast(p,CharacterCatalog.ability("monk_0_0"),now,-1,true));
        }
        // Just before the last blow: refused. Just after: allowed.
        if(r.t==6+last-2){ResourceService.refill(p);r.heard.add("mid="+ClassCombat.cast(p,CharacterCatalog.ability("monk_initiate"),now,-1,true));}
        if(r.t==6+last+1){ResourceService.refill(p);r.heard.add("after="+ClassCombat.cast(p,CharacterCatalog.ability("monk_initiate"),now,-1,true));}
        if(++r.t<6+last+10)return;
        boolean ok=last>com.aetheria.util.AbilityMath.recoveryTicks()&&r.heard.contains("mid=ON_COOLDOWN")&&r.heard.contains("after=OK");
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE combohold {} verdict={}",r.heard,ok?"PASS":"FAIL");
        r.heard.clear();ClassCombat.cancelActions(p);r.t=0;++r.index;
    }
    /** F2: the three Crystal Lances landing together on a chilled foe shatter it once, not by turns (three times). Counted
     *  before the Echo keystone's repeat (12 ticks after the cast), which is a volley of its own. */
    private static void lanceShatter(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){crescentTip(server,p,r,now,i-1);return;}
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("cryomancer"));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;
            r.zombie=spawn(p,EntityType.ZOMBIE,.5);if(r.zombie!=null)r.zombie.refreshPositionAndAngles(.5,FLOOR+1,2.5,180,0);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,8);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==4&&r.zombie!=null)ClassCombat.state(r.zombie,com.aetheria.util.ComboRules.State.CHILL,now);
        if(r.t==6){
            r.before=ClassCombat.debugReactions().getOrDefault("Estilhaço",0);
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("cryomancer_1_0",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST lanceshatter result={}",ClassCombat.cast(p,CharacterCatalog.ability("cryomancer_1_0"),now,-1,true));
        }
        if(r.t==6+com.aetheria.util.AbilityMath.ECHO_DELAY-1)r.heard.add(String.valueOf(ClassCombat.debugReactions().getOrDefault("Estilhaço",0)-(int)r.before));
        if(++r.t<40)return;
        int shatters=r.heard.isEmpty()?-1:Integer.parseInt(r.heard.getFirst());boolean hurt=r.zombie!=null&&r.zombie.getHealth()<HEALTH;
        boolean ok=hurt&&shatters==1;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE lanceshatter shatters={} held={} hp={} verdict={}",shatters,com.aetheria.util.QaCounters.get("reaction_held"),r.zombie==null?-1:r.zombie.getHealth(),ok?"PASS":"FAIL");
        if(r.zombie!=null)r.zombie.discard();r.zombie=null;r.before=0;r.heard.clear();ClassCombat.cancelActions(p);p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);r.t=0;++r.index;
    }
    /** F2: the wind crescent's tip cuts: a zombie whose body stands 0.8 m to the side of the line (its middle 1.1 m off) is struck. */
    private static void crescentTip(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){vacuumBreak(server,p,r,now,i-1);return;}
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("aeromancer"));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;
            r.zombie=spawn(p,EntityType.ZOMBIE,.5);if(r.zombie!=null)r.zombie.refreshPositionAndAngles(1.6,FLOOR+1,8.5,180,0);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,4);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("aeromancer_initiate",0));
            // Aimed straight down the line (no lock on the zombie), so only the crescent's width can reach it.
            Aetheria.LOGGER.info("[ClassQA] FOECAST crescenttip result={}",ClassCombat.cast(p,CharacterCatalog.ability("aeromancer_initiate"),now,-1,false));
        }
        if(++r.t<40)return;
        boolean hurt=r.zombie!=null&&r.zombie.getHealth()<HEALTH;
        if(hurt)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE crescenttip struck={} verdict={}",hurt,hurt?"PASS":"FAIL");
        if(r.zombie!=null)r.zombie.discard();r.zombie=null;ClassCombat.cancelActions(p);p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);r.t=0;++r.index;
    }
    /** F2: the Vacuum Implosion breaks off what the game's own monsters wind up: a skeleton's drawn bow, a creeper's lit fuse. */
    private static void vacuumBreak(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){petHeal(server,p,r,now,i-1);return;}
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("aeromancer"));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();
            r.zombie=spawn(p,EntityType.SKELETON,.5);r.cow=spawn(p,EntityType.CREEPER,.5);
            if(r.zombie!=null)r.zombie.refreshPositionAndAngles(-.5,FLOOR+1,6.5,180,0);if(r.cow!=null)r.cow.refreshPositionAndAngles(1.5,FLOOR+1,6.5,180,0);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,8);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==3){
            if(r.zombie!=null){r.zombie.equipStack(net.minecraft.entity.EquipmentSlot.MAINHAND,new net.minecraft.item.ItemStack(net.minecraft.item.Items.BOW));r.zombie.setCurrentHand(net.minecraft.util.Hand.MAIN_HAND);}
            if(r.cow instanceof net.minecraft.entity.mob.CreeperEntity creeper)creeper.setFuseSpeed(1);
        }
        if(r.t==6){
            r.heard.add("before:bow="+(r.zombie!=null&&r.zombie.isUsingItem())+",fuse="+(r.cow instanceof net.minecraft.entity.mob.CreeperEntity c0?c0.getFuseSpeed():0));
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("aeromancer_1_1",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST vacuumbreak result={}",ClassCombat.cast(p,CharacterCatalog.ability("aeromancer_1_1"),now,-1,false));
        }
        if(++r.t<24)return;
        boolean bowDown=r.zombie!=null&&r.zombie.isAlive()&&!r.zombie.isUsingItem();
        boolean fuseCool=r.cow instanceof net.minecraft.entity.mob.CreeperEntity creeper&&creeper.isAlive()&&creeper.getFuseSpeed()<0;
        boolean ok=r.heard.contains("before:bow=true,fuse=1")&&bowDown&&fuseCool;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE vacuumbreak {} bowDown={} fuseCooling={} verdict={}",r.heard,bowDown,fuseCool,ok?"PASS":"FAIL");
        if(r.zombie!=null)r.zombie.discard();if(r.cow!=null)r.cow.discard();r.zombie=r.cow=null;r.heard.clear();ClassCombat.cancelActions(p);p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);r.t=0;++r.index;
    }
    /** F2: the area heals reach the caster's own pet: a wounded tamed wolf beside the druid, then the hydromancer, gets health back. */
    private static final String[][] PETHEAL={{"druid","druid_2_0"},{"hydromancer","hydromancer_2_0"},{"paladin","paladin_2_0"}};
    private static void petHeal(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>=PETHEAL.length){fissureSide(server,p,r,now,i-PETHEAL.length);return;}
        var c=PETHEAL[i];var w=p.getServerWorld();
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation(c[0]));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.zombie=null;
            var wolf=EntityType.WOLF.create(w);
            if(wolf!=null){wolf.setOwner(p);wolf.setAiDisabled(true);wolf.setSilent(true);wolf.addCommandTag("classqa");wolf.refreshPositionAndAngles(1.5,FLOOR+1,1.5,0,0);w.spawnEntity(wolf);}
            r.cow=wolf;p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==4&&r.cow!=null)r.cow.setHealth(4);
        if(r.t==6){
            r.before=r.cow==null?0:r.cow.getHealth();
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(c[1],0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST petheal-{} result={}",c[0],ClassCombat.cast(p,CharacterCatalog.ability(c[1]),now,-1,true));
        }
        if(++r.t<30)return;
        float after=r.cow==null?0:r.cow.getHealth();boolean ok=r.cow!=null&&r.before>0&&after>r.before+1;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE petheal-{} wolf={}->{} verdict={}",c[0],r.before,after,ok?"PASS":"FAIL");
        if(r.cow!=null)r.cow.discard();r.cow=null;r.before=0;ClassCombat.cancelActions(p);p.clearStatusEffects();r.t=0;++r.index;
    }
    /** F2: the Seismic Fissure's band meets a body: a zombie whose middle stands 1.5 m beside the line (its body 1.2 m) is struck. */
    private static void fissureSide(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){shellLength(server,p,r,now,i-1);return;}
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("geomancer"));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;
            r.zombie=spawn(p,EntityType.ZOMBIE,.5);if(r.zombie!=null)r.zombie.refreshPositionAndAngles(2.0,FLOOR+1,4.5,180,0);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,10);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("geomancer_1_0",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST fissureside result={}",ClassCombat.cast(p,CharacterCatalog.ability("geomancer_1_0"),now,-1,false));
        }
        if(++r.t<40)return;
        boolean hurt=r.zombie!=null&&r.zombie.getHealth()<HEALTH;
        if(hurt)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE fissureside struck={} verdict={}",hurt,hurt?"PASS":"FAIL");
        if(r.zombie!=null)r.zombie.discard();r.zombie=null;ClassCombat.cancelActions(p);p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);r.t=0;++r.index;
    }
    /** F2: the Ash Mantle's and the Crystal Armour's absorption lasts exactly as long as the mantle (fire resistance) and the armour (resistance). */
    private static final String[][] SHELL={{"pyromancer","pyromancer_1_1","fire_resistance"},{"cryomancer","cryomancer_1_1","resistance"}};
    private static void shellLength(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>=SHELL.length){evenCuts(server,p,r,now,i-SHELL.length);return;}
        var c=SHELL[i];
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation(c[0]));ClassCombat.cancelActions(p);p.clearStatusEffects();p.setAbsorptionAmount(0);r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(c[1],0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST shell-{} result={}",c[0],ClassCombat.cast(p,CharacterCatalog.ability(c[1]),now,-1,true));
        }
        if(++r.t<14)return;
        var hearts=p.getStatusEffect(StatusEffects.ABSORPTION);var shell=p.getStatusEffect(c[2].equals("resistance")?StatusEffects.RESISTANCE:StatusEffects.FIRE_RESISTANCE);
        int h=hearts==null?-1:hearts.getDuration(),m=shell==null?-2:shell.getDuration();boolean ok=h>0&&Math.abs(h-m)<=1&&p.getAbsorptionAmount()>0;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE shell-{} absorption={} shell={} hearts={} verdict={}",c[0],h,m,p.getAbsorptionAmount(),ok?"PASS":"FAIL");
        p.clearStatusEffects();p.setAbsorptionAmount(0);ClassCombat.cancelActions(p);r.t=0;++r.index;
    }
    /** F2: the Blade Dance's three cuts weigh the same with a high attribute (the 2nd and 3rd used to keep the whole bonus). */
    private static void evenCuts(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){needleSpeed(server,p,r,now,i-1);return;}
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("assassin"));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();
            var st=com.aetheria.stats.StatsAttachment.get(p);r.heard.add("stats:"+st.dexterity());
            com.aetheria.stats.StatsAttachment.set(p,new com.aetheria.stats.PlayerStats(st.strength(),st.vitality(),30,st.arcane(),st.luck(),st.level(),st.xp(),st.statPoints(),st.skillPoints()));
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;
            r.zombie=spawn(p,EntityType.ZOMBIE,.5);if(r.zombie!=null)r.zombie.refreshPositionAndAngles(.5,FLOOR+1,2.5,180,0);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,10);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            r.before=r.zombie==null?0:r.zombie.getHealth();
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("assassin_2_1",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST evencuts result={}",ClassCombat.cast(p,CharacterCatalog.ability("assassin_2_1"),now,-1,false));
        }
        if(r.t>6&&r.zombie!=null){float hp=r.zombie.getHealth();if(hp<r.before-.001){r.heard.add(String.format(java.util.Locale.ROOT,"%.3f",r.before-hp));r.before=hp;}}
        if(++r.t<40)return;
        var cuts=r.heard.stream().filter(h->!h.startsWith("stats:")).map(Double::parseDouble).toList();
        boolean ok=cuts.size()==3&&Math.abs(cuts.get(1)-cuts.get(0))<.05&&Math.abs(cuts.get(2)-cuts.get(0))<.05;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE evencuts cuts={} verdict={}",r.heard,ok?"PASS":"FAIL");
        var st=com.aetheria.stats.StatsAttachment.get(p);int dex=Integer.parseInt(r.heard.getFirst().substring(6));
        com.aetheria.stats.StatsAttachment.set(p,new com.aetheria.stats.PlayerStats(st.strength(),st.vitality(),dex,st.arcane(),st.luck(),st.level(),st.xp(),st.statPoints(),st.skillPoints()));
        if(r.zombie!=null)r.zombie.discard();r.zombie=null;r.before=0;r.heard.clear();ClassCombat.cancelActions(p);p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);r.t=0;++r.index;
    }
    /** F2: the needles (the chronomancer's and the assassin's poison needle) fly as fast as arrows, 1.5 blocks a tick. */
    private static final String[][] NEEDLE={{"chronomancer","chronomancer_initiate"},{"assassin","assassin_1_0"},{"ranger","ranger_initiate"}};
    private static void needleSpeed(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>=NEEDLE.length){lullabySleep(server,p,r,now,i-NEEDLE.length);return;}
        var c=NEEDLE[i];
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation(c[0]));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(c[1],0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST needle-{} result={}",c[0],ClassCombat.cast(p,CharacterCatalog.ability(c[1]),now,-1,false));
        }
        if(r.t>6&&r.heard.isEmpty())for(var shot:ClassCombat.SHOTS)if(shot.player().equals(p.getUuid())&&shot.skill().id().equals(c[1])){r.heard.add(String.format(java.util.Locale.ROOT,"%.2f",shot.velocity().length()));break;}
        if(++r.t<30)return;
        boolean ok=!r.heard.isEmpty()&&Math.abs(Double.parseDouble(r.heard.getFirst())-1.5)<.01;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE needle-{} speed={} verdict={}",c[0],r.heard,ok?"PASS":"FAIL");
        r.heard.clear();ClassCombat.cancelActions(p);r.t=0;++r.index;
    }
    /** F2: the Lullaby's sleep holds: past 2.5 s a zombie turned on the bard loses it again every time; a blow wakes it, and then it keeps its target. */
    private static void lullabySleep(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){markShown(server,p,r,now,i-1);return;}
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("bard"));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;
            r.zombie=spawn(p,EntityType.ZOMBIE,.5);if(r.zombie instanceof net.minecraft.entity.mob.MobEntity mob){mob.refreshPositionAndAngles(.5,FLOOR+1,3.5,180,0);mob.setAiDisabled(false);}
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("bard_1_1",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST lullaby result={}",ClassCombat.cast(p,CharacterCatalog.ability("bard_1_1"),now,-1,false));
        }
        if(r.zombie instanceof net.minecraft.entity.mob.MobEntity mob){
            // Asleep (from 2.5 s in): every 3 ticks it is turned on the bard and must have dropped it 3 ticks later.
            if(r.t>=66&&r.t<=90&&(r.t-66)%3==0){if(r.t>66)r.heard.add(mob.getTarget()==p?"stale":"slept");mob.setTarget(p);}
            if(r.t==92){mob.setTarget(null);r.zombie.damage(p.getDamageSources().playerAttack(p),1);mob.setTarget(p);}
            if(r.t==97)r.heard.add(mob.getTarget()==p?"awake":"still-asleep");
        }
        if(++r.t<100)return;
        long slept=r.heard.stream().filter("slept"::equals).count(),stale=r.heard.stream().filter("stale"::equals).count();
        boolean ok=slept>=6&&stale==0&&r.heard.contains("awake");
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE lullaby slept={} stale={} woke={} verdict={}",slept,stale,r.heard.contains("awake"),ok?"PASS":"FAIL");
        if(r.zombie!=null)r.zombie.discard();r.zombie=null;r.heard.clear();ClassCombat.cancelActions(p);p.clearStatusEffects();r.t=0;++r.index;
    }
    /** F2: the necromancer's curse mark shows on its target: sparks over the head, shown several times while it lasts. */
    private static void markShown(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){catalystBack(server,p,r,now,i-1);return;}
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("necromancer"));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;
            r.zombie=spawn(p,EntityType.ZOMBIE,.5);if(r.zombie!=null)r.zombie.refreshPositionAndAngles(.5,FLOOR+1,4.5,180,0);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,10);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==6){
            r.before=com.aetheria.util.QaCounters.get("mark_shown");
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("necromancer_1_0",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST markshown result={}",ClassCombat.cast(p,CharacterCatalog.ability("necromancer_1_0"),now,-1,true));
        }
        if(++r.t<60)return;
        double shown=com.aetheria.util.QaCounters.get("mark_shown")-r.before;boolean ok=shown>=3;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE markshown shown={} verdict={}",shown,ok?"PASS":"FAIL");
        if(r.zombie!=null)r.zombie.discard();r.zombie=null;r.before=0;ClassCombat.cancelActions(p);p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);r.t=0;++r.index;
    }
    /** F2: a Catalyst charge comes back when the cast that took it comes to nothing (here: the alchemist leaves the world mid-windup). */
    private static net.minecraft.server.world.ServerWorld HOME;
    private static void catalystBack(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){healWall(server,p,r,now,i-1);return;}
        if(r.t==0){
            ClassTestCommands.become(p,CharacterCatalog.vocation("alchemist"));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);
        }
        if(r.t==4){ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("alchemist_2_1",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST catalyst result={}",ClassCombat.cast(p,CharacterCatalog.ability("alchemist_2_1"),now,-1,false));}
        if(r.t==12){r.heard.add("ready="+ClassAbilities.catalystCharges(p));
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("alchemist_0_0",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST catalyst-pool result={}",ClassCombat.cast(p,CharacterCatalog.ability("alchemist_0_0"),now,-1,false));
            r.heard.add("spent="+ClassAbilities.catalystCharges(p));
            HOME=p.getServerWorld();var nether=server.getWorld(net.minecraft.world.World.NETHER);if(nether!=null)p.teleport(nether,.5,100,.5,java.util.Set.of(),0,0);}
        if(r.t==20){r.heard.add("back="+ClassAbilities.catalystCharges(p));p.teleport(HOME==null?server.getOverworld():HOME,.5,FLOOR+1,.5,java.util.Set.of(),0,0);HOME=null;}
        if(++r.t<30)return;
        boolean ok=r.heard.contains("ready=2")&&r.heard.contains("spent=1")&&r.heard.contains("back=2");
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE catalyst charges={} verdict={}",r.heard,ok?"PASS":"FAIL");
        r.heard.clear();ClassCombat.cancelActions(p);p.clearStatusEffects();p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);r.t=0;++r.index;
    }
    /** F2: the Ballad's and the Elixir's heal stops at walls: an ally counts only with a clear line from the song (or the drinker); the caster always counts. */
    private static void healWall(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){noSigil(server,p,r,now,i-1);return;}
        if(r.t==0){ClassTestCommands.become(p,CharacterCatalog.vocation("bard"));ClassCombat.cancelActions(p);r.heard.clear();p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;r.zombie=spawn(p,EntityType.ZOMBIE,.5);if(r.zombie!=null)r.zombie.refreshPositionAndAngles(.5,FLOOR+1,4.5,180,0);}
        if(++r.t<6)return;
        var w=p.getServerWorld();var from=p.getEyePos();
        boolean open=r.zombie!=null&&ClassCombat.clearLine(p,from,r.zombie);
        for(int x=-2;x<=2;x++)for(int y=1;y<=3;y++)w.setBlockState(new net.minecraft.util.math.BlockPos(x,FLOOR+y,2),net.minecraft.block.Blocks.STONE.getDefaultState());
        boolean walled=r.zombie!=null&&!ClassCombat.clearLine(p,from,r.zombie);
        boolean self=ClassCombat.alliesInView(p,new Vec3d(.5,FLOOR+1.6,6.5),p.getPos(),8).contains(p);
        for(int x=-2;x<=2;x++)for(int y=1;y<=3;y++)w.setBlockState(new net.minecraft.util.math.BlockPos(x,FLOOR+y,2),net.minecraft.block.Blocks.AIR.getDefaultState());
        boolean ok=open&&walled&&self;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE healwall open={} walled={} casterStill={} verdict={}",open,walled,self,ok?"PASS":"FAIL");
        if(r.zombie!=null)r.zombie.discard();r.zombie=null;r.t=0;++r.index;
    }
    /** F2: Bonebreaker (a heavy weapon blow) and the basic strike draw no rune circle; Bastion Shout (a war cry of the same heavy family) still does. */
    private static final String[][] SIGIL={{"berserker_1_0","0"},{"berserker_initiate","0"},{"warrior_2_1","1"}};
    private static void noSigil(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>=SIGIL.length){executeCue(server,p,r,now,i-SIGIL.length);return;}
        var c=SIGIL[i];
        if(r.t==0){ClassTestCommands.become(p,CharacterCatalog.vocation(c[0].substring(0,c[0].indexOf('_'))));ClassCombat.cancelActions(p);r.heard.clear();p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);}
        if(r.t==4){r.before=com.aetheria.util.QaCounters.get("cast_sigil");ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(c[0],0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST sigil-{} result={}",c[0],ClassCombat.cast(p,CharacterCatalog.ability(c[0]),now,-1,false));}
        if(++r.t<8)return;
        double drawn=com.aetheria.util.QaCounters.get("cast_sigil")-r.before;boolean ok=drawn==Integer.parseInt(c[1]);
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE sigil-{} drawn={} expected={} verdict={}",c[0],drawn,c[1],ok?"PASS":"FAIL");
        ClassCombat.cancelActions(p);p.clearStatusEffects();r.before=0;r.t=0;++r.index;
    }
    /** F2: Red Momentum's killing blow (below 35% health) is told apart: its cue plays on a weak foe and not on a whole one. */
    private static final float[] CUE={.3F,1F};
    private static void executeCue(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>=CUE.length){failedCooldown(server,p,r,now,i-CUE.length);return;}
        if(r.t==0){ClassTestCommands.become(p,CharacterCatalog.vocation("berserker"));ClassCombat.cancelActions(p);r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;
            r.zombie=spawn(p,EntityType.ZOMBIE,.5);if(r.zombie!=null){r.zombie.refreshPositionAndAngles(.5,FLOOR+1,2.2,180,0);r.zombie.setHealth(r.zombie.getMaxHealth()*CUE[i]);}
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,10);p.setVelocity(Vec3d.ZERO);}
        if(r.t==6){r.before=com.aetheria.util.QaCounters.get("execute_cue");ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("berserker_0_1",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST cue result={}",ClassCombat.cast(p,CharacterCatalog.ability("berserker_0_1"),now,-1,false));}
        if(++r.t<24)return;
        double cues=com.aetheria.util.QaCounters.get("execute_cue")-r.before;boolean ok=CUE[i]<.35F?cues>=1:cues==0;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE cue health={} cues={} verdict={}",CUE[i],cues,ok?"PASS":"FAIL");
        if(r.zombie!=null)r.zombie.discard();r.zombie=null;r.before=0;ClassCombat.cancelActions(p);p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);r.t=0;++r.index;
    }
    /** F2: a cast that finds nothing to strike returns half its cost and leaves a 2 s cooldown, not the whole one. */
    private static final String[][] FAILCD={{"necromancer","necromancer_2_0"},{"pyromancer","pyromancer_2_0"}};
    private static void failedCooldown(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>=FAILCD.length){waveFront(server,p,r,now,i-FAILCD.length);return;}
        var c=FAILCD[i];
        if(r.t==0){ClassTestCommands.become(p,CharacterCatalog.vocation(c[0]));ClassCombat.cancelActions(p);r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);}
        if(r.t==4){ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(c[1],0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST failcd-{} result={}",c[0],ClassCombat.cast(p,CharacterCatalog.ability(c[1]),now,-1,false));}
        if(++r.t<20)return;
        long left=SkillDataAttachment.get(p).remainingCooldown(c[1],p.getServerWorld().getTime());boolean ok=left>0&&left<=com.aetheria.util.AbilityMath.FAILED_COOLDOWN;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE failcd-{} left={} verdict={}",c[0],left,ok?"PASS":"FAIL");
        ClassCombat.cancelActions(p);r.t=0;++r.index;
    }
    /** F2: Iron Quake rolls out: a foe 2 blocks away is struck before one 5 blocks away, and both are struck. */
    private static LivingEntity farFoe;private static long nearAt,farAt;private static float nearHp,farHp;
    private static void waveFront(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){wardLine(server,p,r,now,i-1);return;}
        if(r.t==0){ClassTestCommands.become(p,CharacterCatalog.vocation("warrior"));ClassCombat.cancelActions(p);r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();if(farFoe!=null)farFoe.discard();r.cow=null;
            r.zombie=spawn(p,EntityType.ZOMBIE,.5);farFoe=spawn(p,EntityType.ZOMBIE,.5);
            if(r.zombie!=null)r.zombie.refreshPositionAndAngles(.5,FLOOR+1,2.5,180,0);if(farFoe!=null)farFoe.refreshPositionAndAngles(.5,FLOOR+1,-4.5,0,0);
            nearAt=farAt=-1;p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);}
        if(r.t==6){nearHp=r.zombie==null?0:r.zombie.getHealth();farHp=farFoe==null?0:farFoe.getHealth();ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("warrior_0_1",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST wavefront result={}",ClassCombat.cast(p,CharacterCatalog.ability("warrior_0_1"),now,-1,false));}
        if(r.t>6){if(nearAt<0&&r.zombie!=null&&r.zombie.getHealth()<nearHp-.01)nearAt=r.t;if(farAt<0&&farFoe!=null&&farFoe.getHealth()<farHp-.01)farAt=r.t;}
        if(++r.t<60)return;
        boolean ok=nearAt>0&&farAt>0&&nearAt<farAt;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE wavefront near={} far={} verdict={}",nearAt,farAt,ok?"PASS":"FAIL");
        if(r.zombie!=null)r.zombie.discard();if(farFoe!=null)farFoe.discard();r.zombie=null;farFoe=null;ClassCombat.cancelActions(p);r.t=0;++r.index;
    }
    /** F2: Sanctuary of Light heals an ally beside it whom the paladin, behind a wall, cannot see: the line runs from the sanctuary. */
    private static boolean sawWolf;
    private static void wardLine(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){drainShown(server,p,r,now,i-1);return;}
        var w=p.getServerWorld();
        if(r.t==0){ClassTestCommands.become(p,CharacterCatalog.vocation("paladin"));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.zombie=null;
            var wolf=EntityType.WOLF.create(w);
            if(wolf!=null){wolf.setOwner(p);wolf.setAiDisabled(true);wolf.setSilent(true);wolf.addCommandTag("classqa");wolf.refreshPositionAndAngles(2.5,FLOOR+1,.5,0,0);w.spawnEntity(wolf);}
            r.cow=wolf;p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);}
        if(r.t==4&&r.cow!=null)r.cow.setHealth(4);
        if(r.t==6){ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("paladin_0_1",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST wardline result={}",ClassCombat.cast(p,CharacterCatalog.ability("paladin_0_1"),now,-1,false));}
        if(r.t==20){for(int z=-2;z<=2;z++)for(int y=1;y<=3;y++)w.setBlockState(new net.minecraft.util.math.BlockPos(-2,FLOOR+y,z),net.minecraft.block.Blocks.STONE.getDefaultState());
            p.networkHandler.requestTeleport(-3.5,FLOOR+1,.5,-90,0);p.setVelocity(Vec3d.ZERO);r.before=r.cow==null?0:r.cow.getHealth();}
        if(r.t==24)sawWolf=r.cow!=null&&p.canSee(r.cow);
        if(++r.t<75)return;
        float after=r.cow==null?0:r.cow.getHealth();boolean ok=!sawWolf&&after>r.before+.5F;
        for(int z=-2;z<=2;z++)for(int y=1;y<=3;y++)w.setBlockState(new net.minecraft.util.math.BlockPos(-2,FLOOR+y,z),net.minecraft.block.Blocks.AIR.getDefaultState());
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE wardline paladinSaw={} wolf {}->{} verdict={}",sawWolf,r.before,after,ok?"PASS":"FAIL");
        if(r.cow!=null)r.cow.discard();r.cow=null;r.before=0;ClassCombat.cancelActions(p);p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);r.t=0;++r.index;
    }
    /** F2: the necromancer's basic drain is seen when it heals: one thread back to the caster for the one heal. */
    private static void drainShown(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){wallRecall(server,p,r,now,i-1);return;}
        if(r.t==0){ClassTestCommands.become(p,CharacterCatalog.vocation("necromancer"));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;
            r.zombie=spawn(p,EntityType.ZOMBIE,.5);if(r.zombie!=null)r.zombie.refreshPositionAndAngles(.5,FLOOR+1,5.5,180,0);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,10);p.setVelocity(Vec3d.ZERO);}
        if(r.t==4)p.setHealth(10);
        if(r.t==6){r.before=com.aetheria.util.QaCounters.get("drain_shown");ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("necromancer_initiate",0));
            r.heard.add(String.format(java.util.Locale.ROOT,"%.2f",p.getHealth()));
            Aetheria.LOGGER.info("[ClassQA] FOECAST drain result={}",ClassCombat.cast(p,CharacterCatalog.ability("necromancer_initiate"),now,-1,true));}
        if(++r.t<40)return;
        double shown=com.aetheria.util.QaCounters.get("drain_shown")-r.before;float hp=p.getHealth();boolean ok=shown==1&&hp>Float.parseFloat(r.heard.getFirst());
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE drain shown={} health {}->{} verdict={}",shown,r.heard.getFirst(),hp,ok?"PASS":"FAIL");
        p.setHealth(p.getMaxHealth());if(r.zombie!=null)r.zombie.discard();r.zombie=null;r.before=0;r.heard.clear();ClassCombat.cancelActions(p);p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);r.t=0;++r.index;
    }
    /** F2: crouching when the Earth Wall is cast is enough to recall it (standing up during the windup changes nothing), and half the cost comes back. */
    private static double manaBefore;
    private static void wallRecall(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){crystalLook(server,p,r,now,i-1);return;}
        if(r.t==0){ClassTestCommands.become(p,CharacterCatalog.vocation("geomancer"));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=r.zombie=null;p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);}
        var wall=CharacterCatalog.ability("geomancer_0_0");
        if(r.t==4){ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("geomancer_0_0",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST wall-raise result={}",ClassCombat.cast(p,wall,now,-1,false));}
        if(r.t==30){r.before=com.aetheria.util.QaCounters.get("wall_recalled");ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("geomancer_0_0",0));
            manaBefore=com.aetheria.resources.ResourcesAttachment.get(p).mana();p.setSneaking(true);
            Aetheria.LOGGER.info("[ClassQA] FOECAST wall-recall result={}",ClassCombat.cast(p,wall,now,-1,false));p.setSneaking(false);}
        if(r.t>30&&r.t<45)p.setSneaking(false);
        if(++r.t<50)return;
        double recalled=com.aetheria.util.QaCounters.get("wall_recalled")-r.before,mana=com.aetheria.resources.ResourcesAttachment.get(p).mana();
        boolean ok=recalled==1&&mana>=manaBefore-wall.cost()*.5-.1;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE wallrecall recalled={} mana {}->{} cost={} verdict={}",recalled,manaBefore,mana,wall.cost(),ok?"PASS":"FAIL");
        ClassCombat.cancelActions(p);r.before=0;r.t=0;++r.index;
    }
    /** F2: the mage's Crystal Prison bursts in ice (its frost sound and snow), the druid's Ancient Roots, the same effect, does not. */
    private static final String[][] CRYSTAL={{"mage","mage_1_1","1"},{"druid","druid_0_0","0"}};
    private static void crystalLook(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>=CRYSTAL.length){pillarCrouch(server,p,r,now,i-CRYSTAL.length);return;}
        var c=CRYSTAL[i];
        if(r.t==0){ClassTestCommands.become(p,CharacterCatalog.vocation(c[0]));ClassCombat.cancelActions(p);r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;r.zombie=spawn(p,EntityType.ZOMBIE,.5);if(r.zombie!=null)r.zombie.refreshPositionAndAngles(.5,FLOOR+1,2.5,180,0);
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);}
        if(r.t==4){r.before=com.aetheria.util.QaCounters.get("crystal_burst");ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(c[1],0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST crystal-{} result={}",c[0],ClassCombat.cast(p,CharacterCatalog.ability(c[1]),now,-1,false));}
        if(++r.t<50)return;
        double bursts=com.aetheria.util.QaCounters.get("crystal_burst")-r.before;boolean ok=bursts==Integer.parseInt(c[2]);
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE crystal-{} bursts={} expected={} verdict={}",c[0],bursts,c[2],ok?"PASS":"FAIL");
        if(r.zombie!=null)r.zombie.discard();r.zombie=null;r.before=0;ClassCombat.cancelActions(p);r.t=0;++r.index;
    }
    /** F2: crouched with a foe in the aim, the Tectonic Pillar strikes the foe; crouched with no one aimed at, it rises under the caster. */
    private static void pillarCrouch(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>1){rootsWarning(server,p,r,now,i-2);return;}
        boolean foe=i==0;
        if(r.t==0){ClassTestCommands.become(p,CharacterCatalog.vocation("geomancer"));ClassCombat.cancelActions(p);p.clearStatusEffects();r.heard.clear();
            if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();r.cow=null;r.zombie=null;
            p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);p.setVelocity(Vec3d.ZERO);
            if(foe){r.zombie=spawn(p,EntityType.ZOMBIE,.5);if(r.zombie!=null)r.zombie.refreshPositionAndAngles(.5,FLOOR+1,4.5,180,0);}}
        if(r.t==6){r.before=com.aetheria.util.QaCounters.get("pillar_aimed");manaBefore=com.aetheria.util.QaCounters.get("pillar_self");
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("geomancer_0_1",0));
            p.setPitch(0);p.setSneaking(true);Aetheria.LOGGER.info("[ClassQA] FOECAST pillar-crouch-{} result={}",foe?"foe":"none",ClassCombat.cast(p,CharacterCatalog.ability("geomancer_0_1"),now,-1,false));}
        if(r.t>6&&r.t<40)p.setSneaking(r.t<8);
        if(++r.t<50)return;
        double aimed=com.aetheria.util.QaCounters.get("pillar_aimed")-r.before,self=com.aetheria.util.QaCounters.get("pillar_self")-manaBefore;
        boolean ok=foe?aimed==1&&self==0:aimed==0&&self==1;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE pillarcrouch-{} aimed={} self={} verdict={}",foe?"foe":"none",aimed,self,ok?"PASS":"FAIL");
        p.setSneaking(false);if(r.zombie!=null)r.zombie.discard();r.zombie=null;ClassCombat.cancelActions(p);r.before=0;manaBefore=0;r.t=0;++r.index;
    }
    /** F2: during the second before the roots close, their edge is drawn three times. */
    private static void rootsWarning(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){workshopMarker(server,p,r,now,i-1);return;}
        if(r.t==0){ClassTestCommands.become(p,CharacterCatalog.vocation("mage"));ClassCombat.cancelActions(p);r.heard.clear();p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);}
        if(r.t==4){r.before=com.aetheria.util.QaCounters.get("roots_warning");ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("mage_1_1",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST roots-warning result={}",ClassCombat.cast(p,CharacterCatalog.ability("mage_1_1"),now,-1,false));}
        if(++r.t<50)return;
        double shown=com.aetheria.util.QaCounters.get("roots_warning")-r.before;boolean ok=shown==3;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE rootswarning shown={} verdict={}",shown,ok?"PASS":"FAIL");
        ClassCombat.cancelActions(p);r.before=0;r.t=0;++r.index;
    }
    /** F2: the Field Workshop's centre is marked every half second while it stands. */
    private static void workshopMarker(MinecraftServer server,ServerPlayerEntity p,Run r,long now,int i){
        if(i>0){summary(server,r);return;}
        if(r.t==0){ClassTestCommands.become(p,CharacterCatalog.vocation("artificer"));ClassCombat.cancelActions(p);r.heard.clear();p.networkHandler.requestTeleport(.5,FLOOR+1,.5,0,0);}
        if(r.t==4){r.before=com.aetheria.util.QaCounters.get("workshop_marker");ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown("artificer_2_1",0));
            Aetheria.LOGGER.info("[ClassQA] FOECAST workshop result={}",ClassCombat.cast(p,CharacterCatalog.ability("artificer_2_1"),now,-1,false));}
        if(r.t==60)p.networkHandler.requestTeleport(10.5,FLOOR+1,.5,0,0); // walking away does not take the marker with you
        if(++r.t<100)return;
        double shown=com.aetheria.util.QaCounters.get("workshop_marker")-r.before;boolean ok=shown>=8;
        if(ok)r.pass++;else r.fail++;
        Aetheria.LOGGER.info("[ClassQA] FOE workshopmarker shown={} verdict={}",shown,ok?"PASS":"FAIL");
        ClassCombat.cancelActions(p);r.before=0;r.t=0;++r.index;
    }
    private static void summary(MinecraftServer server,Run r){
        Aetheria.LOGGER.info("[ClassQA] FOENOTE summary index={} t={}",r.index,r.t);
        Aetheria.LOGGER.info("[ClassQA] FOESUMMARY pass={} fail={} verdict={}",r.pass,r.fail,r.fail==0?"PASS":"FAIL");
        finish(server,r);
    }
    /** Whether the ability reached this creature: weakened, hurt, or made to hunt the caster. */
    private static boolean touched(String kind,LivingEntity e,ServerPlayerEntity p){
        return switch(kind){
            case "rally"->e.hasStatusEffect(StatusEffects.WEAKNESS);
            case "guard"->e instanceof MobEntity mob&&mob.getTarget()==p;
            default->e.getHealth()<HEALTH;
        };
    }
    private static void finish(MinecraftServer server,Run r){
        com.aetheria.registry.ModSounds.qaListener=null;com.aetheria.registry.ModSounds.qaPitchListener=null;AbilityFx.qaListener=null;ClassCombat.qaRangeListener=null;AbilityFx.qaRadiusListener=null;AbilityFx.qaPlaceListener=null;BAND.forEach(LivingEntity::discard);BAND.clear();if(r.cow!=null)r.cow.discard();if(r.zombie!=null)r.zombie.discard();run=null;Aetheria.LOGGER.info("[ClassQA] FOEDONE");
        if(r.stop)server.stop(false);
    }
    private FoeTest(){}
}
