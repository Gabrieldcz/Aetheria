package com.aetheria.expansion;

import net.minecraft.block.*;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

/**
 * Pequenos marcos que fazem valer a pena andar pela terra: pedregulhos com musgo, troncos caídos com cogumelos, círculos de fadas de
 * cogumelos ou flores, menires desgastados e raros marcos de pedra que indicam um baú enterrado dois blocos abaixo.
 * A paleta segue o bioma (areia e arenito nos desertos, gelo compactado no frio, lama nos pântanos).
 */
public final class LandscapeDetailFeature extends Feature<DefaultFeatureConfig> {
    public LandscapeDetailFeature(){super(DefaultFeatureConfig.CODEC);}

    @Override public boolean generate(FeatureContext<DefaultFeatureConfig> c){
        var w=c.getWorld();var o=c.getOrigin();var r=c.getRandom();
        var below=w.getBlockState(o.down());
        if(!w.getFluidState(o).isEmpty()||!(below.isIn(BlockTags.DIRT)||below.isIn(BlockTags.SAND)||below.isOf(Blocks.SNOW_BLOCK)||below.isOf(Blocks.STONE)||below.isOf(Blocks.GRAVEL)))return false;
        var entry=w.getBiome(o);
        // F12: the kind of land by tag (BiomeKinds), so the realm's own dunes and peaks count too.
        String biome=BiomeKinds.sandOrBeach(entry)?"desert":BiomeKinds.snowy(entry)?"snow":entry.getKey().map(k->k.getValue().getPath()).orElse("plains");
        int roll=r.nextInt(100);
        if(roll<34)return boulder(w,o,r,biome);
        if(roll<58)return fallenLog(w,o,r,biome);
        if(roll<74)return ring(w,o,r,biome);
        if(roll<92)return standingStone(w,o,r,biome);
        return cairn(w,o,r,biome);
    }

    private static boolean desert(String b){return b.contains("desert")||b.contains("badlands")||b.equals("desfiladeiro_rubro")||b.contains("beach");}
    private static boolean cold(String b){return b.contains("snow")||b.contains("frozen")||b.contains("ice")||b.contains("grove")||b.contains("peaks");}
    private static boolean open(StructureWorldAccess w,BlockPos p){var s=w.getBlockState(p);return s.isAir()||s.isReplaceable()&&!s.isLiquid();}
    private static void set(StructureWorldAccess w,BlockPos p,BlockState s){if(open(w,p))w.setBlockState(p,s,2);}

    private static boolean boulder(StructureWorldAccess w,BlockPos o,Random r,String b){
        BlockState main=desert(b)?Blocks.SANDSTONE.getDefaultState():cold(b)?Blocks.PACKED_ICE.getDefaultState():Blocks.COBBLESTONE.getDefaultState();
        BlockState moss=desert(b)?Blocks.SMOOTH_SANDSTONE.getDefaultState():cold(b)?Blocks.SNOW_BLOCK.getDefaultState():Blocks.MOSSY_COBBLESTONE.getDefaultState();
        double rad=1.4+r.nextDouble()*1.4;int R=(int)Math.ceil(rad);
        for(int x=-R;x<=R;x++)for(int y=-1;y<=R;y++)for(int z=-R;z<=R;z++){
            double d=x*x+(y*1.4)*(y*1.4)+z*z;if(d>rad*rad-r.nextDouble())continue;
            var p=o.add(x,y,z);if(!open(w,p)&&y>=0)continue;
            w.setBlockState(p,y>=R-1||r.nextInt(3)==0?moss:main,2);
        }
        if(!desert(b)&&!cold(b))for(int i=0;i<4;i++){var p=o.add(r.nextInt(5)-2,R+1,r.nextInt(5)-2);
            var top=w.getTopPosition(net.minecraft.world.Heightmap.Type.WORLD_SURFACE_WG,p);if(w.getBlockState(top.down()).isOf(Blocks.MOSSY_COBBLESTONE))set(w,top,Blocks.MOSS_CARPET.getDefaultState());}
        return true;
    }

