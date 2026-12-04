package com.aetheria.ocean;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.structure.PoolStructurePiece;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.structure.pool.StructurePool;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.gen.YOffset;
import net.minecraft.world.gen.heightprovider.ConstantHeightProvider;
import net.minecraft.world.gen.structure.*;
import java.util.Optional;

/** Gera o santuário autoral já existente apenas onde ele estiver submerso e acessível. */
public final class SubmergedSanctumStructure extends Structure {
    public static final MapCodec<SubmergedSanctumStructure> CODEC=RecordCodecBuilder.mapCodec(i->i.group(
            configCodecBuilder(i),
            StructurePool.REGISTRY_CODEC.fieldOf("start_pool").forGetter(s->s.pool),
            Codec.intRange(8,32).optionalFieldOf("min_water_cover",12).forGetter(s->s.cover)
    ).apply(i,SubmergedSanctumStructure::new));
    public static final StructureType<SubmergedSanctumStructure> TYPE=()->CODEC;
    private final RegistryEntry<StructurePool> pool;
    private final int cover;
    private static final java.util.concurrent.ConcurrentHashMap<String,java.util.concurrent.atomic.LongAdder> REJECTIONS=new java.util.concurrent.ConcurrentHashMap<>();
    private static Optional<StructurePosition> reject(String reason){
        if(Boolean.getBoolean("aetheria.contentAudit"))REJECTIONS.computeIfAbsent(reason,k->new java.util.concurrent.atomic.LongAdder()).increment();
        return Optional.empty();
    }
    public static String diagnostics(){return REJECTIONS.toString();}
    public SubmergedSanctumStructure(Config config,RegistryEntry<StructurePool> pool,int cover){super(config);this.pool=pool;this.cover=cover;}
    @Override protected Optional<StructurePosition> getStructurePosition(Context context){
        var biome=context.biomeSource().getBiome((context.chunkPos().getStartX()+8)>>2,8,(context.chunkPos().getStartZ()+8)>>2,context.noiseConfig().getMultiNoiseSampler());
        if(!getValidBiomes().contains(biome))return reject("outside_deep_habitat");
        var delegate=new JigsawStructure(config,pool,1,ConstantHeightProvider.create(YOffset.fixed(-9)),false,Heightmap.Type.OCEAN_FLOOR_WG);
        var located=delegate.getStructurePosition(context);
        if(located.isEmpty())return reject("pool_unavailable");
        var position=located.get();var pieces=position.generate();
        if(pieces.isEmpty())return reject("empty_pieces");
        var bounds=pieces.getBoundingBox();int sea=context.chunkGenerator().getSeaLevel();
        int shift=Math.min(0,sea-cover-bounds.getMaxY());
        if(shift<0){pieces.shift(shift);bounds=pieces.getBoundingBox();}
        // Inclui as margens vazias do template: o teste é conservador de propósito.
        if(bounds.getMaxY()>sea-cover||bounds.getMinY()<context.world().getBottomY()+2)return reject("insufficient_water_cover");
        int[] xs={bounds.getMinX(),bounds.getCenter().getX(),bounds.getMaxX()};
        int[] zs={bounds.getMinZ(),bounds.getCenter().getZ(),bounds.getMaxZ()};
        for(int x:xs)for(int z:zs){
            int floor=context.chunkGenerator().getHeightOnGround(x,z,Heightmap.Type.OCEAN_FLOOR_WG,context.world(),context.noiseConfig());
            if(floor<bounds.getMinY()+2||floor>bounds.getMinY()+17)return reject("unsupported_or_steep_seabed");
        }
        var first=pieces.toList().pieces().getFirst();
        if(!(first instanceof PoolStructurePiece piece))return reject("unexpected_piece");
        var outside=piece.getPos().add(StructureTemplate.transformAround(new BlockPos(32,15,-1),BlockMirror.NONE,piece.getRotation(),BlockPos.ORIGIN));
        int entranceFloor=context.chunkGenerator().getHeightOnGround(outside.getX(),outside.getZ(),Heightmap.Type.OCEAN_FLOOR_WG,context.world(),context.noiseConfig());
        if(entranceFloor>outside.getY()||outside.getY()+2>sea-cover)return reject("entrance_buried_or_shallow");
        return Optional.of(new StructurePosition(position.position().add(0,shift,0),Either.right(pieces)));
    }
    @Override public StructureType<?> getType(){return TYPE;}
}
