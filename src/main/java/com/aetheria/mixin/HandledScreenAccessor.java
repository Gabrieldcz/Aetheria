package com.aetheria.mixin;

import net.minecraft.client.gui.screen.ingame.HandledScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Onde começa o painel de uma tela de contêiner (ele se move quando o livro de receitas abre). */
@Mixin(HandledScreen.class)
public interface HandledScreenAccessor {
    @Accessor("x") int aetheria$x();
    @Accessor("y") int aetheria$y();
}