    private static boolean fallenLog(StructureWorldAccess w,BlockPos o,Random r,String b){
        if(desert(b))return boulder(w,o,r,b);
        Block log=b.contains("birch")?Blocks.BIRCH_LOG:b.contains("taiga")||cold(b)?Blocks.SPRUCE_LOG:b.contains("jungle")||b.equals("selva_esmeralda")?Blocks.JUNGLE_LOG:b.contains("dark")?Blocks.DARK_OAK_LOG:b.contains("swamp")||b.contains("mangrove")?Blocks.MANGROVE_LOG:b.contains("savanna")?Blocks.ACACIA_LOG:Blocks.OAK_LOG;
        var dir=Direction.Type.HORIZONTAL.random(r);int len=4+r.nextInt(5);
        for(int i=0;i<len;i++)if(!open(w,o.offset(dir,i))||w.getBlockState(o.offset(dir,i).down()).isAir())return false;
        var axis=dir.getAxis();
        for(int i=0;i<len;i++){
            var p=o.offset(dir,i);w.setBlockState(p,log.getDefaultState().with(PillarBlock.AXIS,axis),2);
            if(r.nextInt(3)==0)set(w,p.up(),r.nextBoolean()?Blocks.BROWN_MUSHROOM.getDefaultState():Blocks.MOSS_CARPET.getDefaultState());
            if(r.nextInt(4)==0)set(w,p.offset(dir.rotateYClockwise()),Blocks.FERN.getDefaultState());
        }
        return true;
    }

    private static boolean ring(StructureWorldAccess w,BlockPos o,Random r,String b){
        if(desert(b))return standingStone(w,o,r,b);
        BlockState[] pool=cold(b)?new BlockState[]{Blocks.LILY_OF_THE_VALLEY.getDefaultState(),Blocks.SWEET_BERRY_BUSH.getDefaultState()}
            :b.contains("forest")||b.contains("taiga")||b.contains("swamp")?new BlockState[]{Blocks.RED_MUSHROOM.getDefaultState(),Blocks.BROWN_MUSHROOM.getDefaultState()}
            :new BlockState[]{Blocks.POPPY.getDefaultState(),Blocks.CORNFLOWER.getDefaultState(),Blocks.OXEYE_DAISY.getDefaultState(),Blocks.ALLIUM.getDefaultState()};
        int rad=3+r.nextInt(2);int placed=0;
        for(int i=0;i<rad*7;i++){double a=i*Math.PI*2/(rad*7);
            var p=w.getTopPosition(net.minecraft.world.Heightmap.Type.WORLD_SURFACE_WG,o.add((int)Math.round(Math.cos(a)*rad),0,(int)Math.round(Math.sin(a)*rad)));
            var s=pool[i%pool.length];if(s.canPlaceAt(w,p)&&open(w,p)){w.setBlockState(p,s,2);placed++;}}
        return placed>0;
    }

    private static boolean standingStone(StructureWorldAccess w,BlockPos o,Random r,String b){
        BlockState base=desert(b)?Blocks.CUT_SANDSTONE.getDefaultState():cold(b)?Blocks.POLISHED_DIORITE.getDefaultState():Blocks.STONE_BRICKS.getDefaultState();
        BlockState worn=desert(b)?Blocks.CHISELED_SANDSTONE.getDefaultState():cold(b)?Blocks.PACKED_ICE.getDefaultState():Blocks.MOSSY_STONE_BRICKS.getDefaultState();
        int stones=r.nextInt(3)==0?3:1;
        for(int k=0;k<stones;k++){
            var at=k==0?o:w.getTopPosition(net.minecraft.world.Heightmap.Type.WORLD_SURFACE_WG,o.add(r.nextInt(9)-4,0,r.nextInt(9)-4));
            int h=2+r.nextInt(3);
            for(int y=0;y<h;y++)set(w,at.up(y),y==h-1&&r.nextBoolean()?Blocks.CHISELED_STONE_BRICKS.getDefaultState():r.nextInt(3)==0?worn:base);
            if(!desert(b)&&!cold(b)&&r.nextBoolean())set(w,at.up(h),Blocks.MOSS_CARPET.getDefaultState());
        }
        return true;
    }

    /** Um marco de pedras empilhadas; dois blocos abaixo do centro espera um baú antigo. */
    private static boolean cairn(StructureWorldAccess w,BlockPos o,Random r,String b){
        BlockState stone=desert(b)?Blocks.SANDSTONE.getDefaultState():Blocks.COBBLESTONE.getDefaultState();
        BlockState top=desert(b)?Blocks.CHISELED_SANDSTONE.getDefaultState():Blocks.MOSSY_COBBLESTONE.getDefaultState();
        for(var d:Direction.Type.HORIZONTAL)set(w,o.offset(d),Blocks.COBBLESTONE_SLAB.getDefaultState());
        set(w,o,stone);set(w,o.up(),stone);set(w,o.up(2),top);
        var chest=o.down(3);
        if(w.getBlockState(chest).isAir()||w.getBlockState(chest).isLiquid())return true;
        w.setBlockState(chest,Blocks.CHEST.getDefaultState().with(ChestBlock.FACING,Direction.NORTH),2);
        if(w.getBlockEntity(chest) instanceof ChestBlockEntity c)c.setLootTable(WildwoodTreeFeature.CACHE,r.nextLong());
        return true;
    }
}
