package com.aetheria.ocean;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.math.*;
import net.minecraft.world.Heightmap;
import net.minecraft.world.gen.chunk.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.gen.structure.*;
import java.util.Optional;
import java.util.function.BiPredicate;

/** Places one wreck site per start: the seabed is sampled under each hull, and sites too steep, too shallow or too deep are skipped. */
public final class ShipwreckStructure extends Structure {
    public static final MapCodec<ShipwreckStructure> CODEC=RecordCodecBuilder.mapCodec(i->i.group(configCodecBuilder(i),
        Codec.STRING.xmap(ShipwreckLayout.Kind::of,ShipwreckLayout.Kind::id).fieldOf("kind").forGetter(s->s.kind)).apply(i,ShipwreckStructure::new));
    public static final StructureType<ShipwreckStructure> TYPE=()->CODEC;
    /** Other features can veto a site (seed, chunk); the Atlantis-style structure sets are also kept clear automatically. */
    public static volatile BiPredicate<Long,ChunkPos> EXCLUDE=(seed,pos)->false;
    /** Centre of the Atlantis city once its site is chosen (refreshed by OceanLife from AtlantisSite.known). */
    public static volatile BlockPos reserved;
    private static final int CLEARANCE_CHUNKS=13;
    private final ShipwreckLayout.Kind kind;
    public ShipwreckStructure(Config config,ShipwreckLayout.Kind kind){super(config);this.kind=kind;}
    public ShipwreckLayout.Kind kind(){return kind;}
    @Override protected Optional<StructurePosition> getStructurePosition(Context c){
        if(nearReserved(c))return Optional.empty();
        var cp=c.chunkPos();var r=c.random();int x=cp.getStartX()+4+r.nextInt(8),z=cp.getStartZ()+4+r.nextInt(8);
        long seed=r.nextLong();var gen=c.chunkGenerator();int sea=gen.getSeaLevel();
        var specs=ShipwreckLayout.layout(kind,seed);int[] floors=new int[specs.size()];
        for(int i=0;i<specs.size();i++){
            var s=specs.get(i);int hx=x+s.dx(),hz=z+s.dz(),half=s.len()/2;double a=Math.toRadians(s.yaw()+90);
            int ax=(int)Math.round(Math.cos(a)*half),az=(int)Math.round(Math.sin(a)*half);
            int f0=floor(c,hx,hz),f1=floor(c,hx+ax,hz+az),f2=floor(c,hx-ax,hz-az);
            int lo=Math.min(f0,Math.min(f1,f2)),hi=Math.max(f0,Math.max(f1,f2));
            if(kind==ShipwreckLayout.Kind.BEACHED){
                // Half on the sand, half in the surf: the centre sits at the waterline and one end reaches the water.
                if(f0<sea-2||f0>sea+2||hi-lo>5||lo>=sea)return Optional.empty();
            }else{
                if(hi-lo>Math.max(3,s.len()/6)||sea-hi<kind.minDepth||sea-lo>kind.maxDepth)return Optional.empty();
            }
            floors[i]=(f0*2+lo+hi)/4;
        }
        var biome=c.biomeSource().getBiome(net.minecraft.world.biome.source.BiomeCoords.fromBlock(x),net.minecraft.world.biome.source.BiomeCoords.fromBlock(floors[0]),net.minecraft.world.biome.source.BiomeCoords.fromBlock(z),c.noiseConfig().getMultiNoiseSampler());
        String path=biome.getKey().map(k->k.getValue().getPath()).orElse("");
        int climate=path.contains("warm")?ShipwreckPiece.WARM:path.contains("cold")||path.contains("frozen")||path.contains("snowy")?ShipwreckPiece.COLD:ShipwreckPiece.TEMPERATE;
        var piece=new ShipwreckPiece(kind,seed,x,z,climate,floors);
        return Optional.of(new StructurePosition(new BlockPos(x,floors[0],z),collector->collector.addPiece(piece)));
    }
    private static int floor(Context c,int x,int z){return c.chunkGenerator().getHeightOnGround(x,z,Heightmap.Type.OCEAN_FLOOR_WG,c.world(),c.noiseConfig());}
    /** Keeps wrecks ~200 blocks clear of any structure set named for Atlantis, wherever its random spread lands. */
    private static boolean nearReserved(Context c){
        if(EXCLUDE.test(c.seed(),c.chunkPos()))return true;
        var city=reserved;
        if(city!=null&&Math.abs(ChunkSectionPos.getSectionCoord(city.getX())-c.chunkPos().x)<=CLEARANCE_CHUNKS&&Math.abs(ChunkSectionPos.getSectionCoord(city.getZ())-c.chunkPos().z)<=CLEARANCE_CHUNKS)return true;
        var sets=c.dynamicRegistryManager().getOptional(RegistryKeys.STRUCTURE_SET);if(sets.isEmpty())return false;
        for(var e:sets.get().getEntrySet()){
            String id=e.getKey().getValue().getPath();if(!id.contains("atlantis")&&!id.contains("atlantida"))continue;
            if(!(e.getValue().placement() instanceof RandomSpreadStructurePlacement p))continue;
            int cx=c.chunkPos().x,cz=c.chunkPos().z,sp=p.getSpacing();
            for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
                var start=p.getStartChunk(c.seed(),cx+dx*sp,cz+dz*sp);
                if(Math.abs(start.x-cx)<=CLEARANCE_CHUNKS&&Math.abs(start.z-cz)<=CLEARANCE_CHUNKS)return true;
            }
        }
        return false;
    }
    @Override public StructureType<?> getType(){return TYPE;}
}
