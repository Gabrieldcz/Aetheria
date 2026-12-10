package com.aetheria.expansion;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LeavesBlock;
import net.minecraft.block.MushroomBlock;
import net.minecraft.block.VineBlock;
import net.minecraft.registry.tag.BlockTags;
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
 * F15: the Mata Fechada's mother tree. A giant that stands up out of the closed canopy and is seen from far off: a trunk
 * two by two, 24 to 31 blocks tall, with buttress roots - fins of wood running out three to five blocks from its foot,
 * lower as they go - a few great limbs, and a broad, domed crown. Shelf fungi (brown mushroom caps) grow on the trunk
 * and vines hang from the crown. Only on grass or dirt with room above it.
 */
public final class MotherTreeFeature extends Feature<DefaultFeatureConfig> {
    public static final MotherTreeFeature INSTANCE=new MotherTreeFeature();
    private static final boolean QA=Boolean.getBoolean("aetheria.isolatedQa");
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger("aetheria-land");
    private MotherTreeFeature(){super(DefaultFeatureConfig.CODEC);}

    /** Air, a plant, or another tree's leaves or logs (the giant grows through the canopy): room for its wood. */
    private static boolean room(StructureWorldAccess w,BlockPos p){
        var s=w.getBlockState(p);return s.isAir()||s.isReplaceable()||s.isIn(BlockTags.LEAVES)||s.isIn(BlockTags.LOGS)||s.isOf(Blocks.VINE);
    }
    private static void put(StructureWorldAccess w,BlockPos p,BlockState s){if(room(w,p))w.setBlockState(p,s,Block.NOTIFY_LISTENERS);}

