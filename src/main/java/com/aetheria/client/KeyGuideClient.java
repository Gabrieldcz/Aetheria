package com.aetheria.client;

import com.aetheria.client.config.ClientPreferences;
import net.fabricmc.api.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * The Traveler's Diary key (Y; the old key guide now lives in the diary's Controls pages) and a one-time hint about
 * it the first time a world is joined: a mark in the corner with the key, never a line of chat.
 */
@Environment(EnvType.CLIENT)
public final class KeyGuideClient {
    private static KeyBinding key;private static int hintIn=-1;
    public static void init(){
        key=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.aetheria.key_guide",InputUtil.Type.KEYSYM,GLFW.GLFW_KEY_Y,"category.aetheria"));
        ClientPlayConnectionEvents.JOIN.register((h,s,c)->{if(!ClientPreferences.get().keyGuideHinted)hintIn=200;});
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            while(key.wasPressed())if(c.player!=null&&c.currentScreen==null)c.setScreen(new com.aetheria.client.journey.TravelerDiaryScreen());
            if(hintIn>0&&c.player!=null&&--hintIn==0){
                com.aetheria.client.journey.DiaryToast.hint(Text.translatable("guide.aetheria.join_hint",key.getBoundKeyLocalizedText()));
                ClientPreferences.get().keyGuideHinted=true;ClientPreferences.save();
            }
        });
    }
    /** The diary's own key closes it again, like K, O, J and B close theirs. */
    public static boolean closes(int keyCode,int scan){return key!=null&&key.matchesKey(keyCode,scan);}
    public static Text keyName(){return key==null?Text.literal("Y"):key.getBoundKeyLocalizedText();}
    private KeyGuideClient(){}
}
