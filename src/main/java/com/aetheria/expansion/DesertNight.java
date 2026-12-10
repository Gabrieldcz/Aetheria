package com.aetheria.expansion;

import com.aetheria.Aetheria;
import com.aetheria.util.DesertNightRules;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CampfireBlock;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.StrayEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameRules;
import net.minecraft.world.Heightmap;
import net.minecraft.world.biome.Biome;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static net.minecraft.server.command.CommandManager.literal;

/**
 * F14: the desert's cold nights ({@link DesertNightRules}). The cold is the game's own freezing, held under the point
 * where it hurts; the risen are the game's strays, dug out of the sand with a cloud of it and a rattle, who sink back
 * into the dunes at dawn (or burn in the sun first). Nothing is saved: a risen one left in an unloaded chunk is an
 * ordinary stray, which the game despawns far from players.
 */
public final class DesertNight {
    public static final String TAG="aetheria_risen";
    private static final TagKey<Biome> DUNES=TagKey.of(RegistryKeys.BIOME,Identifier.of("aetheria","land/dune_land"));
    /** Per walker, refreshed once a second: whether the cold reaches them. */
    private static final Map<UUID,Boolean> CHILLED=new HashMap<>();
    /** QA: log each walker's cold once a second. */
    private static boolean trace;
    private DesertNight(){}

