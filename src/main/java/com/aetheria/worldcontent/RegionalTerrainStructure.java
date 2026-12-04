package com.aetheria.worldcontent;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.block.Blocks;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.structure.PoolStructurePiece;
import net.minecraft.structure.StructurePiecesList;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.structure.pool.StructurePool;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.YOffset;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.chunk.VerticalBlockSample;
import net.minecraft.world.gen.heightprovider.ConstantHeightProvider;
import net.minecraft.world.gen.structure.JigsawStructure;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.gen.structure.StructureType;

import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Reserva volumes de caverna secos ou locais de ilha com apoio, em vez de confiar num heightmap de superfície. */
public final class RegionalTerrainStructure extends Structure {
    public enum Terrain implements net.minecraft.util.StringIdentifiable {
        NETHER, CAVES, END;
        @Override public String asString() { return name().toLowerCase(java.util.Locale.ROOT); }
    }
    public static final MapCodec<RegionalTerrainStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            configCodecBuilder(i),
            StructurePool.REGISTRY_CODEC.fieldOf("start_pool").forGetter(s -> s.pool),
            Codec.intRange(1,16).fieldOf("entrance_x").forGetter(s -> s.entranceX),
            Codec.intRange(0,8).optionalFieldOf("entrance_z",0).forGetter(s -> s.entranceZ),
            Codec.BOOL.optionalFieldOf("buried_vault", false).forGetter(s -> s.vault),
            net.minecraft.util.StringIdentifiable.createCodec(Terrain::values).optionalFieldOf("terrain",Terrain.NETHER).forGetter(s -> s.terrain)
    ).apply(i, RegionalTerrainStructure::new));
    // Mantém legível o identificador original do codec para os mundos descartáveis de desenvolvimento da 0.12.
    public static final StructureType<RegionalTerrainStructure> LEGACY_NETHER_TYPE = () -> CODEC;
    public static final StructureType<RegionalTerrainStructure> TYPE = () -> CODEC;
    private final RegistryEntry<StructurePool> pool;
    private final int entranceX;
    private final int entranceZ;
    private final boolean vault;
    private final Terrain terrain;

    public RegionalTerrainStructure(Config config, RegistryEntry<StructurePool> pool, int entranceX, int entranceZ, boolean vault, Terrain terrain) {
        super(config);
        this.pool = pool;
        this.entranceX = entranceX;
        this.entranceZ = entranceZ;
        this.vault = vault;
        this.terrain = terrain;
    }

    private static VerticalBlockSample column(Context context, int x, int z) {
        return context.chunkGenerator().getColumnSample(x, z, context.world(), context.noiseConfig());
    }

    private static boolean solid(VerticalBlockSample column, int y) {
        var state = column.getState(y);
        return !state.isAir() && state.getFluidState().isEmpty() && !state.isOf(Blocks.BEDROCK);
    }

    private static BlockPos transformed(PoolStructurePiece piece, int x, int y, int z) {
        return piece.getPos().add(StructureTemplate.transformAround(new BlockPos(x,y,z),
                BlockMirror.NONE, piece.getRotation(), BlockPos.ORIGIN));
    }

    public BlockPos entranceOutside(PoolStructurePiece piece) {
        return transformed(piece,entranceX,vault ? 9 : 1,vault ? 12 : entranceZ-1);
    }

    public boolean isVault() { return vault; }

    public BlockPos vaultStair(PoolStructurePiece piece, int lane, int rise) {
        return transformed(piece,lane,rise,rise);
    }

    public static List<BlockPos> netherLookoutStairClearance(PoolStructurePiece tower) {
        var cells=new ArrayList<BlockPos>();
        for(int flight=0;flight<3;flight++)for(int n=0;n<4;n++)for(int lane=0;lane<2;lane++) {
            int x=flight%2==0?2+n:5-n;
            int z=(flight%2==0?2:5)+lane+3;
            var stair=tower.getPos().add(StructureTemplate.transformAround(new BlockPos(x,flight*4+n+1,z),
                    BlockMirror.NONE,tower.getRotation(),BlockPos.ORIGIN));
            for(int dy=1;dy<=3;dy++)cells.add(stair.up(dy));
        }
        return cells;
    }

    public static int clearNetherLookoutStairClearance(StructureWorldAccess world,PoolStructurePiece tower,
                                                       BlockBox chunkBox,int flags) {
        int changed=0;
        for(var at:netherLookoutStairClearance(tower))if(chunkBox.contains(at)&&!world.getBlockState(at).isAir()) {
            world.setBlockState(at,Blocks.AIR.getDefaultState(),flags);
            changed++;
        }
        return changed;
    }

    @Override protected Optional<StructurePosition> getStructurePosition(Context context) {
        var habitat = context.biomeSource().getBiome(context.chunkPos().getStartX() >> 2,12,
                context.chunkPos().getStartZ() >> 2,context.noiseConfig().getMultiNoiseSampler());
        if (terrain != Terrain.CAVES && !getValidBiomes().contains(habitat)) return Optional.empty();
        // Uma altura provisória fixa impede que o WORLD_SURFACE_WG escolha Y=127.
        var delegate = new JigsawStructure(config, pool, 1,
                ConstantHeightProvider.create(YOffset.fixed(48)), false);
        var located = delegate.getStructurePosition(context);
        if (located.isEmpty()) return Optional.empty();
        var position = located.get();
        var pieces = position.generate();
        if (pieces.isEmpty() || !(pieces.toList().pieces().getFirst() instanceof PoolStructurePiece piece))
            return Optional.empty();
        var bounds = pieces.getBoundingBox();
        int height = bounds.getMaxY() - bounds.getMinY();
        var entrance = transformed(piece, entranceX, vault ? 9 : 1, vault ? 12 : entranceZ-1);
        var exit = vault ? transformed(piece,entranceX,9,13) : transformed(piece,entranceX,1,-1);
        if(terrain==Terrain.CAVES) {
            // O ruído de bioma é muito mais barato do que montar uma densidade vertical completa
            // column. Do not request columns where no underground habitat exists.
            boolean caveHabitat=false;
            for(int y=Math.max(-52,context.world().getBottomY()+4);y<=48;y+=4) {
                var biome=context.biomeSource().getBiome(entrance.getX()>>2,y>>2,entrance.getZ()>>2,
                        context.noiseConfig().getMultiNoiseSampler());
                if(getValidBiomes().contains(biome)) {caveHabitat=true;break;}
            }
            if(!caveHabitat)return Optional.empty();
        }
        var samples = new HashMap<Long,VerticalBlockSample>();
        java.util.function.BiFunction<Integer,Integer,VerticalBlockSample> sampleAt=(x,z) ->
                samples.computeIfAbsent(BlockPos.asLong(x,0,z),key -> column(context,x,z));
        var center = sampleAt.apply(bounds.getCenter().getX(),bounds.getCenter().getZ());
        // Verifica o bioma na altura real da caverna, não no teto nem num Y de ruído fixo.
        int clearance = vault ? Math.max(3,height-8) : height;
        int minFloor=terrain==Terrain.CAVES ? Math.max(-52,context.world().getBottomY()+4) : CavernSiteRules.MIN_FLOOR;
        int maxTop=terrain==Terrain.CAVES ? 48 : CavernSiteRules.MAX_TOP;
        for (int ground = maxTop - clearance; ground >= minFloor; ground--) {
            int floor = vault ? ground - 8 : ground;
            if (floor < Math.max(minFloor,context.world().getBottomY() + 4) || floor + height > maxTop) continue;
            // Rejeita colunas implausíveis e biomas na altura errada antes de pedir
            // as dez colunas de ruído adicionais da área completa. Em cavernas,
            // o locate nativo, de outro modo, gasta a maior parte do tempo em locais impossíveis.
            if (!CavernSiteRules.supportedDrySpace(ground,terrain==Terrain.CAVES?3:clearance,minFloor,maxTop,
                    y -> solid(center,y),y -> center.getState(y).isAir()))continue;
            var biome = context.biomeSource().getBiome(entrance.getX() >> 2,(ground+1) >> 2,
                    entrance.getZ() >> 2,context.noiseConfig().getMultiNoiseSampler());
            if (!getValidBiomes().contains(biome)) continue;
            boolean valid = true;
            for (int x : new int[]{bounds.getMinX(),bounds.getCenter().getX(),bounds.getMaxX()}) {
              for (int z : new int[]{bounds.getMinZ(),bounds.getCenter().getZ(),bounds.getMaxZ()}) {
                var sample=sampleAt.apply(x,z);
                boolean room=terrain==Terrain.CAVES
                        ? CavernSiteRules.supportedDryExcavation(ground,clearance,minFloor,maxTop,
                            y -> solid(sample,y),y -> sample.getState(y).isAir(),
                            y -> sample.getState(y).getFluidState().isEmpty() && !sample.getState(y).isOf(Blocks.BEDROCK))
                        : CavernSiteRules.supportedDrySpace(ground,clearance,minFloor,maxTop,
                            y -> solid(sample,y),y -> sample.getState(y).isAir());
                if(!room) {valid=false;break;}
                if (vault && !solid(sample,floor) && !solid(sample,floor-1)) { valid=false;break; }
              }
              if(!valid)break;
            }
            if (!valid) continue;
            var entryColumn = sampleAt.apply(entrance.getX(),entrance.getZ());
            var exitColumn = sampleAt.apply(exit.getX(),exit.getZ());
            if (!solid(exitColumn,ground) && !solid(exitColumn,ground-1)) continue;
            for (var sample : new VerticalBlockSample[]{entryColumn,exitColumn}) {
                if (!CavernSiteRules.supportedDrySpace(ground,3,minFloor,maxTop,
                        y -> solid(sample,y),y -> sample.getState(y).isAir())) { valid = false; break; }
            }
            if (!valid) continue;
            int shift = floor - bounds.getMinY();
            pieces.shift(shift);
            return Optional.of(new StructurePosition(new BlockPos(entrance.getX(),ground+1,entrance.getZ()),
                    Either.right(pieces)));
        }
        return Optional.empty();
    }

    @Override public void postPlace(StructureWorldAccess world, StructureAccessor accessor, ChunkGenerator generator,
                                    Random random, BlockBox chunkBox, ChunkPos chunkPos, StructurePiecesList pieces) {
        if (vault) {
            if(terrain==Terrain.NETHER)for(var piece:pieces.pieces()) {
                var box=piece.getBoundingBox();int y=box.getMinY()+8;
                for(int x=Math.max(box.getMinX(),chunkBox.getMinX());x<=Math.min(box.getMaxX(),chunkBox.getMaxX());x++)
                    for(int z=Math.max(box.getMinZ(),chunkBox.getMinZ());z<=Math.min(box.getMaxZ(),chunkBox.getMaxZ());z++) {
                        var cap=new BlockPos(x,y,z);
                        if(!world.getBlockState(cap).isOf(Blocks.NETHERRACK))continue;
                        var biome=world.getBiome(cap).getKey().orElseThrow().getValue().getPath();
                        var surface=switch(biome) {case "crimson_forest" -> Blocks.CRIMSON_NYLIUM;case "warped_forest" -> Blocks.WARPED_NYLIUM;
                            case "soul_sand_valley" -> Blocks.SOUL_SOIL;case "basalt_deltas" -> Blocks.BASALT;default -> Blocks.NETHERRACK;};
                        world.setBlockState(cap,surface.getDefaultState(),2);
                    }
            }
            return;
        }
        boolean lookout=pool.getKey().map(key->key.getValue().getPath().endsWith("_lookout")).orElse(false);
        if(terrain==Terrain.NETHER&&lookout)for(var piece:pieces.pieces())
            if(piece instanceof PoolStructurePiece tower)clearNetherLookoutStairClearance(world,tower,chunkBox,2);
        // Completa fundações baixas onde o chão da caverna varia em até três blocos.
        for (var piece : pieces.pieces()) {
            var box = piece.getBoundingBox();
            for (int x = Math.max(box.getMinX(),chunkBox.getMinX()); x <= Math.min(box.getMaxX(),chunkBox.getMaxX()); x++)
                for (int z = Math.max(box.getMinZ(),chunkBox.getMinZ()); z <= Math.min(box.getMaxZ(),chunkBox.getMaxZ()); z++) {
                    var floor = new BlockPos(x,box.getMinY(),z);
                    if (!world.getBlockState(floor).isSolidBlock(world,floor)) continue;
                    for (int n = 1; n <= CavernSiteRules.MAX_FOUNDATION_DEPTH; n++) {
                        var below = floor.down(n);
                        if (!chunkBox.contains(below) || !world.getBlockState(below).isAir()) break;
                        var support=switch(terrain) {case NETHER -> Blocks.POLISHED_BLACKSTONE_BRICKS;case END -> Blocks.END_STONE_BRICKS;case CAVES -> Blocks.TUFF_BRICKS;};
                        world.setBlockState(below,support.getDefaultState(),2);
                    }
                }
        }
    }

    @Override public StructureType<?> getType() { return terrain==Terrain.NETHER ? LEGACY_NETHER_TYPE : TYPE; }
}
