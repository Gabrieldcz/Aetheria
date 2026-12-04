package com.aetheria.ocean;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.block.Blocks;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.structure.PoolStructurePiece;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.structure.pool.StructurePool;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.gen.YOffset;
import net.minecraft.world.gen.chunk.VerticalBlockSample;
import net.minecraft.world.gen.heightprovider.ConstantHeightProvider;
import net.minecraft.world.gen.structure.JigsawStructure;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.gen.structure.StructureType;
import java.util.ArrayList;
import java.util.Optional;

/** Locais oceânicos pequenos repousam no fundo do mar e mantêm pelo menos oito blocos de água acima do teto. */
public final class SubmergedRegionalStructure extends Structure {
    public static final MapCodec<SubmergedRegionalStructure> CODEC=RecordCodecBuilder.mapCodec(i -> i.group(
            configCodecBuilder(i),StructurePool.REGISTRY_CODEC.fieldOf("start_pool").forGetter(s -> s.pool),
            Codec.intRange(1,20).fieldOf("entrance_x").forGetter(s -> s.entranceX),
            Codec.BOOL.optionalFieldOf("buried_vault",false).forGetter(s -> s.vault),
            Codec.intRange(8,24).optionalFieldOf("min_water_cover",8).forGetter(s -> s.cover),
            BlockPos.CODEC.fieldOf("air_refuge").forGetter(s -> s.refuge)
    ).apply(i,SubmergedRegionalStructure::new));
    public static final StructureType<SubmergedRegionalStructure> TYPE=() -> CODEC;
    private final RegistryEntry<StructurePool> pool;
    private final int entranceX,cover;
    private final boolean vault;
    private final BlockPos refuge;

    public SubmergedRegionalStructure(Config config,RegistryEntry<StructurePool> pool,int entranceX,boolean vault,int cover,BlockPos refuge) {
        super(config);this.pool=pool;this.entranceX=entranceX;this.vault=vault;this.cover=cover;this.refuge=refuge;
    }
    public BlockPos entranceOutside(PoolStructurePiece piece) {
        return piece.getPos().add(StructureTemplate.transformAround(new BlockPos(entranceX,vault?9:1,vault?12:-1),
                BlockMirror.NONE,piece.getRotation(),BlockPos.ORIGIN));
    }
    public int minWaterCover() {return cover;}
    public BlockPos airRefuge(PoolStructurePiece piece) {
        return piece.getPos().add(StructureTemplate.transformAround(refuge,BlockMirror.NONE,piece.getRotation(),BlockPos.ORIGIN));
    }
    private static boolean solid(VerticalBlockSample sample,int y) {
        var s=sample.getState(y);
        return !s.isAir() && s.getFluidState().isEmpty() && !s.isOf(Blocks.BEDROCK)
                && !s.isOf(Blocks.ICE) && !s.isOf(Blocks.PACKED_ICE) && !s.isOf(Blocks.BLUE_ICE);
    }
    private static int seabed(VerticalBlockSample sample,int sea,int bottom) {
        for(int y=sea-2;y>=bottom+4;y--)if(solid(sample,y) && sample.getState(y+1).getFluidState().isIn(FluidTags.WATER))return y;
        return Integer.MIN_VALUE;
    }
    @Override protected Optional<StructurePosition> getStructurePosition(Context c) {
        var habitat=c.biomeSource().getBiome(c.chunkPos().getStartX()>>2,8,c.chunkPos().getStartZ()>>2,c.noiseConfig().getMultiNoiseSampler());
        if(!getValidBiomes().contains(habitat))return Optional.empty();
        var located=new JigsawStructure(config,pool,1,ConstantHeightProvider.create(YOffset.fixed(48)),false).getStructurePosition(c);
        if(located.isEmpty())return Optional.empty();
        var pieces=located.get().generate();
        if(pieces.isEmpty() || !(pieces.toList().pieces().getFirst() instanceof PoolStructurePiece piece))return Optional.empty();
        var bounds=pieces.getBoundingBox();int sea=c.chunkGenerator().getSeaLevel();
        var columns=new ArrayList<VerticalBlockSample>();var heights=new ArrayList<Integer>();
        for(int x:new int[]{bounds.getCenter().getX(),bounds.getMinX(),bounds.getMaxX()})
            for(int z:new int[]{bounds.getCenter().getZ(),bounds.getMinZ(),bounds.getMaxZ()}) {
                var sample=c.chunkGenerator().getColumnSample(x,z,c.world(),c.noiseConfig());
                int ground=seabed(sample,sea,c.world().getBottomY());
                if(ground==Integer.MIN_VALUE)return Optional.empty();
                columns.add(sample);heights.add(ground);
                if(columns.size()==1 && ground-(vault?8:0)+bounds.getBlockCountY()-1>sea-cover)return Optional.empty();
            }
        var base=SeafloorSiteRules.base(heights.stream().mapToInt(Integer::intValue).toArray(),bounds.getBlockCountY()-1,
                sea,cover,c.world().getBottomY(),vault);
        if(base.isEmpty())return Optional.empty();
        for(var sample:columns)if(!solid(sample,base.getAsInt()) && !solid(sample,base.getAsInt()-1))return Optional.empty();
        int shift=base.getAsInt()-bounds.getMinY();pieces.shift(shift);
        var entry=entranceOutside(piece);
        var approach=c.chunkGenerator().getColumnSample(entry.getX(),entry.getZ(),c.world(),c.noiseConfig());
        if(!approach.getState(entry.getY()).getFluidState().isIn(FluidTags.WATER)
                || !approach.getState(entry.getY()+1).getFluidState().isIn(FluidTags.WATER))return Optional.empty();
        var biome=c.biomeSource().getBiome(entry.getX()>>2,entry.getY()>>2,entry.getZ()>>2,c.noiseConfig().getMultiNoiseSampler());
        if(!getValidBiomes().contains(biome))return Optional.empty();
        return Optional.of(new StructurePosition(entry,Either.right(pieces)));
    }
    @Override public StructureType<?> getType() {return TYPE;}
}
