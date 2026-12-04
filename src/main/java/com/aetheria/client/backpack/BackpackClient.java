package com.aetheria.client.backpack;

import com.aetheria.accessory.BackPayload;
import com.aetheria.backpack.Backpacks;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.gui.screen.ingame.HandledScreens;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.Item;
import org.lwjgl.glfw.GLFW;
import java.util.HashMap;
import java.util.Map;

/**
 * Lado cliente das mochilas: a tela parecida com a de um baú, as duas teclas (abrir a mochila nas costas; vestir ou tirar, ambas
 * decididas no servidor) e a mochila desenhada nas costas de todo jogador que usa uma (BackPayload).
 */
@Environment(EnvType.CLIENT)
public final class BackpackClient {
    private static final Map<Integer,Item> WORN=new HashMap<>();
    public static KeyBinding open,wear;

    public static Item worn(int entity){return WORN.get(entity);}

    public static void init(){
        HandledScreens.register(Backpacks.SCREEN,BackpackScreen::new);
        // B e N já são o bestiário e o diário do arsenal.
        open=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.aetheria.backpack_open",InputUtil.Type.KEYSYM,GLFW.GLFW_KEY_I,"category.aetheria"));
        wear=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.aetheria.backpack_wear",InputUtil.Type.KEYSYM,GLFW.GLFW_KEY_U,"category.aetheria"));
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            if(c.player==null)return;
            while(open.wasPressed())ClientPlayNetworking.send(new Backpacks.OpenPayload());
            while(wear.wasPressed())ClientPlayNetworking.send(new Backpacks.WearPayload());
        });
        ClientPlayNetworking.registerGlobalReceiver(BackPayload.ID,(p,ctx)->ctx.client().execute(()->{if(p.pack().isEmpty())WORN.remove(p.entity());else WORN.put(p.entity(),p.pack().getItem());}));
        ClientPlayConnectionEvents.DISCONNECT.register((h,c)->WORN.clear());
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type,renderer,helper,context)->{
            if(renderer instanceof PlayerEntityRenderer player)helper.register(new BackpackFeature(player));});
    }
    private BackpackClient(){}
}
