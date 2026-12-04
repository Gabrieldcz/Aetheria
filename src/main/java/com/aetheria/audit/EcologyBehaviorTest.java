package com.aetheria.audit;

import com.aetheria.wildlife.*;
import com.google.gson.GsonBuilder;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.*;
import net.minecraft.entity.*;
import net.minecraft.entity.mob.PillagerEntity;
import net.minecraft.item.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.math.*;
import net.minecraft.world.GameMode;
import java.nio.file.*;
import java.util.*;

/** Ticks e interações nativos de entidades em cercados de teste descartáveis de água/lava/terra. */
public final class EcologyBehaviorTest {
    private static ServerWorld world;private static ServerPlayerEntity player;private static long started;
    private static final Map<String,String> RESULTS=new LinkedHashMap<>();
    private static final List<AetherCreatureEntity> WATER=new ArrayList<>(),LAVA=new ArrayList<>();
    private static final Map<String,Vec3d> ORIGINAL=new HashMap<>();
    private static AetherCreatureEntity whale,tiger,platypus;private static PillagerEntity target;private static float health;private static int windup;private static long combatStart=-1;
    private static float whaleHealth;
    private static void check(boolean pass,String name){RESULTS.put(name,pass?"pass":"FAIL");save();if(!pass){started=-1;setArenaChunksForced(false);throw new IllegalStateException(name);}}
    private static void save(){try{var p=Path.of("../docs/runtime-audit/ecology-behavior-test.json");Files.createDirectories(p.toAbsolutePath().getParent());Files.writeString(p,new GsonBuilder().setPrettyPrinting().create().toJson(RESULTS));}catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}}
    private static void setArenaChunksForced(boolean forced){if(world==null)return;for(int x=200>>4;x<=250>>4;x++)for(int z=5>>4;z<=33>>4;z++)world.setChunkForced(x,z,forced);}
    private static AetherCreatureEntity spawn(String id,double x,double y,double z){
        var e=CreatureCatalog.TYPES.get(id).create(world);e.refreshPositionAndAngles(x,y,z,0,0);e.initialize(world,world.getLocalDifficulty(e.getBlockPos()),SpawnReason.COMMAND,null);e.setPersistent();if(!world.spawnEntity(e))throw new IllegalStateException("Could not add QA actor "+id);return e;
    }
    private static void verifyMilestoneRewards(ServerPlayerEntity p){
        int[] thresholds={5,15,30,60,100};String[][] rewards={{"trail_ration","3","silver_salve","2"},{"herbal_antidote","2","owlsight_draught","1"},{"pathfinder_compass","1","moon_draught","2"},{"gill_charm","1","cinder_draught","2"},{"moonblade","1","amber_draught","2"}};
        var ids=CreatureCatalog.SPECS.stream().map(CreatureCatalog.Spec::id).toList();var saved=FieldJournal.get(p);
        for(int tier=0;tier<thresholds.length;tier++){
            int threshold=thresholds[tier];p.setAttached(FieldJournal.NOTES,new FieldNotes(new HashSet<>(ids.subList(0,threshold-1)),Set.of(),Map.of(),tier));
            var first=ids.get(threshold-1);var itemA=net.minecraft.registry.Registries.ITEM.get(net.minecraft.util.Identifier.of("aetheria",rewards[tier][0]));var itemB=net.minecraft.registry.Registries.ITEM.get(net.minecraft.util.Identifier.of("aetheria",rewards[tier][2]));
            int beforeA=p.getInventory().count(itemA),beforeB=p.getInventory().count(itemB);
            FieldJournal.observe(p,first,false);
            check(FieldJournal.get(p).rewards()==tier+1,"field_milestone_"+threshold+"_claimed");
            check(p.getInventory().count(itemA)==beforeA+Integer.parseInt(rewards[tier][1])&&p.getInventory().count(itemB)==beforeB+Integer.parseInt(rewards[tier][3]),"field_milestone_"+threshold+"_delivered");
            FieldJournal.observe(p,first,false);
            check(p.getInventory().count(itemA)==beforeA+Integer.parseInt(rewards[tier][1])&&p.getInventory().count(itemB)==beforeB+Integer.parseInt(rewards[tier][3]),"field_milestone_"+threshold+"_not_duplicated");
        }
        p.setAttached(FieldJournal.NOTES,FieldNotes.empty());FieldJournal.sync(p);
    }
    private static void tank(int x,int width,int depth,BlockState fluid){
        for(var p:BlockPos.iterate(x,100,0,x+width,100+depth,18)){
            boolean wall=p.getX()==x||p.getX()==x+width||p.getZ()==0||p.getZ()==18||p.getY()==100;
            world.getChunk(p);world.setBlockState(p,wall?Blocks.GLASS.getDefaultState():fluid,3);
        }
    }
    public static void start(ServerPlayerEntity p){
        player=p;world=p.getServerWorld();started=-1;combatStart=-1;RESULTS.clear();WATER.clear();LAVA.clear();ORIGINAL.clear();
        // Teleportes não tornam chunks remotos entity-ticking na hora em todo servidor.
        // Mantém ativa só esta pequena arena descartável de QA até as checagens de comportamento terminarem.
        setArenaChunksForced(true);
        p.setAttached(FieldJournal.NOTES,FieldNotes.empty());FieldJournal.sync(p);verifyMilestoneRewards(p);
        for(var old:world.getEntitiesByClass(Entity.class,new Box(199,99,-1,258,114,49),e->e instanceof AetherCreatureEntity||e instanceof PillagerEntity))old.discard();
        world.getGameRules().get(net.minecraft.world.GameRules.DO_MOB_SPAWNING).set(false,p.getServer());world.setTimeOfDay(1000);
        tank(200,28,8,Blocks.WATER.getDefaultState());tank(240,16,7,Blocks.LAVA.getDefaultState());
        for(var pos:BlockPos.iterate(200,100,24,232,104,48)){world.getChunk(pos);world.setBlockState(pos,pos.getY()==100?Blocks.GRASS_BLOCK.getDefaultState():Blocks.AIR.getDefaultState(),3);}
        int i=0;for(String id:List.of("catfish","coral_hippocampus","frilled_shark","triops")){var e=spawn(id,205+i*5,103,5);WATER.add(e);ORIGINAL.put(id,e.getPos());i++;}
        whale=spawn("cachalot_whale",214,106,12);whale.setAir(130);WATER.add(whale);
        whaleHealth=whale.getHealth();
        LAVA.add(spawn("stradpole",246,103,5));LAVA.add(spawn("laviathan",250,103,12));
        tiger=spawn("tiger",205,101,33);tiger.setAiDisabled(true);target=new PillagerEntity(EntityType.PILLAGER,world);target.refreshPositionAndAngles(206.2,101,33,0,0);target.setAiDisabled(true);target.setPersistent();target.setInvulnerable(true);if(!world.spawnEntity(target))throw new IllegalStateException("Could not add QA training target");health=target.getHealth();windup=tiger.ecology().windup();
        p.teleport(world,220,101,30,180,0);p.changeGameMode(GameMode.SURVIVAL);p.setInvulnerable(true);platypus=spawn("platypus",221,101,30);platypus.setAiDisabled(true);
        var held=new ItemStack(Items.WHEAT,3);p.setStackInHand(Hand.MAIN_HAND,held);var material=EcologyContent.ITEMS.get(platypus.ecology().drop());int before=p.getInventory().count(material);
        var result=platypus.interact(p,Hand.MAIN_HAND);check(result.isAccepted(),"native_feeding_interaction");check(p.getMainHandStack().getCount()==2,"native_feeding_consumes_one_food");check(p.getInventory().count(material)==before+1,"native_feeding_gives_one_material");
        platypus.interact(p,Hand.MAIN_HAND);check(p.getMainHandStack().getCount()==2&&p.getInventory().count(material)==before+1,"native_second_feeding_cannot_farm_materials");
        started=world.getTime();save();
    }
    public static void init(){ServerTickEvents.END_SERVER_TICK.register(server->{
        if(world==null||started<0)return;long age=world.getTime()-started;
        if(whale.getHealth()!=whaleHealth){whaleHealth=whale.getHealth();com.aetheria.Aetheria.LOGGER.info("[EcologyBehaviorQA] whaleDamage age={} source={} air={} wet={} position={}",age,whale.getRecentDamageSource(),whale.getAir(),whale.isTouchingWater(),whale.getPos());}
        // Um teleporte carrega chunks antes de eles entrarem no status de entity-ticking. Espera
        // a simulação real do servidor em vez de só avançar o relógio do mundo.
        if(combatStart<0&&age>=80){
            if(age>400){com.aetheria.Aetheria.LOGGER.error("[EcologyBehaviorQA] combatActorsStalled worldAge={} serverTicks={} tigerAge={} tigerRemoved={} tigerAlive={} tigerChunkLoaded={} targetAge={} targetRemoved={} targetAlive={} targetHealth={} targetDamageSource={} targetChunkLoaded={} playerPosition={}",age,player.getServer().getTicks(),tiger.age,tiger.isRemoved(),tiger.isAlive(),world.isChunkLoaded(tiger.getBlockPos()),target.age,target.isRemoved(),target.isAlive(),target.getHealth(),target.getRecentDamageSource(),world.isChunkLoaded(target.getBlockPos()),player.getPos());check(false,"combat_entities_really_ticking");return;}
            if(tiger.age<=0||target.age<=0)return;
            combatStart=age;com.aetheria.Aetheria.LOGGER.info("[EcologyBehaviorQA] combatSimulationReady worldAge={} actorAge={} targetAge={}",age,tiger.age,target.age);
            check(true,"combat_entities_really_ticking");health=target.getHealth();target.setInvulnerable(false);check(tiger.tryAttack(target),"melee_queued");check(target.getHealth()==health,"melee_no_instant_damage");
        }
        if(combatStart>=0&&age==combatStart+windup-1)check(target.getHealth()==health,"melee_windup_remains_safe");
        if(combatStart>=0&&age==combatStart+windup+1){com.aetheria.Aetheria.LOGGER.info("[EcologyBehaviorQA] actorAge={} targetAge={} distance={} inRange={} visible={} healthBefore={} healthAfter={} actionAge={}",tiger.age,target.age,tiger.distanceTo(target),tiger.isInAttackRange(target),tiger.canSee(target),health,target.getHealth(),tiger.actionAge(0));check(target.getHealth()<health,"melee_native_damage_after_telegraph");}
        if(combatStart>=0&&age==combatStart+40){health=target.getHealth();check(tiger.tryAttack(target),"second_melee_queued");target.refreshPositionAndAngles(228,101,33,0,0);}
        if(combatStart>=0&&age==combatStart+60)check(target.getHealth()==health,"melee_can_be_dodged_by_leaving_range");
        if(age==320){
            com.aetheria.Aetheria.LOGGER.info("[EcologyBehaviorQA] whale position={} air={} health={} nativeAge={} pathIdle={}",whale.getPos(),whale.getAir(),whale.getHealth(),whale.age,whale.getNavigation().isIdle());
            for(var e:WATER){check(e.isAlive()&&e.getHealth()==e.getMaxHealth(),e.spec().id()+"_survives_real_water_ticks");if(e!=whale)check(e.squaredDistanceTo(ORIGINAL.get(e.spec().id()))>.1,e.spec().id()+"_native_swimming_moves");}
            check(whale.getAir()>180,"air_breathing_whale_surfaces");
            for(var e:LAVA){
                com.aetheria.Aetheria.LOGGER.info("[EcologyBehaviorQA] lavaSpecies={} alive={} health={}/{} inLava={} touchingWater={} position={} velocity={} noGravity={}",e.spec().id(),e.isAlive(),e.getHealth(),e.getMaxHealth(),e.isInLava(),e.isTouchingWater(),e.getPos(),e.getVelocity(),e.hasNoGravity());
                check(e.isAlive()&&e.getHealth()==e.getMaxHealth()&&e.isInLava(),e.spec().id()+"_survives_lava_and_stays_in_medium");
            }
            check(FieldJournal.get(player).discovered().contains("platypus"),"field_discovery_from_native_feeding");
            var old=FieldJournal.get(player);var encoded=FieldNotes.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE,old).getOrThrow();var restored=FieldNotes.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE,encoded).getOrThrow();check(old.equals(restored),"field_notes_real_nbt_roundtrip");
            player.changeGameMode(GameMode.CREATIVE);player.setInvulnerable(false);player.getAbilities().flying=true;player.sendAbilitiesUpdate();started=-1;setArenaChunksForced(false);save();com.aetheria.Aetheria.LOGGER.info("[EcologyBehaviorQA] {} assertions passed",RESULTS.size());
        }
    });}
    private EcologyBehaviorTest(){}
}
