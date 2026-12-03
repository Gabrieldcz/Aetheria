package com.aetheria.mixin;

import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.ChatHudLine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

/** The chat's lines as drawn (newest first), so the message over the hotbar can stand clear of the ones on screen. */
@Mixin(ChatHud.class)
public interface ChatHudAccessor {
    @Accessor("visibleMessages") List<ChatHudLine.Visible> aetheria$visibleMessages();
}
