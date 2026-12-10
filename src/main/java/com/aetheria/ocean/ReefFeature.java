package com.aetheria.ocean;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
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
 * F13: a coral reef as a landmark: a ridge 16 to 28 blocks long that curves along the warm sea floor and climbs to two
 * blocks under the surface, broad at the foot and narrow at the crest. Its skin is coral in patches of colour (tube,
 * brain, bubble, fire and horn), its heart reef rock (calcite); on top and on its flanks grow corals, fans and sea
 * pickles. Only where the sea is 6 to 16 deep, under water all the way up; every block within 18 of the origin.
 */
public final class ReefFeature extends Feature<DefaultFeatureConfig> {
    public static final ReefFeature INSTANCE=new ReefFeature();
    private static final boolean QA=Boolean.getBoolean("aetheria.isolatedQa");
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger("aetheria-sea");
    private ReefFeature(){super(DefaultFeatureConfig.CODEC);}

    private static final Block[] CORAL_BLOCKS={Blocks.TUBE_CORAL_BLOCK,Blocks.BRAIN_CORAL_BLOCK,Blocks.BUBBLE_CORAL_BLOCK,Blocks.FIRE_CORAL_BLOCK,Blocks.HORN_CORAL_BLOCK};
    private static final Block[] CORALS={Blocks.TUBE_CORAL,Blocks.BRAIN_CORAL,Blocks.BUBBLE_CORAL,Blocks.FIRE_CORAL,Blocks.HORN_CORAL};
    private static final Block[] FANS={Blocks.TUBE_CORAL_FAN,Blocks.BRAIN_CORAL_FAN,Blocks.BUBBLE_CORAL_FAN,Blocks.FIRE_CORAL_FAN,Blocks.HORN_CORAL_FAN};
    private static final Block[] WALL_FANS={Blocks.TUBE_CORAL_WALL_FAN,Blocks.BRAIN_CORAL_WALL_FAN,Blocks.BUBBLE_CORAL_WALL_FAN,Blocks.FIRE_CORAL_WALL_FAN,Blocks.HORN_CORAL_WALL_FAN};

    private static boolean water(StructureWorldAccess w,BlockPos p){
        var b=w.getBlockState(p);
        return w.getFluidState(p).isIn(FluidTags.WATER)&&(b.isOf(Blocks.WATER)||b.isOf(Blocks.SEAGRASS)||b.isOf(Blocks.TALL_SEAGRASS)||b.isOf(Blocks.KELP)||b.isOf(Blocks.KELP_PLANT));
    }
    /** Puts a block where water or a plant stood; kelp or tall seagrass cut there is cleared above too, so none hangs. */
    private static void put(StructureWorldAccess w,BlockPos p,BlockState s){
        var m=p.mutableCopy().move(Direction.UP);
        while(true){var b=w.getBlockState(m);
            if(b.isOf(Blocks.KELP)||b.isOf(Blocks.KELP_PLANT)||b.isOf(Blocks.TALL_SEAGRASS)){w.setBlockState(m,Blocks.WATER.getDefaultState(),Block.NOTIFY_LISTENERS);m.move(Direction.UP);}
            else break;}
        w.setBlockState(p,s,Block.NOTIFY_LISTENERS);
    }

