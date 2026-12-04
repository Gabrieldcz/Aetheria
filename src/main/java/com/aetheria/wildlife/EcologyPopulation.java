package com.aetheria.wildlife;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gamerule.v1.*;
import net.minecraft.entity.*;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.registry.tag.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.*;
import net.minecraft.world.*;
import java.util.*;

/** Bounded replenishment in already visited habitats. Never loads chunks to make fauna. */
public final class EcologyPopulation {
    public static final GameRules.Key<GameRules.IntRule> DENSITY=GameRuleRegistry.register("aetheriaWildlifeDensity",GameRules.Category.SPAWNING,GameRuleFactory.createIntRule(100,0,200));
    public static final GameRules.Key<GameRules.IntRule> LOCAL_CAP=GameRuleRegistry.register("aetheriaWildlifeLocalCap",GameRules.Category.SPAWNING,GameRuleFactory.createIntRule(24,4,48));
    public static final GameRules.Key<GameRules.IntRule> CHUNK_CAP=GameRuleRegistry.register("aetheriaWildlifeChunkCap",GameRules.Category.SPAWNING,GameRuleFactory.createIntRule(6,2,12));
    public static final GameRules.Key<GameRules.IntRule> WORLD_CAP=GameRuleRegistry.register("aetheriaWildlifeWorldCap",GameRules.Category.SPAWNING,GameRuleFactory.createIntRule(512,32,1024));
    private static final Map<ServerWorld,Integer> COUNTS=new WeakHashMap<>();
    public static int loadedCount(ServerWorld world){return COUNTS.getOrDefault(world,0);}
    public static boolean hasCapacity(ServerWorld world,BlockPos pos,boolean hostile){
        if(world.getGameRules().getInt(DENSITY)==0)return false;
        if(loadedCount(world)>=world.getGameRules().getInt(WORLD_CAP))return false;
        int x=(pos.getX()>>4)<<4,z=(pos.getZ()>>4)<<4;
        var chunk=world.getEntitiesByClass(AetherCreatureEntity.class,new Box(x,world.getBottomY(),z,x+16,world.getTopY(),z+16),Entity::isAlive);int cap=world.getGameRules().getInt(CHUNK_CAP);
        if(chunk.size()>=cap)return false;if(hostile)return true;
        int calm=0;for(var e:chunk)if(!e.spec().hostile())calm++;
        return calm<Math.max(1,cap*2/3);
    }
    public static void init(){
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents.ENTITY_LOAD.register((entity,world)->{if(entity instanceof AetherCreatureEntity)COUNTS.merge(world,1,Integer::sum);});
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents.ENTITY_UNLOAD.register((entity,world)->{if(entity instanceof AetherCreatureEntity)COUNTS.compute(world,(w,n)->Math.max(0,(n==null?0:n)-1));});
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server->COUNTS.clear());
        ServerTickEvents.END_SERVER_TICK.register(server->{
            if(server.getTicks()%160!=0)return;
            for(var world:server.getWorlds()){
                if(!world.getGameRules().getBoolean(GameRules.DO_MOB_SPAWNING)||world.getGameRules().getInt(DENSITY)==0)continue;
                int limit=world.getGameRules().getInt(WORLD_CAP);int total=loadedCount(world);
                if(total>=limit)continue;
                for(var player:world.getPlayers())if(!player.isSpectator()&&player.isAlive()){
                    int spawned=replenish(world,player);total+=spawned;if(total>=limit)break;
                }
            }
        });
    }
    public static int replenish(ServerWorld world,ServerPlayerEntity player){
        int density=world.getGameRules().getInt(DENSITY);if(density<=0||!world.getGameRules().getBoolean(GameRules.DO_MOB_SPAWNING)||player.isSpectator())return 0;
        var nearby=new ArrayList<>(world.getEntitiesByClass(MobEntity.class,player.getBoundingBox().expand(72),MobEntity::isAlive));
        int cap=world.getGameRules().getInt(LOCAL_CAP);long own=nearby.stream().filter(e->e instanceof AetherCreatureEntity).count();
        if(own>=cap||nearby.size()>=80)return 0;
        int budget=Math.min(cap-(int)own,world.random.nextInt(100)<Math.min(density,100)?density>100?3:2:1),spawned=0;
        if(density<100&&world.random.nextInt(100)>=density)return 0;
        var counts=new HashMap<String,Integer>();for(var entity:nearby)if(entity instanceof AetherCreatureEntity c)counts.merge(c.spec().id(),1,Integer::sum);
        for(int attempt=0;attempt<18&&spawned<budget;attempt++){
            double angle=world.random.nextDouble()*Math.PI*2;int distance=28+world.random.nextInt(25);
            var column=player.getBlockPos().add((int)(Math.cos(angle)*distance),0,(int)(Math.sin(angle)*distance));
            if(!world.isChunkLoaded(column))continue;
            var nearPlan=world.getBiome(column).getKey().map(k->EcologyCatalog.biome(k.getValue())).orElse(null);if(nearPlan==null)continue;
            var candidates=new ArrayList<String>(nearPlan.species());Collections.shuffle(candidates,new java.util.Random(world.random.nextLong()));
            candidates.sort(Comparator.comparingInt(id->counts.getOrDefault(id,0)));
            for(String id:candidates){
                var s=Objects.requireNonNull(CreatureCatalog.BY_ID.get(id));var profile=EcologyCatalog.profile(id);
                if(!s.hostile()&&nearby.stream().filter(e->e instanceof AetherCreatureEntity c&&!c.spec().hostile()).count()>=cap*2/3)continue;
                if(counts.getOrDefault(id,0)>=(s.elite()?1:profile.groupMax()+1))continue;
                if(s.elite()&&world.random.nextInt(12)!=0)continue;
                var pos=position(world,player,column,nearPlan,profile);if(pos==null||!world.isChunkLoaded(pos))continue;
                var actual=world.getBiome(pos).getKey().map(k->k.getValue()).orElse(null);if(actual==null||!EcologyCatalog.matches(id,actual))continue;
                if(world.getClosestPlayer(pos.getX()+.5,pos.getY(),pos.getZ()+.5,24,false)!=null)continue;
                if(nearby.stream().filter(e->e.squaredDistanceTo(Vec3d.ofCenter(pos))<20*20).count()>=8)continue;
                var type=CreatureCatalog.TYPES.get(id);if(!AetherCreatureEntity.canSpawn(type,world,SpawnReason.NATURAL,pos,world.random))continue;
                if(profile.medium().equals("land")&&!profile.amphibious()&&!nearPlan.underground()&&!world.getDimension().hasFixedTime()){
                    var floor=world.getBlockState(pos.down());if(!floor.isIn(BlockTags.DIRT)&&!floor.isIn(BlockTags.SAND)&&!floor.isIn(BlockTags.SNOW)&&!floor.isIn(BlockTags.BASE_STONE_OVERWORLD)&&!floor.isOf(net.minecraft.block.Blocks.GRAVEL)&&!floor.isOf(net.minecraft.block.Blocks.MYCELIUM))continue;
                }
                var entity=type.create(world);if(entity==null)continue;entity.refreshPositionAndAngles(pos.getX()+.5,pos.getY(),pos.getZ()+.5,world.random.nextFloat()*360,0);
                if(!world.isSpaceEmpty(entity)||!entity.canSpawn(world))continue;
                var box=entity.getBoundingBox();if(!world.isChunkLoaded(BlockPos.ofFloored(box.minX,box.minY,box.minZ))||!world.isChunkLoaded(BlockPos.ofFloored(box.maxX,box.maxY,box.maxZ)))continue;
                entity.initialize(world,world.getLocalDifficulty(pos),SpawnReason.NATURAL,null);
                if(world.spawnEntity(entity)){
                    spawned++;counts.merge(id,1,Integer::sum);nearby.add(entity);
                    if(com.aetheria.util.DevelopmentChecks.enabled("aetheria.ecologyPopulationSmokeTest"))com.aetheria.audit.EcologyNaturalSpawnSmokeTest.recordNaturalSpawn(world,entity,pos);
                    break;
                }
            }
        }
        return spawned;
    }
    private static BlockPos position(ServerWorld world,ServerPlayerEntity player,BlockPos column,EcologyCatalog.BiomePlan plan,EcologyCatalog.Profile profile){
        if(plan.emptySky())return column.add(0,world.random.nextInt(13)-6,0);
        boolean below=plan.underground()||player.getY()<world.getSeaLevel()-12&&!world.isSkyVisible(player.getBlockPos());
        if(profile.medium().equals("water")||profile.amphibious()&&world.random.nextBoolean()){
            if(below)return column.add(0,world.random.nextInt(17)-8,0);
            var bed=world.getTopPosition(Heightmap.Type.OCEAN_FLOOR,column);var surface=world.getTopPosition(Heightmap.Type.WORLD_SURFACE,column);
            int depth=surface.getY()-bed.getY();if(depth<2)return null;return bed.up(1+world.random.nextInt(Math.max(1,depth-1)));
        }
        if(profile.medium().equals("lava")){
            for(int n=0;n<10;n++){var p=column.withY(world.getBottomY()+10+world.random.nextInt(Math.max(1,Math.min(120,world.getHeight()-20))));if(world.getFluidState(p).isIn(FluidTags.LAVA))return p;}return null;
        }
        if(below||world.getRegistryKey()==World.NETHER){
            for(int n=0;n<12;n++){var p=column.add(0,world.random.nextInt(41)-20,0);if(world.isAir(p)&&(profile.medium().equals("air")||world.getBlockState(p.down()).isSolidBlock(world,p.down())))return p;}return null;
        }
        var top=world.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,column);
        return profile.medium().equals("air")?top.up(2+world.random.nextInt(5)):top;
    }
    private EcologyPopulation(){}
}
