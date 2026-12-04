package com.aetheria.expansion;
import net.minecraft.block.*;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.*;
import net.minecraft.world.gen.feature.*;
import net.minecraft.world.gen.feature.util.FeatureContext;
/** Copas ramificadas feitas à mão, com checagem de espaço livre e sem escrever no solo. */
public final class CanopyTreeFeature extends Feature<DefaultFeatureConfig> {
    private final String wood;private final boolean nativeTree;
    public CanopyTreeFeature(String wood,boolean nativeTree){super(DefaultFeatureConfig.CODEC);this.wood=wood;this.nativeTree=nativeTree;}
    @Override public boolean generate(FeatureContext<DefaultFeatureConfig> c){
        var w=c.getWorld();var o=c.getOrigin();var r=c.getRandom();if(!w.getBlockState(o.down()).isIn(BlockTags.DIRT)||!w.getFluidState(o).isEmpty())return false;
        String biome=w.getBiome(o).getKey().orElseThrow().getValue().getPath();String kind=nativeTree?(biome.contains("taiga")||biome.equals("grove")?"spruce":biome.contains("birch")?"birch":biome.contains("jungle")||biome.equals("selva_esmeralda")?"jungle":biome.equals("cherry_grove")?"cherry":"oak"):wood;
        Block log=nativeTree?switch(kind){case "spruce"->Blocks.SPRUCE_LOG;case "birch"->Blocks.BIRCH_LOG;case "jungle"->Blocks.JUNGLE_LOG;case "cherry"->Blocks.CHERRY_LOG;default->Blocks.OAK_LOG;}:RealmNature.BLOCKS.get(wood+"_log");
        Block leaves=nativeTree?switch(kind){case "spruce"->Blocks.SPRUCE_LEAVES;case "birch"->Blocks.BIRCH_LEAVES;case "jungle"->Blocks.JUNGLE_LEAVES;case "cherry"->Blocks.CHERRY_LEAVES;default->Blocks.OAK_LEAVES;}:RealmNature.BLOCKS.get(wood+"_leaves");
        int height=(wood.equals("moon")&&!nativeTree?13:9)+r.nextInt(5),spread=wood.equals("moon")?4:3;
        // Desiste antes da primeira escrita se uma construção ou encosta ocupa o volume do tronco/copa.
        for(int y=0;y<=height+3;y++)for(int x=-spread;x<=spread;x++)for(int z=-spread;z<=spread;z++){
            if(y<height-4&&(Math.abs(x)>1||Math.abs(z)>1))continue;var s=w.getBlockState(o.add(x,y,z));if(!s.isAir()&&!s.isIn(BlockTags.LEAVES)&&!s.isReplaceable())return false;
        }
        var trunk=log.getDefaultState().with(PillarBlock.AXIS,Direction.Axis.Y);var foliage=leaves.getDefaultState().with(LeavesBlock.DISTANCE,1).with(LeavesBlock.PERSISTENT,false);
        for(int y=0;y<height;y++)w.setBlockState(o.up(y),trunk,2);
        for(int branch=0;branch<5;branch++){
            double angle=branch*Math.PI*.4+r.nextDouble()*.35;int by=height-4+branch%3;BlockPos tip=o.up(by);
            for(int step=1;step<=spread;step++){
                tip=o.add((int)Math.round(Math.cos(angle)*step),by+step/2,(int)Math.round(Math.sin(angle)*step));w.setBlockState(tip,log.getDefaultState().with(PillarBlock.AXIS,Math.abs(Math.cos(angle))>.7?Direction.Axis.X:Direction.Axis.Z),2);
            }
            for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++)for(int dy=-1;dy<=1;dy++)if(dx*dx+dz*dz+dy*dy*2<7){var at=tip.add(dx,dy+1,dz);var s=w.getBlockState(at);if(s.isAir()||s.isReplaceable()||s.isIn(BlockTags.LEAVES))w.setBlockState(at,foliage,2);}
        }
        for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++)for(int dy=-1;dy<=2;dy++)if(dx*dx+dz*dz+dy*dy<7){var at=o.add(dx,height+dy,dz);if(w.isAir(at)||w.getBlockState(at).isIn(BlockTags.LEAVES))w.setBlockState(at,foliage,2);}
        return true;
    }
}
