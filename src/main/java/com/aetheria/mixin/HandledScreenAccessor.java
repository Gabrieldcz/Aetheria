package com.aetheria.mixin;

import net.minecraft.client.gui.screen.ingame.HandledScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Where a container screen's panel starts (it moves when the recipe book opens). */
@Mixin(HandledScreen.class)
public interface HandledScreenAccessor {
    @Accessor("x") int aetheria$x();
    @Accessor("y") int aetheria$y();
}
