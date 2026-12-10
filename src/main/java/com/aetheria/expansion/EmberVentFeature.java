package com.aetheria.expansion;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CampfireBlock;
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
 * F15: the Floresta de Cinzas' ember vent, the mark that says where the fire still lives. A shallow scorched hollow of
 * coarse dirt, blackstone and basalt, with a bed of magma at its heart and a smouldering fire on it whose smoke stands
 * up tall over the trees (a signal fire, so it is seen from far off); around it, charred stumps of basalt and burnt
 * wood. Only on dry ground (grass, dirt, coarse dirt or podzol), never in water.
 */
public final class EmberVentFeature extends Feature<DefaultFeatureConfig> {
    public static final EmberVentFeature INSTANCE=new EmberVentFeature();
    private static final boolean QA=Boolean.getBoolean("aetheria.isolatedQa");
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger("aetheria-land");
    private EmberVentFeature(){super(DefaultFeatureConfig.CODEC);}

    private static boolean ground(BlockState s){
        return s.isOf(Blocks.GRASS_BLOCK)||s.isOf(Blocks.DIRT)||s.isOf(Blocks.COARSE_DIRT)||s.isOf(Blocks.PODZOL)||s.isOf(Blocks.ROOTED_DIRT);
    }

    @Override public boolean generate(FeatureContext<DefaultFeatureConfig> context){
        var w=context.getWorld();Random r=context.getRandom();var o=context.getOrigin();
        int y0=w.getTopY(Heightmap.Type.WORLD_SURFACE_WG,o.getX(),o.getZ());
        BlockPos c=new BlockPos(o.getX(),y0-1,o.getZ());
        if(!ground(w.getBlockState(c))||!w.getFluidState(c.up()).isEmpty())return false;
        int rad=2+r.nextInt(2);
        // Level enough: the rim within two blocks of the heart everywhere.
        for(Direction f:Direction.Type.HORIZONTAL){
            int g=w.getTopY(Heightmap.Type.WORLD_SURFACE_WG,c.getX()+f.getOffsetX()*rad,c.getZ()+f.getOffsetZ()*rad)-1;
            if(Math.abs(g-c.getY())>2)return false;
        }
        BlockState[] scorch={Blocks.COARSE_DIRT.getDefaultState(),Blocks.BLACKSTONE.getDefaultState(),Blocks.BASALT.getDefaultState(),Blocks.COARSE_DIRT.getDefaultState()};
        for(int dx=-rad-1;dx<=rad+1;dx++)for(int dz=-rad-1;dz<=rad+1;dz++){
            double d=Math.hypot(dx,dz);
            if(d>rad+1.2||d>rad+.3&&r.nextBoolean())continue;
            int x=c.getX()+dx,z=c.getZ()+dz;
            BlockPos top=new BlockPos(x,w.getTopY(Heightmap.Type.WORLD_SURFACE_WG,x,z)-1,z);
            if(!ground(w.getBlockState(top)))continue;
            // The hollow: one block lower inside the inner ring, its plants burnt away.
            if(d<rad-.5&&w.getBlockState(top.up()).isAir()){w.setBlockState(top,Blocks.AIR.getDefaultState(),Block.NOTIFY_LISTENERS);top=top.down();}
            w.setBlockState(top,scorch[r.nextInt(scorch.length)],Block.NOTIFY_LISTENERS);
            var above=w.getBlockState(top.up());
            if(above.isReplaceable()&&!above.isAir()&&above.getFluidState().isEmpty())w.setBlockState(top.up(),Blocks.AIR.getDefaultState(),Block.NOTIFY_LISTENERS);
        }
        // The heart: magma under a smouldering signal fire.
        BlockPos heart=new BlockPos(c.getX(),w.getTopY(Heightmap.Type.WORLD_SURFACE_WG,c.getX(),c.getZ())-1,c.getZ());
        for(Direction f:Direction.Type.HORIZONTAL)if(r.nextBoolean())w.setBlockState(heart.offset(f),Blocks.MAGMA_BLOCK.getDefaultState(),Block.NOTIFY_LISTENERS);
        w.setBlockState(heart,Blocks.MAGMA_BLOCK.getDefaultState(),Block.NOTIFY_LISTENERS);
        w.setBlockState(heart.up(),Blocks.CAMPFIRE.getDefaultState().with(CampfireBlock.LIT,true).with(CampfireBlock.SIGNAL_FIRE,true),Block.NOTIFY_LISTENERS);
        // Charred stumps on the rim: basalt or burnt wood, one to three high.
        int stumps=2+r.nextInt(3);
        for(int i=0;i<stumps;i++){
            double a=r.nextDouble()*Math.PI*2;int d=rad+1+r.nextInt(2);
            int x=c.getX()+(int)Math.round(Math.cos(a)*d),z=c.getZ()+(int)Math.round(Math.sin(a)*d);
            BlockPos at=new BlockPos(x,w.getTopY(Heightmap.Type.WORLD_SURFACE_WG,x,z),z);
            if(!w.getBlockState(at).isAir()&&!w.getBlockState(at).isReplaceable())continue;
            BlockState stump=r.nextBoolean()?Blocks.BASALT.getDefaultState().with(Properties.AXIS,Direction.Axis.Y):Blocks.STRIPPED_DARK_OAK_LOG.getDefaultState();
            int h=1+r.nextInt(3);
            for(int k=0;k<h;k++){BlockPos p=at.up(k);if(!w.getBlockState(p).isAir()&&!w.getBlockState(p).isReplaceable())break;w.setBlockState(p,stump,Block.NOTIFY_LISTENERS);}
        }
        if(QA)LOG.info("[land] EMBER_VENT at {} radius={}",heart.up().toShortString(),rad);
        return true;
    }
}
