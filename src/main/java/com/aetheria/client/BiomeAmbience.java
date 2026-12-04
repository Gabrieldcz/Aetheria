package com.aetheria.client;

import com.aetheria.client.config.ClientPreferences;
import com.aetheria.util.AmbienceRules;
import com.aetheria.util.AmbienceRules.Mood;
import net.fabricmc.api.*;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.fluid.Fluids;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import org.joml.Vector3f;

/**
 * The air of each place: a small, local budget of vanilla particles around the camera that gives every biome and
 * dimension of the mod an atmosphere of its own (petals and iridescent motes in the Bosque Prismático, fireflies and
 * low mist under the moon, embers in the ash forest, golden sparks over Olimpo, soul sparks in the deep Nether, bubble
 * streams and glowing plankton in the sea, sand, spores, will-o'-the-wisps, snowflakes, static).
 *
 * <p>At most {@link AmbienceRules#MAX_PER_TICK} particles a tick and a couple of block reads each; the intensity is a
 * slider in the HUD options (H), reduced motion thins it and stills the gusts, and the game's own particle setting
 * still applies on top.</p>
 */
@Environment(EnvType.CLIENT)
public final class BiomeAmbience {
    private static final DustParticleEffect SAND=new DustParticleEffect(new Vector3f(.86F,.78F,.56F),1.1F),RED_DUST=new DustParticleEffect(new Vector3f(.74F,.36F,.2F),1.1F),
        BONE_DUST=new DustParticleEffect(new Vector3f(.92F,.89F,.8F),1F),MIST=new DustParticleEffect(new Vector3f(.72F,.8F,.95F),2.2F),GOLD=new DustParticleEffect(new Vector3f(1F,.84F,.38F),.7F);
    private static ClientWorld world;
    private static Mood mood=Mood.PLAIN;
    private static BlockPos sampledAt=BlockPos.ORIGIN;
    private static long sampled=Long.MIN_VALUE;
    private static final float[] carry={0},seaCarry={0};
    private static int drawn;

    /** Particles drawn this session (the QA driver reads it). */
    public static int drawn(){return drawn;}
    public static Mood mood(){return mood;}