    @Override public boolean generate(FeatureContext<DefaultFeatureConfig> context){
        var w=context.getWorld();var o=context.getOrigin();Random r=context.getRandom();
        int sea=w.getSeaLevel(),floor0=w.getTopY(Heightmap.Type.OCEAN_FLOOR,o.getX(),o.getZ());
        int depth=sea-floor0;if(depth<6||depth>16){if(QA)LOG.info("[sea] reef skipped at {}: depth {}",o.toShortString(),depth);return false;}
        int half=8+r.nextInt(6);double a=r.nextDouble()*Math.PI,bend=(r.nextDouble()-.5)*.08;
        double dx=Math.cos(a),dz=Math.sin(a);
        int crest=sea-2,palette=r.nextInt(CORAL_BLOCKS.length);
        var m=new BlockPos.Mutable();int placed=0;
        // The ridge's line: from one end to the other, bending a little; at each step a round cross-section, its radius
        // largest in the middle, its top the crest (lower towards the ends).
        for(int t=-half;t<=half;t++){
            double ang=a+bend*t,cx=o.getX()+Math.cos(ang)*t,cz=o.getZ()+Math.sin(ang)*t;
            double along=1-Math.abs(t)/(double)(half+1);
            int top=crest-(int)Math.round((1-along)*5)-r.nextInt(2);
            double foot=2.2+along*2.6;
            for(int ox=-4;ox<=4;ox++)for(int oz=-4;oz<=4;oz++){
                int x=MathHelper.floor(cx)+ox,z=MathHelper.floor(cz)+oz;
                double d=Math.hypot(x+.5-cx,z+.5-cz);if(d>foot)continue;
                int g=w.getTopY(Heightmap.Type.OCEAN_FLOOR,x,z);
                // The section narrows upwards: a column's height falls off from the line to the foot.
                int h=(int)Math.round((top-g)*(1-Math.pow(d/foot,1.6)));
                for(int y=g;y<=g+h;y++){
                    m.set(x,y,z);if(!water(w,m))continue;
                    boolean skin=y==g+h||d>foot-1.3;
                    int k=Math.floorMod(palette+(int)Math.floor((x*0.31+z*0.17+y*0.5)/2.5)+(r.nextInt(6)==0?1:0),CORAL_BLOCKS.length);
                    put(w,m.toImmutable(),skin?CORAL_BLOCKS[k].getDefaultState():Blocks.CALCITE.getDefaultState());placed++;
                }
                // On top: a coral, a fan or a cluster of sea pickles, where there is water above.
                BlockPos up=new BlockPos(x,g+h+1,z);
                if(h>=0&&up.getY()<sea-1&&water(w,up)&&r.nextInt(3)>0){
                    int k=r.nextInt(CORALS.length);
                    BlockState s=switch(r.nextInt(6)){
                        case 0->Blocks.SEA_PICKLE.getDefaultState().with(SeaPickleBlock.PICKLES,1+r.nextInt(4)).with(Properties.WATERLOGGED,true);
                        case 1,2->FANS[k].getDefaultState().with(Properties.WATERLOGGED,true);
                        default->CORALS[k].getDefaultState().with(Properties.WATERLOGGED,true);};
                    put(w,up,s);
                }
            }
        }
        // Fans on the flanks: on the side of a coral block, facing out into open water.
        for(int i=0;i<40;i++){
            int t=r.nextInt(2*half+1)-half;double ang=a+bend*t;
            int x=MathHelper.floor(o.getX()+Math.cos(ang)*t)+r.nextInt(9)-4,z=MathHelper.floor(o.getZ()+Math.sin(ang)*t)+r.nextInt(9)-4;
            int y=floor0+r.nextInt(Math.max(1,crest-floor0));
            BlockPos p=new BlockPos(x,y,z);if(!water(w,p))continue;
            for(Direction f:Direction.Type.HORIZONTAL){
                var back=w.getBlockState(p.offset(f.getOpposite()));
                if(back.isIn(net.minecraft.registry.tag.BlockTags.CORAL_BLOCKS)){put(w,p,WALL_FANS[r.nextInt(WALL_FANS.length)].getDefaultState().with(Properties.HORIZONTAL_FACING,f).with(Properties.WATERLOGGED,true));break;}
            }
        }
        if(placed<40){if(QA)LOG.info("[sea] reef skipped at {}: only {} blocks",o.toShortString(),placed);return placed>0;}
        if(QA)LOG.info("[sea] REEF at {} depth={} length={} blocks={}",o.toShortString(),depth,2*half+1,placed);
        return true;
    }
}
