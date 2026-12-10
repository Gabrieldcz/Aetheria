package com.aetheria.expansion;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LeavesBlock;
import net.minecraft.block.VineBlock;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

/**
 * F15: the swamp cypress, the Charco Profundo's own tree. It stands in shallow water or on the wet bank: a trunk that
 * flares to three by three at its foot, rises 11 to 16 blocks, and spreads a flat, ragged crown in two tiers; grey moss
 * (vines) hangs in curtains under the crown, and around the foot "knees" of root poke up out of the water. Lily pads
 * float around it. Only on mud, dirt, clay or grass under at most three blocks of water.
 */
public final class CypressFeature extends Feature<DefaultFeatureConfig> {
    public static final CypressFeature INSTANCE=new CypressFeature();
    private CypressFeature(){super(DefaultFeatureConfig.CODEC);}
    private static final boolean QA=Boolean.getBoolean("aetheria.isolatedQa");
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger("aetheria-land");

    private static boolean soil(BlockState s){
        return s.isOf(Blocks.MUD)||s.isOf(Blocks.DIRT)||s.isOf(Blocks.GRASS_BLOCK)||s.isOf(Blocks.CLAY)||s.isOf(Blocks.COARSE_DIRT)||s.isOf(Blocks.MUDDY_MANGROVE_ROOTS);
    }
    /** Air, water or a plant: room for wood or leaves. */
    private static boolean free(StructureWorldAccess w,BlockPos p){
        var s=w.getBlockState(p);return s.isAir()||s.isOf(Blocks.WATER)||s.isReplaceable()||s.isIn(net.minecraft.registry.tag.BlockTags.LEAVES);
    }
    private static void wood(StructureWorldAccess w,BlockPos p,BlockState s){if(free(w,p))w.setBlockState(p,s,Block.NOTIFY_LISTENERS);}

    @Override public boolean generate(FeatureContext<DefaultFeatureConfig> context){
        var w=context.getWorld();Random r=context.getRandom();var o=context.getOrigin();
        int floor=w.getTopY(Heightmap.Type.OCEAN_FLOOR,o.getX(),o.getZ());
        BlockPos base=new BlockPos(o.getX(),floor,o.getZ());
        if(!soil(w.getBlockState(base.down())))return false;
        int water=0;while(water<5&&w.getFluidState(base.up(water)).isIn(FluidTags.WATER))water++;
        if(water>3||!w.getBlockState(base.up(water)).isAir())return false;
        int height=11+r.nextInt(6);
        for(int y=0;y<height;y++)if(!free(w,base.up(y)))return false;
        BlockState log=Blocks.SPRUCE_LOG.getDefaultState(),wood=Blocks.SPRUCE_WOOD.getDefaultState();
        // The flared foot: a three by three of wood, two or three high, its corners lower.
        int flare=Math.max(2,water+1);
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
            int h=dx!=0&&dz!=0?flare-1:flare;
            for(int y=0;y<h;y++)wood(w,base.add(dx,y,dz),wood);
        }
        for(int y=0;y<height;y++)wood(w,base.up(y),log);
        // Knees: stumps of root around the foot, out of the water.
        int knees=4+r.nextInt(5);
        for(int i=0;i<knees;i++){
            double a=r.nextDouble()*Math.PI*2;int d=2+r.nextInt(3);
            BlockPos k=base.add((int)Math.round(Math.cos(a)*d),0,(int)Math.round(Math.sin(a)*d));
            int g=w.getTopY(Heightmap.Type.OCEAN_FLOOR,k.getX(),k.getZ());
            if(!soil(w.getBlockState(new BlockPos(k.getX(),g-1,k.getZ()))))continue;
            int kh=(base.getY()+water-g)+1+r.nextInt(2);
            for(int y=0;y<kh;y++)wood(w,new BlockPos(k.getX(),g+y,k.getZ()),Blocks.STRIPPED_SPRUCE_LOG.getDefaultState());
        }
        // The crown: two flat, ragged tiers of leaves, the lower one broader; a few limbs reach out under it.
        BlockState leaves=Blocks.MANGROVE_LEAVES.getDefaultState().with(LeavesBlock.PERSISTENT,true);
        int top=base.getY()+height;
        int[][] tiers={{top-3,5},{top-1,3},{top,2}};
        for(int[] t:tiers){
            int y=t[0],rad=t[1];
            for(int dx=-rad;dx<=rad;dx++)for(int dz=-rad;dz<=rad;dz++){
                double d=Math.hypot(dx,dz);
                if(d>rad+.3||d>rad-.7&&r.nextInt(3)==0)continue;
                BlockPos p=new BlockPos(base.getX()+dx,y,base.getZ()+dz);
                if(w.getBlockState(p).isAir())w.setBlockState(p,leaves,Block.NOTIFY_LISTENERS);
            }
        }
        for(Direction f:Direction.Type.HORIZONTAL){
            if(r.nextInt(3)==0)continue;
            for(int k=1;k<=3;k++)wood(w,base.up(height-4).offset(f,k),log.with(Properties.AXIS,f.getAxis()));
        }
        // Grey moss: curtains of vine on the crown's sides, hung as the game's own swamp vines are - each strand held by
        // the leaf beside its top, and every piece below it by the piece above, on the same face.
        for(int i=0;i<40;i++){
            int dx=r.nextInt(13)-6,dz=r.nextInt(13)-6;
            BlockPos leaf=new BlockPos(base.getX()+dx,top-3,base.getZ()+dz);
            if(!w.getBlockState(leaf).isIn(net.minecraft.registry.tag.BlockTags.LEAVES))continue;
            Direction out=Direction.Type.HORIZONTAL.random(r);BlockPos v=leaf.offset(out);
            if(!w.getBlockState(v).isAir())continue;
            BlockState vine=Blocks.VINE.getDefaultState().with(VineBlock.getFacingProperty(out.getOpposite()),true);
            int len=2+r.nextInt(5);
            for(int y=0;y<len;y++){BlockPos q=v.down(y);if(!w.getBlockState(q).isAir())break;w.setBlockState(q,vine,Block.NOTIFY_LISTENERS);}
        }
        if(QA)LOG.info("[land] CYPRESS at {} height={} water={}",base.toShortString(),height,water);
        // Lily pads on the open water around it.
        if(water>0)for(int i=0;i<10;i++){
            BlockPos p=new BlockPos(base.getX()+r.nextInt(11)-5,0,base.getZ()+r.nextInt(11)-5);
            int g=w.getTopY(Heightmap.Type.WORLD_SURFACE,p.getX(),p.getZ());BlockPos at=new BlockPos(p.getX(),g,p.getZ());
            if(w.getBlockState(at).isAir()&&w.getBlockState(at.down()).isOf(Blocks.WATER))w.setBlockState(at,Blocks.LILY_PAD.getDefaultState(),Block.NOTIFY_LISTENERS);
        }
        return true;
    }
}