    public static void tick(MinecraftClient c){
        // Out of a world the last one must not be held on to (it would keep the whole client world alive at the title screen).
        if(c.world==null||c.player==null){world=null;return;}
        if(c.isPaused())return;
        var prefs=ClientPreferences.get();float level=AmbienceRules.level(prefs.ambience,prefs.reducedMotion);
        if(level<=0)return;
        var w=c.world;var random=w.random;BlockPos eye=c.gameRenderer.getCamera().getBlockPos();long time=w.getTime();
        if(w!=world||time-sampled>=20||!eye.isWithinDistance(sampledAt,8)){world=w;sampled=time;sampledAt=eye;mood=read(w,eye);}
        boolean night=AmbienceRules.night(w.getTimeOfDay()),calm=prefs.reducedMotion;
        int n=AmbienceRules.spawn(mood,level,carry);
        for(int i=0;i<n;i++)air(w,eye,random,night,calm);
        // The sea is its own layer: it shows wherever the camera is in or beside deep water, whatever the land around is.
        if(w.getFluidState(eye).isOf(Fluids.WATER)||mood==Mood.SEA){int m=AmbienceRules.spawn(Mood.SEA,level,seaCarry);for(int i=0;i<m;i++)water(w,eye,random,calm);}
    }
    private static Mood read(ClientWorld w,BlockPos at){
        if(w.getRegistryKey()==com.aetheria.underworld.OlympusSky.KEY)return Mood.OLYMPUS;
        if(w.getDimension().ultrawarm())return Mood.NETHER;
        if(w.getRegistryKey()==World.END)return Mood.END;
        var biome=w.getBiome(at);String path=biome.getKey().map(k->k.getValue().getPath()).orElse("");
        Mood byName=AmbienceRules.ofBiome(path);
        if(byName!=Mood.PLAIN)return byName;
        if(biome.isIn(BiomeTags.IS_OCEAN)||biome.isIn(BiomeTags.IS_DEEP_OCEAN))return Mood.SEA;
        if(biome.isIn(BiomeTags.IS_BADLANDS))return Mood.DESERT;
        if(biome.isIn(BiomeTags.IS_JUNGLE))return Mood.JUNGLE;
        return biome.value().getPrecipitation(at)==net.minecraft.world.biome.Biome.Precipitation.SNOW?Mood.SNOW:Mood.PLAIN;
    }
    private static void add(ClientWorld w,ParticleEffect type,double x,double y,double z,double vx,double vy,double vz){w.addParticle(type,x,y,z,vx,vy,vz);drawn++;}
    /** The first open block above solid ground within a few blocks under the point, or null. */
    private static BlockPos floor(ClientWorld w,BlockPos from){
        var p=from.mutableCopy();
        for(int i=0;i<7;i++){if(!w.getBlockState(p).isAir())return i==0?null:p.up().toImmutable();p.move(0,-1,0);}
        return null;
    }
    private static void air(ClientWorld w,BlockPos eye,Random r,boolean night,boolean calm){
        BlockPos p=eye.add(r.nextInt(29)-14,r.nextInt(12)-4,r.nextInt(29)-14);
        if(!w.isChunkLoaded(p.getX()>>4,p.getZ()>>4))return;
        BlockState here=w.getBlockState(p);if(!here.isAir())return;
        double x=p.getX()+r.nextDouble(),y=p.getY()+r.nextDouble(),z=p.getZ()+r.nextDouble();
        switch(mood){
            case PRISM -> {
                // Petals let go by the canopy, motes of every colour of the crystal, and now and then a slow white spark.
                int roll=r.nextInt(10);
                if(roll<4&&!w.isSkyVisible(p))add(w,ParticleTypes.CHERRY_LEAVES,x,y,z,0,0,0);
                else if(roll<7)add(w,r.nextBoolean()?ParticleTypes.GLOW:ParticleTypes.SCRAPE,x,y,z,(r.nextDouble()-.5)*.02,.006,(r.nextDouble()-.5)*.02);
                else if(roll<9)add(w,r.nextBoolean()?ParticleTypes.WAX_OFF:ParticleTypes.WAX_ON,x,y,z,(r.nextDouble()-.5)*.4,(r.nextDouble()-.3)*.4,(r.nextDouble()-.5)*.4);
                else add(w,ParticleTypes.END_ROD,x,y,z,0,calm?0:.004,0);
            }
            case MOON -> {
                if(!night&&w.getLightLevel(p)>9)return;
                if(r.nextInt(3)==0){
                    // Mist that lies on the ground under the trees.
                    var ground=floor(w,p);if(ground!=null)add(w,MIST,ground.getX()+r.nextDouble(),ground.getY()+.15+r.nextDouble()*.5,ground.getZ()+r.nextDouble(),0,0,0);
                }else add(w,r.nextInt(4)==0?ParticleTypes.END_ROD:ParticleTypes.GLOW,x,y,z,(r.nextDouble()-.5)*.03,(r.nextDouble()-.4)*.02,(r.nextDouble()-.5)*.03);
            }
            case CINDER -> {
                int roll=r.nextInt(10);
                if(roll<4){var ground=floor(w,p);if(ground!=null)add(w,ParticleTypes.SMALL_FLAME,ground.getX()+r.nextDouble(),ground.getY()+.1,ground.getZ()+r.nextDouble(),(r.nextDouble()-.5)*.01,calm?.01:.025+r.nextDouble()*.02,(r.nextDouble()-.5)*.01);}
                else add(w,roll<8?ParticleTypes.ASH:ParticleTypes.WHITE_ASH,x,y,z,0,0,0);
            }
            case OLYMPUS -> {
                // The wind of the heights always blows the same way.
                if(r.nextInt(4)==0)add(w,ParticleTypes.CLOUD,x,y,z,calm?.01:.07,0,calm?.005:.03);
                else add(w,r.nextInt(3)==0?ParticleTypes.WAX_ON:GOLD,x,y,z,(r.nextDouble()-.5)*.2,(r.nextDouble()-.4)*.2,(r.nextDouble()-.5)*.2);
            }
            case NETHER -> {
                // Over soul sand and the black stone of the halls the sparks are souls; elsewhere, ash and embers.
                var ground=floor(w,p);BlockState under=ground==null?Blocks.AIR.getDefaultState():w.getBlockState(ground.down());
                if(ground!=null&&(under.isIn(BlockTags.SOUL_FIRE_BASE_BLOCKS)||under.isOf(Blocks.BLACKSTONE)||under.isOf(Blocks.POLISHED_BLACKSTONE_BRICKS)||under.isOf(Blocks.POLISHED_BLACKSTONE)))
                    add(w,r.nextInt(3)==0?ParticleTypes.SOUL:ParticleTypes.SOUL_FIRE_FLAME,ground.getX()+r.nextDouble(),ground.getY()+.2+r.nextDouble()*.6,ground.getZ()+r.nextDouble(),0,calm?.01:.03,0);
                else add(w,r.nextInt(5)==0?ParticleTypes.SMALL_FLAME:ParticleTypes.WHITE_ASH,x,y,z,0,r.nextInt(5)==0?.02:0,0);
            }
            case END -> add(w,r.nextBoolean()?ParticleTypes.PORTAL:ParticleTypes.REVERSE_PORTAL,x,y,z,(r.nextDouble()-.5)*.3,(r.nextDouble()-.5)*.3,(r.nextDouble()-.5)*.3);
            case DESERT,CANYON,BONE -> {
                // Sand lifted off the ground in daylight; with motion allowed, a short gust of it now and then.
                if(night||!w.isSkyVisible(p))return;
                var ground=floor(w,p);if(ground==null)return;
                var dust=mood==Mood.CANYON?RED_DUST:mood==Mood.BONE?BONE_DUST:SAND;
                int grains=!calm&&r.nextInt(6)==0?5:1;
                for(int i=0;i<grains;i++)add(w,dust,ground.getX()+r.nextDouble()+i*.7,ground.getY()+.15+r.nextDouble()*.9+i*.05,ground.getZ()+r.nextDouble()+i*.35,0,0,0);
                if(mood==Mood.BONE&&r.nextInt(6)==0)add(w,ParticleTypes.WHITE_ASH,x,y,z,0,0,0);
            }
            case SWAMP -> {
                if(night&&r.nextInt(3)==0){
                    // A will-o'-the-wisp: a small cold flame hovering low over the mire.
                    var ground=floor(w,p);if(ground!=null)add(w,ParticleTypes.SOUL_FIRE_FLAME,ground.getX()+r.nextDouble(),ground.getY()+.6+r.nextDouble()*.8,ground.getZ()+r.nextDouble(),0,calm?0:.004,0);
                }else add(w,r.nextInt(4)==0?ParticleTypes.MYCELIUM:ParticleTypes.SPORE_BLOSSOM_AIR,x,y,z,0,0,0);
            }
            case SNOW -> {if(w.isSkyVisible(p))add(w,ParticleTypes.SNOWFLAKE,x,y,z,calm?0:(r.nextDouble()-.3)*.03,-.01,calm?0:(r.nextDouble()-.5)*.02);}
            case JUNGLE -> {
                if(night)add(w,ParticleTypes.GLOW,x,y,z,(r.nextDouble()-.5)*.03,(r.nextDouble()-.4)*.02,(r.nextDouble()-.5)*.03);
                else add(w,r.nextInt(5)==0?ParticleTypes.FALLING_SPORE_BLOSSOM:ParticleTypes.SPORE_BLOSSOM_AIR,x,y,z,0,0,0);
            }
            case STORM -> {
                if(r.nextInt(3)==0)add(w,ParticleTypes.ELECTRIC_SPARK,x,y,z,(r.nextDouble()-.5)*.3,(r.nextDouble()-.5)*.3,(r.nextDouble()-.5)*.3);
                else if(w.isSkyVisible(p))add(w,ParticleTypes.WHITE_ASH,x,y,z,0,0,0);
            }
            case SEA -> {}
            default -> {
                // Anywhere else: the faint motes in dark air the mod always had.
                if(night||w.getLightLevel(p)<=7)add(w,ParticleTypes.GLOW,x,y,z,0,.008,0);
            }
        }
    }
    private static void water(ClientWorld w,BlockPos eye,Random r,boolean calm){
        BlockPos p=eye.add(r.nextInt(25)-12,r.nextInt(13)-6,r.nextInt(25)-12);
        if(!w.isChunkLoaded(p.getX()>>4,p.getZ()>>4)||!w.getFluidState(p).isOf(Fluids.WATER))return;
        double x=p.getX()+r.nextDouble(),y=p.getY()+r.nextDouble(),z=p.getZ()+r.nextDouble();
        int roll=r.nextInt(10);
        // In deep, dark water the plankton glows; a stream of bubbles rises here and there; the rest is drifting silt.
        if(roll<3&&w.getLightLevel(p)<9&&p.getY()<w.getSeaLevel()-10)add(w,ParticleTypes.GLOW,x,y,z,(r.nextDouble()-.5)*.02,(r.nextDouble()-.5)*.01,(r.nextDouble()-.5)*.02);
        else if(roll<5&&!calm){for(int i=0;i<3;i++)add(w,ParticleTypes.BUBBLE_COLUMN_UP,x,y+i*.5,z,0,.04,0);}
        else add(w,ParticleTypes.UNDERWATER,x,y,z,0,0,0);
    }
    private BiomeAmbience(){}
}
