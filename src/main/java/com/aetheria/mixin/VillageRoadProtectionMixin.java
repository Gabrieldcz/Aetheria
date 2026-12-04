package com.aetheria.mixin;

import com.mojang.datafixers.util.Either;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.structure.*;
import net.minecraft.structure.pool.SinglePoolElement;
import net.minecraft.structure.processor.ProtectedBlocksStructureProcessor;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Roads must check the final, gravity-projected position before replacing architecture. */
@Mixin(SinglePoolElement.class)
public abstract class VillageRoadProtectionMixin {
    @Shadow @Final protected Either<Identifier, StructureTemplate> location;

    @Inject(method="createPlacementData", at=@At("RETURN"))
    private void aetheria$protectArchitecture(BlockRotation rotation, BlockBox bounds,
            StructureLiquidSettings liquid, boolean keepJigsaws,
            CallbackInfoReturnable<StructurePlacementData> result) {
        var id=location.left().orElse(null);
        if(id==null||!id.getNamespace().equals("aetheria"))return;
        String path=id.getPath();
        if(!path.startsWith("enchanted_village/street_")&&!path.startsWith("enchanted_village/crossroad_"))return;
        // Pool-specified processors run BEFORE GravityStructureProcessor. Appending here
        // is essential: protecting the unprojected Y still erases the fountain at final Y.
        result.getReturnValue().addProcessor(new ProtectedBlocksStructureProcessor(
                TagKey.of(RegistryKeys.BLOCK,Identifier.of("aetheria","village_architecture"))));
    }
}
