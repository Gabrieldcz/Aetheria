package com.aetheria.ocean;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.MultifaceGrowthBlock;
import net.minecraft.block.SeaPickleBlock;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

/**
 * F13: a trench in the deep sea: a narrow, winding rift cut 14 to 24 blocks into the floor, about 36 long. Its walls
 * glow with lichen and its floor is dark gravel and clay with clusters of sea pickles, so in the dark it shimmers
 * (the client's deep glow does the rest). A column is only cut where every block of it is solid floor - never next to a
 * cave's air, so no sea pours into a cave below; every block within 21 of the origin's chunk centre.
 */
public final class TrenchFeature extends Feature<DefaultFeatureConfig> {
    public static final TrenchFeature INSTANCE=new TrenchFeature();
    private static final boolean QA=Boolean.getBoolean("aetheria.isolatedQa");
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger("aetheria-sea");
    private TrenchFeature(){super(DefaultFeatureConfig.CODEC);}

    private static boolean solid(StructureWorldAccess w,BlockPos p){
        var b=w.getBlockState(p);return !b.isAir()&&w.getFluidState(p).isEmpty()&&b.isSolidBlock(w,p);
    }

    @Override public boolean generate(FeatureContext<DefaultFeatureConfig> context){
        var w=context.getWorld();var o0=context.getOrigin();
        // From the chunk centre a feature may write 24 blocks each way (the 3x3 chunks); the trench reaches ~20 blocks, so it starts there.
        var o=new BlockPos((o0.getX()&~15)+8,o0.getY(),(o0.getZ()&~15)+8);Random r=context.getRandom();
        int sea=w.getSeaLevel(),floor0=w.getTopY(Heightmap.Type.OCEAN_FLOOR,o.getX(),o.getZ());
        if(sea-floor0<20)return false;
        int half=16+r.nextInt(3),deep=14+r.nextInt(11);double a=r.nextDouble()*Math.PI,wave=1.5+r.nextDouble()*2,phase=r.nextDouble()*6.28;
        double dx=Math.cos(a),dz=Math.sin(a),sx=-dz,sz=dx;
        int bottomLimit=w.getBottomY()+12,cut=0;
        var m=new BlockPos.Mutable();
        java.util.List<BlockPos> floorCells=new java.util.ArrayList<>(),wallCells=new java.util.ArrayList<>();
        for(int t=-half;t<=half;t++){
            double along=1-Math.pow(Math.abs(t)/(double)(half+1),2);
            double off=Math.sin(t*.22+phase)*wave;
            double cx=o.getX()+dx*t+sx*off,cz=o.getZ()+dz*t+sz*off;
            int width=(int)Math.round(1+along*2.4);
            int depthHere=(int)Math.round(deep*along)+2;
            for(int k=-width;k<=width;k++){
                int x=MathHelper.floor(cx+sx*k),z=MathHelper.floor(cz+sz*k);
                int g=w.getTopY(Heightmap.Type.OCEAN_FLOOR,x,z);
                // The rift's walls slope a little: the edges are shallower than the middle.
                int bottom=Math.max(bottomLimit,g-depthHere+Math.abs(k)*2);
                if(bottom>=g)continue;
                // Every block to be cut, and the ring around it, must be solid: no cave air the sea could pour into.
                boolean ok=true;
                for(int y=bottom-1;y<g&&ok;y++){m.set(x,y,z);if(!solid(w,m))ok=false;
                    for(Direction f:Direction.Type.HORIZONTAL)if(ok&&w.getBlockState(m.offset(f)).isAir())ok=false;}
                if(!ok)continue;
                for(int y=bottom;y<g;y++){m.set(x,y,z);w.setBlockState(m,Blocks.WATER.getDefaultState(),Block.NOTIFY_LISTENERS);cut++;}
                // Plants that stood on the floor cut away (seagrass, kelp) would float: they go too.
                for(int y=g;y<g+30;y++){m.set(x,y,z);var b=w.getBlockState(m);
                    if(b.isOf(Blocks.SEAGRASS)||b.isOf(Blocks.TALL_SEAGRASS)||b.isOf(Blocks.KELP)||b.isOf(Blocks.KELP_PLANT)||b.isOf(Blocks.SEA_PICKLE))w.setBlockState(m,Blocks.WATER.getDefaultState(),Block.NOTIFY_LISTENERS);
                    else break;}
                m.set(x,bottom-1,z);w.setBlockState(m,r.nextInt(3)==0?Blocks.CLAY.getDefaultState():Blocks.GRAVEL.getDefaultState(),Block.NOTIFY_LISTENERS);
                floorCells.add(new BlockPos(x,bottom,z));
                if(Math.abs(k)==width)for(int y=bottom;y<g;y+=2)wallCells.add(new BlockPos(x,y,z));
            }
        }
        if(cut<60)return cut>0;
        // The floor: sea pickles in clusters, and here and there a bone half-buried.
        for(BlockPos p:floorCells){
            if(r.nextInt(7)==0&&w.getFluidState(p).isIn(FluidTags.WATER))
                w.setBlockState(p,Blocks.SEA_PICKLE.getDefaultState().with(SeaPickleBlock.PICKLES,1+r.nextInt(4)).with(Properties.WATERLOGGED,true),Block.NOTIFY_LISTENERS);
            else if(r.nextInt(40)==0)w.setBlockState(p.down(),Blocks.BONE_BLOCK.getDefaultState(),Block.NOTIFY_LISTENERS);
        }
        // The walls: glow lichen on the rock that faces the rift.
        int lichen=0;
        for(BlockPos p:wallCells){
            if(r.nextInt(3)!=0||!w.getFluidState(p).isIn(FluidTags.WATER)||!w.getBlockState(p).isOf(Blocks.WATER))continue;
            for(Direction f:Direction.Type.HORIZONTAL){
                if(!solid(w,p.offset(f)))continue;
                BlockState s=Blocks.GLOW_LICHEN.getDefaultState().with(MultifaceGrowthBlock.getProperty(f),true).with(Properties.WATERLOGGED,true);
                w.setBlockState(p,s,Block.NOTIFY_LISTENERS);lichen++;break;
            }
        }
        if(QA)LOG.info("[sea] TRENCH at {} floor={} cut={} lichen={}",o.toShortString(),floor0,cut,lichen);
        return true;
    }
}
