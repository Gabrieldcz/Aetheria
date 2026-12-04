package com.aetheria.client;

import com.aetheria.client.config.ClientPreferences;
import net.fabricmc.api.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.lwjgl.glfw.GLFW;

/** O guia de teclas (Y) e uma dica única sobre ele na primeira vez que se entra num mundo. */
@Environment(EnvType.CLIENT)
public final class KeyGuideClient {
    private static KeyBinding key;private static int hintIn=-1;
    public static void init(){
        key=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.aetheria.key_guide",InputUtil.Type.KEYSYM,GLFW.GLFW_KEY_Y,"category.aetheria"));
        ClientPlayConnectionEvents.JOIN.register((h,s,c)->{if(!ClientPreferences.get().keyGuideHinted)hintIn=200;});
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            while(key.wasPressed())if(c.player!=null&&c.currentScreen==null)c.setScreen(new KeyGuideScreen(null));
            if(hintIn>0&&c.player!=null&&--hintIn==0){
                c.player.sendMessage(Text.translatable("guide.aetheria.join_hint",key.getBoundKeyLocalizedText().copy().formatted(Formatting.GOLD)).formatted(Formatting.GRAY),false);
                ClientPreferences.get().keyGuideHinted=true;ClientPreferences.save();
            }
        });
    }
    private KeyGuideClient(){}
}