    @Override public boolean generate(FeatureContext<DefaultFeatureConfig> context){
        var w=context.getWorld();Random r=context.getRandom();var o=context.getOrigin();
        BlockPos base=new BlockPos(o.getX(),w.getTopY(Heightmap.Type.WORLD_SURFACE_WG,o.getX(),o.getZ()),o.getZ());
        // On level ground: all four trunk columns on grass or dirt, within a block of each other.
        int lo=Integer.MAX_VALUE,hi=Integer.MIN_VALUE;
        for(int dx=0;dx<=1;dx++)for(int dz=0;dz<=1;dz++){
            int g=w.getTopY(Heightmap.Type.WORLD_SURFACE_WG,base.getX()+dx,base.getZ()+dz);lo=Math.min(lo,g);hi=Math.max(hi,g);
            var soil=w.getBlockState(new BlockPos(base.getX()+dx,g-1,base.getZ()+dz));
            if(!soil.isOf(Blocks.GRASS_BLOCK)&&!soil.isOf(Blocks.DIRT)&&!soil.isOf(Blocks.PODZOL)&&!soil.isOf(Blocks.COARSE_DIRT))return false;
        }
        if(hi-lo>1)return false;
        base=base.withY(lo);
        int height=24+r.nextInt(8);
        if(base.getY()+height+6>=w.getTopY())return false;
        BlockState log=Blocks.DARK_OAK_LOG.getDefaultState(),wood=Blocks.DARK_OAK_WOOD.getDefaultState();
        for(int y=-1;y<height;y++)for(int dx=0;dx<=1;dx++)for(int dz=0;dz<=1;dz++){
            BlockPos p=base.add(dx,y,dz);if(y<0)w.setBlockState(p,Blocks.DIRT.getDefaultState(),Block.NOTIFY_LISTENERS);else put(w,p,log);}
        // Buttress roots: a fin out of each side of the trunk (and some corners), sinking as it runs out.
        int[][] fins={{-1,0},{2,0},{0,-1},{0,2},{-1,-1},{2,2},{-1,2},{2,-1}};
        int[][] dirs={{-1,0},{1,0},{0,-1},{0,1},{-1,-1},{1,1},{-1,1},{1,-1}};
        for(int f=0;f<fins.length;f++){
            if(f>=4&&r.nextInt(2)==0)continue;
            int len=3+r.nextInt(3),top=3+r.nextInt(2);
            for(int k=0;k<len;k++){
                int x=base.getX()+fins[f][0]+dirs[f][0]*k,z=base.getZ()+fins[f][1]+dirs[f][1]*k;
                int g=w.getTopY(Heightmap.Type.WORLD_SURFACE_WG,x,z);
                int h=Math.max(1,top-k*top/len);
                // Down to the ground first, so no fin floats over a dip.
                for(int y=g-1;y>=base.getY()-3&&room(w,new BlockPos(x,y,z));y--)w.setBlockState(new BlockPos(x,y,z),wood,Block.NOTIFY_LISTENERS);
                for(int y=0;y<h;y++)put(w,new BlockPos(x,g+y,z),wood);
            }
        }
        // Great limbs from the upper trunk, rising outward, each ending in a cluster of leaves.
        BlockState leaves=Blocks.DARK_OAK_LEAVES.getDefaultState().with(LeavesBlock.PERSISTENT,true);
        int crownY=base.getY()+height;
        java.util.List<BlockPos> clusters=new java.util.ArrayList<>();
        clusters.add(base.add(0,height,0));
        int limbs=4+r.nextInt(3);
        for(int i=0;i<limbs;i++){
            double a=i*Math.PI*2/limbs+r.nextDouble()*.6;int from=height-8+r.nextInt(5),len=4+r.nextInt(3);
            BlockPos p=base.add(0,from,0);
            for(int k=1;k<=len;k++){
                p=base.add((int)Math.round(Math.cos(a)*k),from+k/2,(int)Math.round(Math.sin(a)*k));
                put(w,p,wood);
            }
            clusters.add(p);
        }
        // The crown: a broad dome over the trunk and a ball at the end of every limb.
        for(BlockPos c:clusters){
            int rad=c==clusters.get(0)?6:3+r.nextInt(2);
            for(int dx=-rad;dx<=rad;dx++)for(int dy=-2;dy<=rad/2+1;dy++)for(int dz=-rad;dz<=rad;dz++){
                double d=Math.sqrt(dx*dx+dz*dz+(dy*dy)*2.2);
                if(d>rad+.4||d>rad-.6&&r.nextInt(3)==0)continue;
                BlockPos p=c.add(dx,dy,dz);
                if(w.getBlockState(p).isAir()||w.getBlockState(p).isReplaceable())w.setBlockState(p,leaves,Block.NOTIFY_LISTENERS);
            }
        }
        // Shelf fungi on the trunk: brown mushroom caps standing out from the bark, in pairs, on the lower half.
        for(int i=0;i<7;i++){
            int y=2+r.nextInt(Math.max(1,height/2));Direction f=Direction.Type.HORIZONTAL.random(r);
            BlockPos at=base.add(f.getOffsetX()>0?2:f.getOffsetX()<0?-1:r.nextInt(2),y,f.getOffsetZ()>0?2:f.getOffsetZ()<0?-1:r.nextInt(2));
            BlockState cap=Blocks.BROWN_MUSHROOM_BLOCK.getDefaultState().with(MushroomBlock.DOWN,false);
            put(w,at,cap);
            BlockPos side=at.offset(f.rotateYClockwise());
            if(r.nextBoolean())put(w,side,cap);
        }
        // Vines down from the crown's rim, held by the leaf beside each strand's top.
        for(int i=0;i<36;i++){
            BlockPos leaf=base.add(r.nextInt(15)-7,height-2,r.nextInt(15)-7);
            if(!w.getBlockState(leaf).isIn(BlockTags.LEAVES))continue;
            Direction out=Direction.Type.HORIZONTAL.random(r);BlockPos v=leaf.offset(out);
            if(!w.getBlockState(v).isAir())continue;
            BlockState vine=Blocks.VINE.getDefaultState().with(VineBlock.getFacingProperty(out.getOpposite()),true);
            int len=3+r.nextInt(8);
            for(int y=0;y<len;y++){BlockPos q=v.down(y);if(!w.getBlockState(q).isAir())break;w.setBlockState(q,vine,Block.NOTIFY_LISTENERS);}
        }
        if(QA)LOG.info("[land] MOTHER_TREE at {} height={} limbs={}",base.toShortString(),height,limbs);
        return true;
    }
}
