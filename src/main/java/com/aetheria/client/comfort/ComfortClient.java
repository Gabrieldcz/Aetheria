package com.aetheria.client.comfort;

import com.aetheria.comfort.DeathPoint;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

/** Lado cliente dos confortos (comfort/Comforts): a dica do ponto de morte. */
@Environment(EnvType.CLIENT)
public final class ComfortClient {
    public static void init(){
        ClientPlayNetworking.registerGlobalReceiver(DeathPoint.HintPayload.ID,(p,ctx)->ctx.client().execute(()->DeathPointHud.receive(p)));
        ClientPlayConnectionEvents.DISCONNECT.register((h,c)->DeathPointHud.reset());
        HudRenderCallback.EVENT.register(DeathPointHud::render);
    }
    private ComfortClient(){}
}
