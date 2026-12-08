package com.aetheria.client;

import com.aetheria.util.Sandstorm;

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
 * O ar de cada lugar: um pequeno orçamento local de partículas vanilla em volta da câmera que dá a cada bioma e
 * dimensão do mod uma atmosfera própria (pétalas e partículas iridescentes no Bosque Prismático, vaga-lumes e
 * névoa baixa sob a lua, brasas na floresta de cinzas, faíscas douradas sobre o Olimpo, faíscas de alma no Nether profundo, colunas
 * de bolhas e plâncton brilhante no mar, areia, esporos, fogos-fátuos, flocos de neve, estática).
 *
 * <p>No máximo {@link AmbienceRules#MAX_PER_TICK} partículas por tick e algumas leituras de bloco cada; a intensidade é um
 * controle deslizante nas opções do HUD (H), o movimento reduzido a diminui e acalma as rajadas, e a configuração de partículas do
 * próprio jogo continua valendo por cima.</p>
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

    /** Partículas desenhadas nesta sessão (o driver de QA lê isto). */
    public static int drawn(){return drawn;}
    public static Mood mood(){return mood;}

    public static void tick(MinecraftClient c){
        // Fora de um mundo, a última não pode ficar guardada (manteria todo o mundo do cliente vivo na tela de título).
        if(c.world==null||c.player==null){world=null;return;}
        if(c.isPaused())return;
        var prefs=ClientPreferences.get();float level=AmbienceRules.level(prefs.ambience,prefs.reducedMotion);
        if(level<=0)return;
        var w=c.world;var random=w.random;BlockPos eye=c.gameRenderer.getCamera().getBlockPos();long time=w.getTime();
        if(w!=world||time-sampled>=20||!eye.isWithinDistance(sampledAt,8)){world=w;sampled=time;sampledAt=eye;mood=read(w,eye);}
        boolean night=AmbienceRules.night(w.getTimeOfDay()),calm=prefs.reducedMotion;
        // F14: rain over sandy land is a sandstorm; its grains take the place of the usual air (the cap stays 5).
        storm=Sandstorm.strength(w.getRainGradient(1F),w.getBiome(eye).isIn(com.aetheria.expansion.BiomeKinds.SANDY));
        if(storm>0){
            int g=Sandstorm.grains(storm,level);for(int i=0;i<g;i++)grain(w,eye,random,calm);
            if(--gustIn<=0){gustIn=Sandstorm.gustDelay(storm,random.nextDouble());
                var gust=net.minecraft.registry.Registries.SOUND_EVENT.get(net.minecraft.util.Identifier.of("aetheria","sfx.wind_gust"));
                if(gust!=null)w.playSound(c.player.getX(),c.player.getY()+1,c.player.getZ(),gust,net.minecraft.sound.SoundCategory.WEATHER,Sandstorm.gustVolume(storm),.7F+random.nextFloat()*.2F,false);}
        }else{
            int n=AmbienceRules.spawn(mood,level,carry);
            for(int i=0;i<n;i++)air(w,eye,random,night,calm);
        }
        // O mar é uma camada própria: aparece onde quer que a câmera esteja dentro ou ao lado de água funda, seja qual for a terra em volta.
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
    private static float storm;private static int gustIn;
    /** Sandstorm strength at the camera, 0..1 (the haze reads it). */
    public static float storm(){return storm;}
    /** One grain of the storm: sand of the land's colour, driven sideways on the wind. */
    private static void grain(ClientWorld w,BlockPos eye,Random r,boolean calm){
        double x=eye.getX()+(r.nextDouble()-.5)*16,y=eye.getY()+(r.nextDouble()-.3)*5,z=eye.getZ()+(r.nextDouble()-.5)*16;
        var dust=mood==Mood.CANYON?RED_DUST:mood==Mood.BONE?BONE_DUST:SAND;
        add(w,dust,x,y,z,calm?.05:.35+r.nextDouble()*.25,(r.nextDouble()-.5)*.02,calm?.02:.12);
    }
    private static void add(ClientWorld w,ParticleEffect type,double x,double y,double z,double vx,double vy,double vz){w.addParticle(type,x,y,z,vx,vy,vz);drawn++;}
    /** O primeiro bloco livre acima de chão sólido, poucos blocos abaixo do ponto, ou null. */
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
                // Pétalas soltas pela copa, partículas de todas as cores do cristal e, de vez em quando, uma faísca branca lenta.
                int roll=r.nextInt(10);
                if(roll<4&&!w.isSkyVisible(p))add(w,ParticleTypes.CHERRY_LEAVES,x,y,z,0,0,0);
                else if(roll<7)add(w,r.nextBoolean()?ParticleTypes.GLOW:ParticleTypes.SCRAPE,x,y,z,(r.nextDouble()-.5)*.02,.006,(r.nextDouble()-.5)*.02);
                else if(roll<9)add(w,r.nextBoolean()?ParticleTypes.WAX_OFF:ParticleTypes.WAX_ON,x,y,z,(r.nextDouble()-.5)*.4,(r.nextDouble()-.3)*.4,(r.nextDouble()-.5)*.4);
                else add(w,ParticleTypes.END_ROD,x,y,z,0,calm?0:.004,0);
            }
            case MOON -> {
                if(!night&&w.getLightLevel(p)>9)return;
                if(r.nextInt(3)==0){
                    // Névoa que fica rente ao chão sob as árvores.
                    var ground=floor(w,p);if(ground!=null)add(w,MIST,ground.getX()+r.nextDouble(),ground.getY()+.15+r.nextDouble()*.5,ground.getZ()+r.nextDouble(),0,0,0);
                }else add(w,r.nextInt(4)==0?ParticleTypes.END_ROD:ParticleTypes.GLOW,x,y,z,(r.nextDouble()-.5)*.03,(r.nextDouble()-.4)*.02,(r.nextDouble()-.5)*.03);
            }
            case CINDER -> {
                int roll=r.nextInt(10);
                if(roll<4){var ground=floor(w,p);if(ground!=null)add(w,ParticleTypes.SMALL_FLAME,ground.getX()+r.nextDouble(),ground.getY()+.1,ground.getZ()+r.nextDouble(),(r.nextDouble()-.5)*.01,calm?.01:.025+r.nextDouble()*.02,(r.nextDouble()-.5)*.01);}
                else add(w,roll<8?ParticleTypes.ASH:ParticleTypes.WHITE_ASH,x,y,z,0,0,0);
            }
            case OLYMPUS -> {
                // O vento das alturas sopra sempre na mesma direção.
                if(r.nextInt(4)==0)add(w,ParticleTypes.CLOUD,x,y,z,calm?.01:.07,0,calm?.005:.03);
                else add(w,r.nextInt(3)==0?ParticleTypes.WAX_ON:GOLD,x,y,z,(r.nextDouble()-.5)*.2,(r.nextDouble()-.4)*.2,(r.nextDouble()-.5)*.2);
            }
            case NETHER -> {
                // Sobre a areia das almas e a pedra negra dos salões as faíscas são almas; em outros lugares, cinza e brasas.
                var ground=floor(w,p);BlockState under=ground==null?Blocks.AIR.getDefaultState():w.getBlockState(ground.down());
                if(ground!=null&&(under.isIn(BlockTags.SOUL_FIRE_BASE_BLOCKS)||under.isOf(Blocks.BLACKSTONE)||under.isOf(Blocks.POLISHED_BLACKSTONE_BRICKS)||under.isOf(Blocks.POLISHED_BLACKSTONE)))
                    add(w,r.nextInt(3)==0?ParticleTypes.SOUL:ParticleTypes.SOUL_FIRE_FLAME,ground.getX()+r.nextDouble(),ground.getY()+.2+r.nextDouble()*.6,ground.getZ()+r.nextDouble(),0,calm?.01:.03,0);
                else add(w,r.nextInt(5)==0?ParticleTypes.SMALL_FLAME:ParticleTypes.WHITE_ASH,x,y,z,0,r.nextInt(5)==0?.02:0,0);
            }
            case END -> add(w,r.nextBoolean()?ParticleTypes.PORTAL:ParticleTypes.REVERSE_PORTAL,x,y,z,(r.nextDouble()-.5)*.3,(r.nextDouble()-.5)*.3,(r.nextDouble()-.5)*.3);
            case DESERT,CANYON,BONE -> {
                // Areia levantada do chão durante o dia; com movimento permitido, uma rajada curta de vez em quando.
                if(night||!w.isSkyVisible(p))return;
                var ground=floor(w,p);if(ground==null)return;
                var dust=mood==Mood.CANYON?RED_DUST:mood==Mood.BONE?BONE_DUST:SAND;
                int grains=!calm&&r.nextInt(6)==0?5:1;
                for(int i=0;i<grains;i++)add(w,dust,ground.getX()+r.nextDouble()+i*.7,ground.getY()+.15+r.nextDouble()*.9+i*.05,ground.getZ()+r.nextDouble()+i*.35,0,0,0);
                if(mood==Mood.BONE&&r.nextInt(6)==0)add(w,ParticleTypes.WHITE_ASH,x,y,z,0,0,0);
            }
            case SWAMP -> {
                if(night&&r.nextInt(3)==0){
                    // Um fogo-fátuo: uma pequena chama fria pairando baixo sobre o pântano.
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
                // Em qualquer outro lugar: as partículas fracas no ar escuro que o mod sempre teve.
                if(night||w.getLightLevel(p)<=7)add(w,ParticleTypes.GLOW,x,y,z,0,.008,0);
            }
        }
    }
    private static void water(ClientWorld w,BlockPos eye,Random r,boolean calm){
        BlockPos p=eye.add(r.nextInt(25)-12,r.nextInt(13)-6,r.nextInt(25)-12);
        if(!w.isChunkLoaded(p.getX()>>4,p.getZ()>>4)||!w.getFluidState(p).isOf(Fluids.WATER))return;
        double x=p.getX()+r.nextDouble(),y=p.getY()+r.nextDouble(),z=p.getZ()+r.nextDouble();
        int roll=r.nextInt(10);
        // Em água funda e escura o plâncton brilha; uma coluna de bolhas sobe aqui e ali; o resto é sedimento à deriva.
        if(roll<3&&w.getLightLevel(p)<9&&p.getY()<w.getSeaLevel()-10)add(w,ParticleTypes.GLOW,x,y,z,(r.nextDouble()-.5)*.02,(r.nextDouble()-.5)*.01,(r.nextDouble()-.5)*.02);
        else if(roll<5&&!calm){for(int i=0;i<3;i++)add(w,ParticleTypes.BUBBLE_COLUMN_UP,x,y+i*.5,z,0,.04,0);}
        else add(w,ParticleTypes.UNDERWATER,x,y,z,0,0,0);
    }
    private BiomeAmbience(){}
}