    public static void init(){
        ServerTickEvents.END_SERVER_TICK.register(DesertNight::tick);
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s->{CHILLED.clear();trace=false;});
        // QA (op): bones rise beside the one who asks, whatever the hour and their game mode.
        CommandRegistrationCallback.EVENT.register((d,r,env)->d.register(literal("desertnight").requires(s->s.hasPermissionLevel(2))
            .then(literal("rise").executes(ctx->{var p=ctx.getSource().getPlayerOrThrow();return rise(p.getServerWorld(),p.getBlockPos(),p.getYaw(),true)?1:0;}))
            .then(literal("trace").executes(ctx->{trace=!trace;return trace?1:0;}))
            .then(literal("status").executes(ctx->{var p=ctx.getSource().getPlayerOrThrow();var w=p.getServerWorld();
                var risen=w.getEntitiesByClass(StrayEntity.class,p.getBoundingBox().expand(64),e->e.getCommandTags().contains(TAG));
                Aetheria.LOGGER.info("[DesertNight] status {} tickFrozen={} age={} worldTime={} frozen={} chilled={} canFreeze={} mode={} time={} difficulty={} risen={} {}",p.getName().getString(),
                    w.getTickManager().isFrozen(),p.age,w.getTime(),p.getFrozenTicks(),qaChilled(p),p.canFreeze(),p.interactionManager.getGameMode().asString(),w.getTimeOfDay(),w.getDifficulty().getName(),risen.size(),
                    risen.stream().map(e->String.format(java.util.Locale.ROOT,"[%.0f %.0f %.0f hp=%.0f]",e.getX(),e.getY(),e.getZ(),e.getHealth())).toList());
                return risen.size();}))));
    }

    private static void tick(MinecraftServer server){
        ServerWorld w=server.getOverworld();long time=w.getTimeOfDay();boolean second=server.getTicks()%20==0;
        for(ServerPlayerEntity p:w.getPlayers()){
            if(second&&trace)Aetheria.LOGGER.info("[DesertNight] trace {} age={} frozen={} chilled={} canFreeze={} tickEntity={} pos={}",p.getName().getString(),p.age,
                p.getFrozenTicks(),CHILLED.get(p.getUuid()),p.canFreeze(),w.shouldTickEntity(p.getBlockPos()),p.getBlockPos().toShortString());
            if(second){
                boolean now=chilled(w,p,time);Boolean before=CHILLED.put(p.getUuid(),now);
                if(before==null?now:before!=now)Aetheria.LOGGER.info("[DesertNight] chill {} {} frozen={}",p.getName().getString(),now?"on":"off",p.getFrozenTicks());
            }
            if(CHILLED.getOrDefault(p.getUuid(),false)&&p.canFreeze())p.setFrozenTicks(DesertNightRules.next(p.getFrozenTicks(),true));
        }
        if(server.getTicks()%100!=43)return;
        CHILLED.keySet().removeIf(id->server.getPlayerManager().getPlayer(id)==null);
        for(ServerPlayerEntity p:w.getPlayers()){
            if(p.isSpectator())continue;
            var box=new Box(p.getBlockPos()).expand(DesertNightRules.RISEN_RANGE);
            var risen=w.getEntitiesByClass(StrayEntity.class,box.expand(80),e->e.getCommandTags().contains(TAG));
            if(!DesertNightRules.night(time)){for(var e:risen)sink(w,e);continue;}
            int near=(int)risen.stream().filter(e->e.squaredDistanceTo(p)<DesertNightRules.RISEN_RANGE*DesertNightRules.RISEN_RANGE).count();
            boolean dunes=w.getBiome(p.getBlockPos()).isIn(DUNES);
            boolean peaceful=w.getDifficulty()==Difficulty.PEACEFUL||!w.getGameRules().getBoolean(GameRules.DO_MOB_SPAWNING);
            if(DesertNightRules.rise(time,dunes,peaceful,near,w.random.nextInt()))rise(w,p.getBlockPos(),w.random.nextFloat()*360,false);
        }
    }

    private static boolean chilled(ServerWorld w,ServerPlayerEntity p,long time){
        if(!DesertNightRules.night(time))return false;
        BlockPos at=p.getBlockPos();
        if(!w.getBiome(at).isIn(DUNES))return false;
        return DesertNightRules.chilled(time,true,w.isSkyVisible(at.up()),nearHeat(w,at),p.canFreeze());
    }

    /** A lit campfire, fire, lava or magma within a few blocks keeps the cold off. */
    private static boolean nearHeat(ServerWorld w,BlockPos at){
        int r=DesertNightRules.HEAT;
        for(BlockPos q:BlockPos.iterate(at.add(-r,-2,-r),at.add(r,2,r))){
            BlockState s=w.getBlockState(q);
            if(s.isIn(BlockTags.CAMPFIRES)&&s.get(CampfireBlock.LIT)||s.isIn(BlockTags.FIRE)||s.isOf(Blocks.LAVA)||s.isOf(Blocks.MAGMA_BLOCK))return true;
        }
        return false;
    }

    /**
     * A stray digs itself out of the sand 10 to 20 blocks from {@code from} (in front of {@code yaw} when forced, so the
     * QA camera sees it). Only on loaded sand with room to stand. Returns whether one rose.
     */
    static boolean rise(ServerWorld w,BlockPos from,float yaw,boolean forced){
        for(int tries=0;tries<8;tries++){
            double a=Math.toRadians(forced?yaw+(w.random.nextFloat()-.5F)*40:w.random.nextFloat()*360);
            int d=DesertNightRules.RISE_MIN+w.random.nextInt(DesertNightRules.RISE_MAX-DesertNightRules.RISE_MIN+1);
            int x=from.getX()+(int)Math.round(-Math.sin(a)*d),z=from.getZ()+(int)Math.round(Math.cos(a)*d);
            if(w.getChunkManager().getWorldChunk(x>>4,z>>4)==null)continue;
            int y=w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,x,z);
            BlockPos feet=new BlockPos(x,y,z);BlockState ground=w.getBlockState(feet.down());
            if(!ground.isIn(BlockTags.SAND)||!w.isAir(feet)||!w.isAir(feet.up()))continue;
            StrayEntity s=EntityType.STRAY.create(w);if(s==null)return false;
            s.refreshPositionAndAngles(x+.5,y,z+.5,w.random.nextFloat()*360,0);
            s.initialize(w,w.getLocalDifficulty(feet),SpawnReason.EVENT,null);
            s.addCommandTag(TAG);
            w.spawnEntity(s);
            w.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK,ground),x+.5,y+.6,z+.5,60,.35,.7,.35,.1);
            w.playSound(null,feet,SoundEvents.BLOCK_SAND_BREAK,SoundCategory.HOSTILE,1.2F,.7F);
            w.playSound(null,feet,SoundEvents.ENTITY_STRAY_AMBIENT,SoundCategory.HOSTILE,1F,.8F);
            Aetheria.LOGGER.info("[DesertNight] risen at {} {} {}{}",x,y,z,forced?" (forced)":"");
            return true;
        }
        Aetheria.LOGGER.info("[DesertNight] none rose near {}: no sand with room",from.toShortString());
        return false;
    }

    /** At dawn the risen sink back into the sand. */
    private static void sink(ServerWorld w,StrayEntity e){
        BlockState under=w.getBlockState(e.getBlockPos().down());
        if(under.isAir())under=Blocks.SAND.getDefaultState();
        w.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK,under),e.getX(),e.getY()+.6,e.getZ(),40,.35,.6,.35,.1);
        w.playSound(null,e.getBlockPos(),SoundEvents.BLOCK_SAND_BREAK,SoundCategory.HOSTILE,1F,.6F);
        e.discard();
    }

    /** QA: whether the cold reaches this player now (as last read). */
    public static boolean qaChilled(ServerPlayerEntity p){return CHILLED.getOrDefault(p.getUuid(),false);}
}
