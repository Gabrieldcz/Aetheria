package com.aetheria.ocean;

import com.aetheria.Aetheria;
import com.aetheria.util.NestRules;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameRules;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

/**
 * F13: turtles come ashore to lay. On a night by a beach, now and then a sea turtle (the game's own) swims in from the
 * sea already carrying eggs, with a patch of dry sand above the waterline as its home: the game's own nesting then takes
 * it up the beach to dig and lay there, and the eggs hatch in their time. At most two nest near a player at once.
 */
public final class TurtleNesting {
    private TurtleNesting(){}
    public static final String TAG="aetheria_nester";
    private static final Map<UUID,Long> NEXT=new HashMap<>();
    private static int arrivals;
    public static int arrivals(){return arrivals;}

    public static void init(){
        ServerTickEvents.END_WORLD_TICK.register(w->{
            if(w.getRegistryKey()!=World.OVERWORLD||w.getTime()%200!=71||!w.getGameRules().getBoolean(GameRules.DO_MOB_SPAWNING))return;
            for(var p:w.getPlayers())if(!p.isSpectator())tend(w,p,false);
        });
    }

    /** The night's chance near this player; forced (QA) skips the clock, the cooldown and the roll. Returns the turtle's home, or null. */
    public static BlockPos tend(ServerWorld w,ServerPlayerEntity p,boolean forced){
        long now=w.getTime();
        if(!forced&&now<NEXT.getOrDefault(p.getUuid(),0L))return null;
        boolean beach=w.getBiome(p.getBlockPos()).isIn(BiomeTags.IS_BEACH)||w.getBiome(p.getBlockPos()).isIn(BiomeTags.IS_OCEAN);
        int nesting=w.getEntitiesByClass(TurtleEntity.class,p.getBoundingBox().expand(64,24,64),t->t.getCommandTags().contains(TAG)).size();
        if(!forced){
            if(!NestRules.night(w.getTimeOfDay()))return null;
            NEXT.put(p.getUuid(),now+NestRules.COOLDOWN_MIN+w.random.nextInt(NestRules.COOLDOWN_SPAN));
            if(!NestRules.arrive(w.getTimeOfDay(),beach,nesting,w.random.nextInt(3)))return null;
        }else if(nesting>=NestRules.MAX_NEAR)return null;
        for(int attempt=0;attempt<24;attempt++){
            double a=w.random.nextDouble()*Math.PI*2;int d=10+w.random.nextInt(30);
            int x=p.getBlockX()+(int)(Math.cos(a)*d),z=p.getBlockZ()+(int)(Math.sin(a)*d);
            BlockPos home=nest(w,x,z);if(home==null)continue;
            BlockPos sea=water(w,home);if(sea==null)continue;
            var t=EntityType.TURTLE.create(w);if(t==null)return null;
            t.refreshPositionAndAngles(sea.getX()+.5,sea.getY(),sea.getZ()+.5,w.random.nextFloat()*360,0);
            t.initialize(w,w.getLocalDifficulty(sea),SpawnReason.EVENT,null);
            // The game keeps a turtle's eggs and home in its save data: set them there, so its own nesting takes over.
            NbtCompound n=new NbtCompound();t.writeNbt(n);
            n.putBoolean("HasEgg",true);n.putInt("HomePosX",home.getX());n.putInt("HomePosY",home.getY());n.putInt("HomePosZ",home.getZ());
            n.putBoolean("PersistenceRequired",true);
            t.readNbt(n);t.addCommandTag(TAG);
            if(!w.spawnEntity(t))return null;
            arrivals++;
            Aetheria.LOGGER.info("[Sea] a turtle comes ashore to nest: from {} to {} (arrivals={})",sea.toShortString(),home.toShortString(),arrivals);
            return home;
        }
        return null;
    }

    /** Dry sand two blocks or more above the sea, open to the sky, on a beach: where eggs can be laid. */
    private static BlockPos nest(ServerWorld w,int x,int z){
        int top=w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,x,z)-1;
        if(top<w.getSeaLevel()+1||top>w.getSeaLevel()+6)return null;
        BlockPos pos=new BlockPos(x,top,z);
        if(!w.getBlockState(pos).isOf(Blocks.SAND)||!w.getBlockState(pos.up()).isAir())return null;
        if(!w.getBiome(pos).isIn(BiomeTags.IS_BEACH))return null;
        return pos.up();
    }

    /** Open water near the nest, out to 14 blocks, a block under the surface: where the turtle comes in from. */
    private static BlockPos water(ServerWorld w,BlockPos home){
        int sea=w.getSeaLevel()-1;
        for(int r=4;r<=14;r+=2)for(int k=0;k<12;k++){
            double a=k*Math.PI/6;BlockPos p=new BlockPos(home.getX()+(int)(Math.cos(a)*r),sea-1,home.getZ()+(int)(Math.sin(a)*r));
            if(w.getFluidState(p).isIn(FluidTags.WATER)&&w.getFluidState(p.up()).isIn(FluidTags.WATER))return p;
        }
        return null;
    }
}
