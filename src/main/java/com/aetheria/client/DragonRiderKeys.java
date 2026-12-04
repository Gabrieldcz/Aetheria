package com.aetheria.client;

import com.aetheria.dragon.DragonBreathPayload;
import com.aetheria.dragon.ElementalDragonEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/** Montado num dragão aliado, uma tecla o faz soprar seu elemento para onde o cavaleiro olha. */
@Environment(EnvType.CLIENT)
public final class DragonRiderKeys {
    private static KeyBinding breath;

    public static void init(){
        breath=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.aetheria.dragon_breath",InputUtil.Type.KEYSYM,GLFW.GLFW_KEY_X,"category.aetheria"));
        ClientTickEvents.END_CLIENT_TICK.register(DragonRiderKeys::tick);
    }

    /** Também usado pelo bot de QA. */
    public static void breathe(MinecraftClient c){
        if(c.player!=null&&c.player.getVehicle() instanceof ElementalDragonEntity d&&d.ally())ClientPlayNetworking.send(new DragonBreathPayload());
    }

    private static void tick(MinecraftClient c){
        while(breath.wasPressed())if(c.currentScreen==null)breathe(c);
    }
    private DragonRiderKeys(){}
}
