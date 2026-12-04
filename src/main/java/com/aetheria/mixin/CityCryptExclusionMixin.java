package com.aetheria.mixin;

import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.structure.StructureStart;
import net.minecraft.structure.StructureTemplateManager;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.HeightLimitView;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.noise.NoiseConfig;
import net.minecraft.world.gen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.function.Predicate;

/** A Cripta Esquecida nunca começa onde uma cidade (ou a capital) vai ficar: veja city/CitySites. */
@Mixin(Structure.class)
public abstract class CityCryptExclusionMixin {
    @Inject(method="createStructureStart",at=@At("HEAD"),cancellable=true)
    private void aetheria$keepCryptsOutOfCities(DynamicRegistryManager registries,ChunkGenerator generator,BiomeSource biomes,NoiseConfig noise,
            StructureTemplateManager templates,long seed,ChunkPos chunk,int references,HeightLimitView world,Predicate<RegistryEntry<Biome>> valid,
            CallbackInfoReturnable<StructureStart> ci){
        if(!com.aetheria.city.CitySites.active())return;
        var id=registries.get(RegistryKeys.STRUCTURE).getId((Structure)(Object)this);
        if(id==null||!id.getNamespace().equals("aetheria")||!id.getPath().equals("cripta_esquecida"))return;
        if(com.aetheria.city.CitySites.reserved(chunk.getCenterX(),chunk.getCenterZ()))ci.setReturnValue(StructureStart.DEFAULT);
    }
}
