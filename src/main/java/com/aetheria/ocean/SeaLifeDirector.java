package com.aetheria.ocean;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.*;
import net.minecraft.entity.passive.DolphinEntity;
import net.minecraft.registry.tag.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.*;
import net.minecraft.world.*;
import java.util.*;

/**
 * Mantém o mar em volta de cada jogador abastecido dentro de um pequeno orçamento, em vez de disputar os limites vanilla de água.
 * Uma consulta de entidades por jogador a cada dois segundos; o fundo do mar vem dos heightmaps, nunca de varreduras de blocos.
 * Os grupos surgem a 18-44 blocos de distância (baleias a 60-90) e vão embora pelas distâncias comuns de despawn.
 */
public final class SeaLifeDirector {
    public static final int BUDGET=12;
    private static final Map<UUID,long[]> COOLDOWNS=new HashMap<>();
    private static final Map<SeaCreatureEntity.Kind,Integer> SPAWNED=new EnumMap<>(SeaCreatureEntity.Kind.class);
    private static int dolphinPods;
    public static String diagnostics(){return "spawned="+SPAWNED+" dolphinPods="+dolphinPods;}
    public static void init(){
        ServerTickEvents.END_WORLD_TICK.register(w->{
            if(w.getRegistryKey()!=World.OVERWORLD||w.getTime()%40!=17||!w.getGameRules().getBoolean(GameRules.DO_MOB_SPAWNING))return;
            for(var p:w.getPlayers())if(!p.isSpectator())tend(w,p);
        });
    }
    static void tend(ServerWorld w,ServerPlayerEntity p){
        int sea=w.getSeaLevel();
        if(Math.abs(p.getY()-sea)>48)return;
        var biome=w.getBiome(p.getBlockPos());
        boolean ocean=biome.isIn(BiomeTags.IS_OCEAN),beach=biome.isIn(BiomeTags.IS_BEACH);
        if(!ocean&&!beach)return;
        String path=biome.getKey().map(k->k.getValue().getPath()).orElse("");
        boolean warm=path.contains("warm"),cold=path.contains("cold")||path.contains("frozen"),deep=biome.isIn(BiomeTags.IS_DEEP_OCEAN);
        var nearby=w.getEntitiesByClass(SeaCreatureEntity.class,p.getBoundingBox().expand(64,40,64),e->e.isAlive());
        var r=w.random;long now=w.getTime();var cd=COOLDOWNS.computeIfAbsent(p.getUuid(),k->new long[]{now+600,now+1200});
        // Os eventos ao largo têm relógios próprios: uma baleia passando a cada poucos minutos em águas profundas, um bando de golfinhos perto da superfície.
        if(deep&&now>=cd[0]){cd[0]=now+3000+r.nextInt(3000);if(nearby.stream().noneMatch(e->e.kind==SeaCreatureEntity.Kind.WHALE)&&r.nextInt(3)>0)spawn(w,p,SeaCreatureEntity.Kind.WHALE,60,90,sea,r.nextInt(5)==0?2:1);}
        if(ocean&&!path.contains("frozen")&&p.getY()>sea-10&&now>=cd[1]){
            cd[1]=now+2400+r.nextInt(2400);
            if(w.getEntitiesByClass(DolphinEntity.class,p.getBoundingBox().expand(64,30,64),e->true).size()<3&&r.nextInt(2)==0)pod(w,p,sea);
        }
        if(nearby.size()>=BUDGET)return;
        var counts=new EnumMap<SeaCreatureEntity.Kind,Integer>(SeaCreatureEntity.Kind.class);for(var e:nearby)counts.merge(e.kind,1,Integer::sum);
        var options=new ArrayList<SeaCreatureEntity.Kind>();var weights=new ArrayList<Integer>();
        add(options,weights,counts,SeaCreatureEntity.Kind.CRAB,beach?7:4,4);
        if(ocean){
            add(options,weights,counts,SeaCreatureEntity.Kind.JELLY,(w.isNight()?6:3)+(deep?2:0)+(cold?2:0),6);
            if(!cold)add(options,weights,counts,SeaCreatureEntity.Kind.MANTA,warm?4:2,3);
            if(!cold)add(options,weights,counts,SeaCreatureEntity.Kind.TURTLE,warm?4:2,2);
        }
        int total=weights.stream().mapToInt(Integer::intValue).sum();if(total==0)return;
        int roll=r.nextInt(total);SeaCreatureEntity.Kind pick=options.getLast();
        for(int i=0;i<options.size();i++){roll-=weights.get(i);if(roll<0){pick=options.get(i);break;}}
        int group=switch(pick){case JELLY->3+r.nextInt(4);case CRAB->1+r.nextInt(3);case MANTA,TURTLE->1+r.nextInt(2);default->1;};
        spawn(w,p,pick,18,44,sea,group);
    }
    private static void add(List<SeaCreatureEntity.Kind> o,List<Integer> wts,Map<SeaCreatureEntity.Kind,Integer> c,SeaCreatureEntity.Kind k,int weight,int cap){if(c.getOrDefault(k,0)<cap&&weight>0){o.add(k);wts.add(weight);}}
    /** Acha água (ou uma praia, para caranguejos) num rumo aleatório; desiste em silêncio depois de algumas tentativas. */
    static int spawn(ServerWorld w,ServerPlayerEntity p,SeaCreatureEntity.Kind kind,int min,int max,int sea,int group){
        var r=w.random;
        for(int attempt=0;attempt<4;attempt++){
            double a=r.nextDouble()*Math.PI*2,d=min+r.nextInt(max-min+1);
            int x=MathHelper.floor(p.getX()+Math.cos(a)*d),z=MathHelper.floor(p.getZ()+Math.sin(a)*d);
            if(!w.isChunkLoaded(ChunkSectionPos.getSectionCoord(x),ChunkSectionPos.getSectionCoord(z)))continue;
            int floor=w.getTopY(Heightmap.Type.OCEAN_FLOOR,x,z),depth=sea-floor;
            int y=switch(kind){
                case CRAB->floor;
                case WHALE->depth<14?Integer.MIN_VALUE:Math.max(floor+4,sea-8);
                case MANTA->depth<6?Integer.MIN_VALUE:Math.min(sea-3,floor+2+r.nextInt(5));
                default->depth<5?Integer.MIN_VALUE:floor+2+r.nextInt(Math.max(1,depth-3));
            };
            if(y==Integer.MIN_VALUE)continue;
            var at=new BlockPos(x,y,z);
            boolean water=w.getFluidState(at).isIn(FluidTags.WATER);
            if(kind==SeaCreatureEntity.Kind.CRAB?!(water||w.isAir(at)&&w.getBiome(at).isIn(BiomeTags.IS_BEACH)):!water)continue;
            SeaCreatureEntity lead=null;int made=0;
            for(int i=0;i<group;i++){
                var e=OceanLife.TYPES.get(kind).create(w);if(e==null)break;
                double ox=i==0?0:r.nextGaussian()*1.6,oz=i==0?0:r.nextGaussian()*1.6,oy=kind==SeaCreatureEntity.Kind.JELLY?r.nextGaussian():0;
                e.refreshPositionAndAngles(x+.5+ox,y+oy,z+.5+oz,r.nextFloat()*360,0);
                if(!w.isSpaceEmpty(e))continue;
                e.initialize(w,w.getLocalDifficulty(at),SpawnReason.NATURAL,null);
                if(lead==null)lead=e;else e.follow(lead);
                w.spawnEntity(e);made++;
            }
            if(made>0){SPAWNED.merge(kind,made,Integer::sum);return made;}
        }
        return 0;
    }
    private static void pod(ServerWorld w,ServerPlayerEntity p,int sea){
        var r=w.random;double a=r.nextDouble()*Math.PI*2,d=24+r.nextInt(16);
        int x=MathHelper.floor(p.getX()+Math.cos(a)*d),z=MathHelper.floor(p.getZ()+Math.sin(a)*d);
        if(!w.isChunkLoaded(ChunkSectionPos.getSectionCoord(x),ChunkSectionPos.getSectionCoord(z))||sea-w.getTopY(Heightmap.Type.OCEAN_FLOOR,x,z)<6)return;
        var at=new BlockPos(x,sea-2,z);if(!w.getFluidState(at).isIn(FluidTags.WATER))return;
        int n=3+r.nextInt(3);
        for(int i=0;i<n;i++){var d0=EntityType.DOLPHIN.create(w);if(d0==null)return;d0.refreshPositionAndAngles(x+.5+r.nextGaussian()*2,sea-2,z+.5+r.nextGaussian()*2,(float)Math.toDegrees(a),0);d0.initialize(w,w.getLocalDifficulty(at),SpawnReason.EVENT,null);w.spawnEntity(d0);}
        dolphinPods++;
    }
    private SeaLifeDirector(){}
}
