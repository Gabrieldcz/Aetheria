package com.aetheria.mixin;

import com.aetheria.worldcontent.RegionalDrySite;
import com.mojang.datafixers.util.Either;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.structure.pool.StructurePool;
import net.minecraft.world.gen.structure.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.Optional;

@Mixin(JigsawStructure.class)
public abstract class RegionalWaterSiteMixin {
    @Shadow @Final private RegistryEntry<StructurePool> startPool;
    @Inject(method="getStructurePosition",at=@At("RETURN"),cancellable=true)
    private void aetheria$drySite(Structure.Context context,
            CallbackInfoReturnable<Optional<Structure.StructurePosition>> result) {
        var id=startPool.getKey().map(k->k.getValue()).orElse(null);
        if(!RegionalDrySite.applies(id)||result.getReturnValue().isEmpty())return;
        // Processo de controle só para desenvolvimento, para benchmarks pareados de chunks novos.
        if(com.aetheria.util.DevelopmentChecks.enabled("aetheria.waterSiteControl"))return;
        var position=result.getReturnValue().get();var p=position.position();
        // O vanilla verifica isto depois de getStructurePosition. Repete essa verificação barata
        // aqui para que buscas em biomas sem relação nunca calculem colunas de densidade.
        var biome=context.biomeSource().getBiome(p.getX()>>2,p.getY()>>2,p.getZ()>>2,
                context.noiseConfig().getMultiNoiseSampler());
        if(!context.biomePredicate().test(biome))return;
        var pieces=position.generate();
        if(pieces.isEmpty()||!RegionalDrySite.accepts(context,pieces.getBoundingBox())) {
            result.setReturnValue(Optional.empty());return;
        }
        result.setReturnValue(Optional.of(new Structure.StructurePosition(p,Either.right(pieces))));
    }
}
