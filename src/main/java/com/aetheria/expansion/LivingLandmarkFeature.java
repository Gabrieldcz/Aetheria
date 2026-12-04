package com.aetheria.expansion;
import net.minecraft.block.*;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.registry.*;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
import net.minecraft.world.Heightmap;
import net.minecraft.world.gen.feature.*;
import net.minecraft.world.gen.feature.util.FeatureContext;

/** Encontros de baixa densidade e pegada pequena se adaptam ao terreno em vez de aplainá-lo. */
public final class LivingLandmarkFeature extends Feature<DefaultFeatureConfig> {
    public LivingLandmarkFeature(){super(DefaultFeatureConfig.CODEC);}
    @Override public boolean generate(FeatureContext<DefaultFeatureConfig> c){
        var w=c.getWorld();var random=c.getRandom();var o=c.getOrigin();
        String biome=w.getBiome(o).getKey().map(k->k.getValue().getPath()).orElse("");
        boolean nether=w.toServerWorld().getDimension().ultrawarm();
        if(nether){o=new BlockPos(o.getX(),35+random.nextInt(65),o.getZ());for(int i=0;i<22&&(!w.isAir(o)||!w.getBlockState(o.down()).isSolidBlock(w,o.down()));i++)o=o.down();}
        else if(biome.contains("caves")||biome.equals("deep_dark")){for(int i=0;i<16&&(!w.isAir(o)||!w.getBlockState(o.down()).isSolidBlock(w,o.down()));i++)o=o.down();}
        var ground=w.getBlockState(o.down());boolean wet=w.getFluidState(o).isOf(net.minecraft.fluid.Fluids.WATER);
        if(!ground.isSolidBlock(w,o.down())||ground.isIn(BlockTags.LOGS)||ground.isIn(BlockTags.LEAVES)||ground.isOf(Blocks.BEDROCK))return false;
        if(!wet&&!w.isAir(o))return false;
        // Rejeita terreno, árvores e construções existentes que se sobreporiam ao marco.
        for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){
            var p=o.add(dx,0,dz);if(!w.getBlockState(p.down()).isSolidBlock(w,p.down()))return false;
            for(int y=0;y<5;y++){var s=w.getBlockState(p.up(y));if(wet?!s.isOf(Blocks.WATER):!s.isAir()&&!s.isReplaceable()&&!(y>=3&&s.isIn(BlockTags.LEAVES)))return false;}
        }
        boolean desert=biome.contains("desert")||biome.contains("badlands")||biome.equals("desfiladeiro_rubro");boolean end=biome.contains("end")||biome.equals("small_end_islands");boolean cold=biome.contains("frozen")||biome.contains("snow")||biome.contains("ice");
        Block stone=wet?Blocks.PRISMARINE_BRICKS:nether?Blocks.POLISHED_BLACKSTONE_BRICKS:end?Blocks.PURPUR_BLOCK:desert?Blocks.CUT_SANDSTONE:cold?Blocks.STONE_BRICKS:Blocks.MOSSY_STONE_BRICKS;
        // Uma de três silhuetas: arco quebrado, acampamento de viajante ou um marco de pedras antigo.
        int kind=random.nextInt(5);
        if(kind==0){
            for(int x:new int[]{-2,2})for(int y=0;y<3;y++)w.setBlockState(o.add(x,y,1),stone.getDefaultState(),2);
            for(int x=-2;x<=2;x++)w.setBlockState(o.add(x,3,1),stone.getDefaultState(),2);
            w.setBlockState(o.add(0,2,1),(wet?Blocks.SEA_LANTERN:nether?Blocks.SHROOMLIGHT:end?Blocks.END_ROD:Blocks.GLOWSTONE).getDefaultState(),2);
        }else if(kind==1&&!wet&&!nether&&!end){
            w.setBlockState(o.add(-1,0,1),Blocks.CAMPFIRE.getDefaultState().with(net.minecraft.state.property.Properties.LIT,false),2);
            w.setBlockState(o.add(1,0,1),Blocks.BARREL.getDefaultState(),2);
            w.setBlockState(o.add(2,0,-1),Blocks.OAK_LOG.getDefaultState(),2);
        }else if(kind>=3&&!wet&&!nether&&!end){
            // Abrigos e santuários de beira de estrada dão à exploração da floresta paradas úteis e distintas.
            Block wood=biome.equals("moonlit_forest")?RealmNature.BLOCKS.get("moon_planks"):biome.equals("cinder_forest")?RealmNature.BLOCKS.get("cinder_planks"):biome.equals("prism_forest")?RealmNature.BLOCKS.get("prism_planks"):Blocks.SPRUCE_PLANKS;
            for(int x=-2;x<=2;x++)for(int z=0;z<=2;z++)w.setBlockState(o.add(x,-1,z),stone.getDefaultState(),2);
            for(int x:new int[]{-2,2})for(int y=0;y<3;y++)w.setBlockState(o.add(x,y,2),stone.getDefaultState(),2);
            for(int x=-2;x<=2;x++)for(int z=0;z<=2;z++)w.setBlockState(o.add(x,3,z),wood.getDefaultState(),2);
            w.setBlockState(o.add(1,0,1),(kind==3?Blocks.CRAFTING_TABLE:Blocks.LECTERN).getDefaultState(),2);
            w.setBlockState(o.add(-1,0,1),Blocks.BARREL.getDefaultState(),2);
        }else{
            for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)if(Math.abs(dx)+Math.abs(dz)<2)w.setBlockState(o.add(dx,0,dz),stone.getDefaultState(),2);
            w.setBlockState(o.up(),stone.getDefaultState(),2);w.setBlockState(o.up(2),(wet?Blocks.SEA_LANTERN:nether?Blocks.SHROOMLIGHT:end?Blocks.PURPUR_PILLAR:Blocks.MOSSY_COBBLESTONE).getDefaultState(),2);
        }
        var cache=o.add(0,0,-1);w.setBlockState(cache,Blocks.CHEST.getDefaultState().with(net.minecraft.state.property.Properties.WATERLOGGED,wet),2);
        if(w.getBlockEntity(cache) instanceof ChestBlockEntity chest){chest.setLootTable(RegistryKey.of(RegistryKeys.LOOT_TABLE,Identifier.of("aetheria",wet?"chests/tidal_cache":"chests/traveler_cache")));chest.setLootTableSeed(random.nextLong());}
        // A flora local usa regras de posicionamento reais: nada de grama debaixo d'água ou coral na neve.
        for(int i=0;i<10;i++){
            int dx=random.nextInt(11)-5,dz=random.nextInt(11)-5;var p=w.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG,o.add(dx,0,dz));if(Math.abs(p.getY()-o.getY())>3)continue;
            Block plant=wet?Blocks.SEAGRASS:nether?(biome.contains("warped")?Blocks.WARPED_ROOTS:Blocks.CRIMSON_ROOTS):end?Blocks.CHORUS_FLOWER:desert?Blocks.DEAD_BUSH:cold?Blocks.FERN:biome.contains("swamp")?Blocks.BROWN_MUSHROOM:Blocks.AZURE_BLUET;
            var state=plant.getDefaultState();if((wet?w.getBlockState(p).isOf(Blocks.WATER):w.isAir(p))&&state.canPlaceAt(w,p))w.setBlockState(p,state,2);
        }
        return true;
    }
}
