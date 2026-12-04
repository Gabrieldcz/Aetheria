package com.aetheria.expansion;

import net.minecraft.block.*;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.registry.*;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
import net.minecraft.world.gen.feature.*;
import net.minecraft.world.gen.feature.util.FeatureContext;
import net.minecraft.world.Heightmap;

/** Pequenos marcos respeitam declives locais, água e árvores existentes. */
public final class RealmLandmarkFeature extends Feature<DefaultFeatureConfig> {
    public RealmLandmarkFeature(){super(DefaultFeatureConfig.CODEC);}
    @Override public boolean generate(FeatureContext<DefaultFeatureConfig> context){
        var w=context.getWorld();var o=context.getOrigin();var random=context.getRandom();
        if(!w.getBlockState(o.down()).isSolidBlock(w,o.down())||!w.isAir(o)||!w.getFluidState(o).isEmpty())return false;
        String biome=w.getBiome(o).getKey().map(k->k.getValue().getPath()).orElse("");
        if(biome.equals("prism_forest")&&random.nextBoolean()){
            for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){
                if(dx*dx+dz*dz>5)continue;
                var base=w.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG,o.add(dx,0,dz));
                if(Math.abs(base.getY()-o.getY())>2||!w.isAir(base))continue;
                int height=1+random.nextInt(4);
                for(int y=0;y<height;y++)w.setBlockState(base.up(y),(y==height-1?Blocks.BUDDING_AMETHYST:Blocks.AMETHYST_BLOCK).getDefaultState(),2);
            }return true;
        }
        for(int dx=-3;dx<=3;dx++)for(int dz=-3;dz<=3;dz++){
            var p=o.add(dx,0,dz);var top=w.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG,p);
            if(Math.abs(top.getY()-o.getY())>1||!w.getFluidState(p.down()).isEmpty()||!w.isAir(p.up(2)))return false;
        }
        var stone=biome.equals("cinder_forest")?Blocks.POLISHED_BLACKSTONE_BRICKS:Blocks.MOSSY_STONE_BRICKS;
        for(int dx=-3;dx<=3;dx++)for(int dz=-3;dz<=3;dz++){
            if(Math.abs(dx)+Math.abs(dz)>5)continue;
            w.setBlockState(o.add(dx,-1,dz),stone.getDefaultState(),2);
            if((dx+dz)%5==0)w.setBlockState(o.add(dx,-1,dz),Registries.BLOCK.get(Identifier.of("aetheria","carved_limestone")).getDefaultState(),2);
        }
        for(int dx:new int[]{-2,2})for(int dy=0;dy<5;dy++)w.setBlockState(o.add(dx,dy,1),stone.getDefaultState(),2);
        for(int dx=-2;dx<=2;dx++)w.setBlockState(o.add(dx,5,1),stone.getDefaultState(),2);
        w.setBlockState(o.add(0,4,1),Blocks.SEA_LANTERN.getDefaultState(),2);
        w.setBlockState(o,Blocks.CHEST.getDefaultState(),2);
        if(w.getBlockEntity(o) instanceof ChestBlockEntity chest){chest.setLootTable(RegistryKey.of(RegistryKeys.LOOT_TABLE,Identifier.of("aetheria","chests/realm_cache")));chest.setLootTableSeed(random.nextLong());}
        return true;
    }
}
