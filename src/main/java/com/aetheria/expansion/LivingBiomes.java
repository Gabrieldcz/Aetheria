package com.aetheria.expansion;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.block.*;
import net.minecraft.registry.*;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.command.CommandManager;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.gen.GenerationStep;

public final class LivingBiomes {
    public static void init(){
        Registry.register(Registries.FEATURE,Identifier.of("aetheria","living_landmark"),new LivingLandmarkFeature());
        BiomeModifications.addFeature(c->!c.getBiomeKey().getValue().getNamespace().equals("terrablender"),GenerationStep.Feature.VEGETAL_DECORATION,RegistryKey.of(RegistryKeys.PLACED_FEATURE,Identifier.of("aetheria","living_landmark")));
        BiomeModifications.addFeature(c->c.getBiomeKey().getValue().getPath().contains("caves")||c.getBiomeKey().getValue().getPath().equals("deep_dark"),GenerationStep.Feature.VEGETAL_DECORATION,RegistryKey.of(RegistryKeys.PLACED_FEATURE,Identifier.of("aetheria","cave_landmark")));
        CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(CommandManager.literal("aetheria").then(CommandManager.literal("natureza").then(CommandManager.literal("reparar").requires(s->s.hasPermissionLevel(2)).executes(c->{
            var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();var center=p.getBlockPos();int repaired=0;
            for(int x=center.getX()-32;x<=center.getX()+32;x++)for(int z=center.getZ()-32;z<=center.getZ()+32;z++){
                if(w.getChunkManager().getWorldChunk(x>>4,z>>4)==null)continue;
                int top=w.getTopY(Heightmap.Type.WORLD_SURFACE,x,z);
                for(int y=Math.max(w.getBottomY()+1,top-80);y<top;y++){
                    var pos=new BlockPos(x,y,z);if(!w.getBlockState(pos).isOf(Blocks.DIRT))continue;
                    var above=w.getBlockState(pos.up());var below=w.getBlockState(pos.down());
                    String id=Registries.BLOCK.getId(above.getBlock()).toString();
                    if(id.matches("aetheria:(prism|moon|cinder)_log")&&below.isIn(BlockTags.LEAVES)){
                        w.setBlockState(pos,above.with(net.minecraft.state.property.Properties.AXIS,net.minecraft.util.math.Direction.Axis.Y),3);repaired++;
                    }
                }
            }
            p.sendMessage(Text.translatable("command.aetheria.repair.canopy",repaired),false);return repaired;
        })))));
    }
    private LivingBiomes(){}
}
