package com.aetheria.ocean;

import net.minecraft.block.*;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.*;
import net.minecraft.world.gen.feature.*;
import net.minecraft.world.gen.feature.util.FeatureContext;

/** Madeira à deriva, um barril perdido ou um tapete de alga seca boiando em mar aberto: coisas para avistar de um barco. */
public final class FlotsamFeature extends Feature<DefaultFeatureConfig> {
    public FlotsamFeature(){super(DefaultFeatureConfig.CODEC);}
    @Override public boolean generate(FeatureContext<DefaultFeatureConfig> c){
        try{return drift(c);}catch(RuntimeException e){com.aetheria.Aetheria.LOGGER.error("[Aetheria] flotsam failed at {}",c.getOrigin(),e);return false;}
    }
    private boolean drift(FeatureContext<DefaultFeatureConfig> c){
        var w=c.getWorld();var r=c.getRandom();int sea=w.getSeaLevel();
        var o=new BlockPos(c.getOrigin().getX(),sea-1,c.getOrigin().getZ());
        if(sea-c.getOrigin().getY()<4||!w.getBlockState(o).isOf(Blocks.WATER)||!w.isAir(o.up()))return false;
        var dir=Direction.Type.HORIZONTAL.random(r);var side=dir.rotateYClockwise();int kind=r.nextInt(4);
        Block[] logs={Blocks.OAK_LOG,Blocks.STRIPPED_OAK_LOG,Blocks.SPRUCE_LOG,Blocks.STRIPPED_SPRUCE_LOG,Blocks.BIRCH_LOG};
        if(kind<2){
            // Um tronco à deriva, às vezes ainda com um galho preso.
            var log=logs[r.nextInt(logs.length)].getDefaultState();int len=3+r.nextInt(4);
            for(int i=0;i<len;i++)place(w,o.offset(dir,i),log.with(Properties.AXIS,dir.getAxis()));
            if(r.nextBoolean())place(w,o.offset(dir,len/2).offset(side),log.with(Properties.AXIS,side.getAxis()));
        }else if(kind==2){
            // Carga perdida ao mar: um barril, algumas tábuas.
            place(w,o,Blocks.BARREL.getDefaultState().with(Properties.FACING,dir));
            for(int i=0;i<3;i++)place(w,o.add(r.nextInt(5)-2,0,r.nextInt(5)-2),(r.nextBoolean()?Blocks.OAK_SLAB:Blocks.SPRUCE_TRAPDOOR).getDefaultState());
        }else{
            for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)if(r.nextInt(4)>0)place(w,o.add(x,0,z),Blocks.DRIED_KELP_BLOCK.getDefaultState());
        }
        return true;
    }
    private static void place(net.minecraft.world.StructureWorldAccess w,BlockPos p,BlockState s){
        if(!w.getBlockState(p).isOf(Blocks.WATER))return;
        if(s.contains(Properties.WATERLOGGED))s=s.with(Properties.WATERLOGGED,true);
        w.setBlockState(p,s,2);
    }
}
