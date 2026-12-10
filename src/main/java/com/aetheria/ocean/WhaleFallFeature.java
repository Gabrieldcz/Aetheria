package com.aetheria.ocean;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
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
 * F13: a whale fall, the skeleton of a great whale on the sea floor: a long spine sunk into the sediment, ribs arching
 * up from it, a broad skull and two jaw bones, with sea pickles living on it. Only on open
 * floor at least 10 blocks under the surface, under water all the way up; every block within 24 of the origin's chunk
 * centre. In isolated QA runs each one is logged ("[sea] WHALE_FALL").
 */
public final class WhaleFallFeature extends Feature<DefaultFeatureConfig> {
    public static final WhaleFallFeature INSTANCE=new WhaleFallFeature();
    private static final boolean QA=Boolean.getBoolean("aetheria.isolatedQa");
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger("aetheria-sea");
    private WhaleFallFeature(){super(DefaultFeatureConfig.CODEC);}

    /** The water column a block sits in reaches this far below the sea's surface. */
    private static int floor(StructureWorldAccess w,int x,int z){return w.getTopY(Heightmap.Type.OCEAN_FLOOR,x,z);}
    /** Water, or a sea plant standing in it (seagrass, kelp): a bone may take its place. */
    private static boolean open(StructureWorldAccess w,BlockPos p){
        var b=w.getBlockState(p);
        return w.getFluidState(p).isIn(FluidTags.WATER)&&(b.isOf(Blocks.WATER)||b.isOf(Blocks.SEAGRASS)||b.isOf(Blocks.TALL_SEAGRASS)||b.isOf(Blocks.KELP)||b.isOf(Blocks.KELP_PLANT));
    }
    /** Puts a block where a plant may stand; a kelp or tall seagrass cut there is cleared above too, so none hangs. */
    private static void put(StructureWorldAccess w,BlockPos p,BlockState state){
        var m=p.mutableCopy().move(Direction.UP);
        while(true){var b=w.getBlockState(m);
            if(b.isOf(Blocks.KELP)||b.isOf(Blocks.KELP_PLANT)||b.isOf(Blocks.TALL_SEAGRASS)){w.setBlockState(m,Blocks.WATER.getDefaultState(),Block.NOTIFY_LISTENERS);m.move(Direction.UP);}
            else break;}
        w.setBlockState(p,state,Block.NOTIFY_LISTENERS);
    }

    @Override public boolean generate(FeatureContext<DefaultFeatureConfig> context){
        var w=context.getWorld();var o0=context.getOrigin();
        // From the chunk centre a feature may write 24 blocks each way (the 3x3 chunks); the skull and jaws reach 18 blocks behind, so it starts there.
        var o=new BlockPos((o0.getX()&~15)+8,o0.getY(),(o0.getZ()&~15)+8);Random r=context.getRandom();
        int sea=w.getSeaLevel(),len=7+r.nextInt(5);boolean alongX=r.nextBoolean();
        int y0=floor(w,o.getX(),o.getZ());
        if(sea-y0<10)return false;
        // The whole length lies on fairly level floor with open water at least 5 deep above it.
        for(int u=-len-4;u<=len+1;u++){
            int x=o.getX()+(alongX?u:0),z=o.getZ()+(alongX?0:u),g=floor(w,x,z);
            if(Math.abs(g-y0)>3)return false;
            for(int k=0;k<5;k++)if(!open(w,new BlockPos(x,g+k,z)))return false;
            var under=w.getBlockState(new BlockPos(x,g-1,z));if(!under.isSolidBlock(w,new BlockPos(x,g-1,z)))return false;
        }
        var m=new BlockPos.Mutable();
        BlockState spine=Blocks.BONE_BLOCK.getDefaultState().with(Properties.AXIS,alongX?Direction.Axis.X:Direction.Axis.Z);
        BlockState rib=Blocks.BONE_BLOCK.getDefaultState().with(Properties.AXIS,Direction.Axis.Y);
        int placed=0;
        for(int u=-len;u<=len;u++){
            int x=o.getX()+(alongX?u:0),z=o.getZ()+(alongX?0:u),g=floor(w,x,z);
            // The spine is half sunk: every other vertebra shows above the sediment.
            m.set(x,Math.floorMod(u,3)==0?g:g-1,z);put(w,m.toImmutable(),spine);placed++;
            // Ribs, tallest in the middle, along the front two thirds; some have broken off.
            if(Math.floorMod(u,2)!=0||u<-len/3||r.nextInt(6)==0)continue;
            double R=2.2+(1-Math.abs(u-len/3.0)/len)*1.6;
            for(int s:new int[]{-1,1}){
                for(double t=0;t<=1.5;t+=.14){
                    int a=(int)Math.round(s*R*Math.cos(t)),h=(int)Math.round(R*Math.sin(t)*1.1);
                    int bx=x+(alongX?0:a),bz=z+(alongX?a:0);m.set(bx,g+h,bz);
                    if(open(w,m)){put(w,m.toImmutable(),rib);placed++;}
                    // Every step of the rib is joined to the floor or the step below.
                    m.move(Direction.DOWN);if(open(w,m)&&h>0)put(w,m.toImmutable(),rib);
                }
            }
        }
        // The skull at the tail-less end: 5 wide, 3 high, 4 long, on the floor, its jaw bones running forward.
        int sx=o.getX()-(alongX?len+4:0),sz=o.getZ()-(alongX?0:len+4);
        for(int a=-2;a<=2;a++)for(int b=0;b<4;b++){
            int x=sx+(alongX?b:a),z=sz+(alongX?a:b),g=floor(w,x,z);
            int top=Math.abs(a)==2||b==0?1:2;
            for(int h=0;h<=top;h++){m.set(x,g+h,z);if(open(w,m)||h==0)put(w,m.toImmutable(),Blocks.BONE_BLOCK.getDefaultState());}
        }
        for(int s:new int[]{-2,2})for(int b=1;b<=3;b++){
            int x=sx-(alongX?b:0)+(alongX?0:s),z=sz-(alongX?0:b)+(alongX?s:0),g=floor(w,x,z);
            m.set(x,g,z);if(open(w,m))put(w,m.toImmutable(),spine);
        }
        // Life on the bones: sea pickles on top.
        for(int i=0;i<6+r.nextInt(6);i++){
            int u=r.nextInt(len*2+1)-len,x=o.getX()+(alongX?u:0)+(alongX?0:r.nextInt(5)-2),z=o.getZ()+(alongX?0:u)+(alongX?r.nextInt(5)-2:0);
            int g=floor(w,x,z);m.set(x,g,z);
            if(open(w,m)&&w.getBlockState(m.down()).isOf(Blocks.BONE_BLOCK))
                w.setBlockState(m,Blocks.SEA_PICKLE.getDefaultState().with(Properties.PICKLES,1+r.nextInt(4)),Block.NOTIFY_LISTENERS);
        }
        if(QA)LOG.info("[sea] WHALE_FALL at {} {} {}",o.getX(),y0,o.getZ());
        return placed>10;
    }
}
