package com.aetheria.client.debug;

import com.aetheria.Aetheria;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.AbstractSignEditScreen;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.util.math.BlockPos;

/** Telas de placa nativas de verdade e edição pela rede; só o perfil de QA isolado explícito roda isto. */
public final class WoodworkSmokeTest {
    private int tick,shotAt;private String pending;
    private void shot(MinecraftClient c,String file){c.inGameHud.getChatHud().clear(false);pending=file;shotAt=tick+2;}
    public void tick(MinecraftClient c){
        if(c.player==null)return;tick++;c.getToastManager().clear();
        if(pending!=null&&tick>=shotAt){String name=pending;pending=null;ScreenshotRecorder.saveScreenshot(c.runDirectory,name,c.getFramebuffer(),m->Aetheria.LOGGER.info("[WoodworkVisualQA] {}",m.getString()));}
        if(tick==20){c.setScreen(null);c.getNetworkHandler().sendChatCommand("woodfinishqa start");}
        if(tick==100){c.setScreen(null);c.options.hudHidden=true;}
        for(int n=0;n<6;n++){
            int start=120+n*50;
            if(tick==start){c.setScreen(null);c.getNetworkHandler().sendChatCommand("woodfinishqa edit "+n);}
            if(tick==start+10){if(!(c.currentScreen instanceof AbstractSignEditScreen screen))throw new IllegalStateException("Native sign editor did not open for "+n);for(int k=0;k<50;k++)screen.keyPressed(259,0,0);for(char ch:("Aetheria "+n).toCharArray())screen.charTyped(ch,0);shot(c,"sign-editor-"+n+".png");}
            // Fechar o editor de verdade envia exatamente o seu UpdateSignC2SPacket nativo.
            if(tick==start+16)c.setScreen(null);
        }
        if(tick==450){c.setScreen(null);c.getNetworkHandler().sendChatCommand("woodfinishqa verify");}
        if(tick==480)shot(c,"woodwork-three-families-day.png");
        for(int n=0;n<3;n++){if(tick==510+n*70)c.getNetworkHandler().sendChatCommand("woodfinishqa camera "+n);if(tick==545+n*70)shot(c,"woodwork-"+n+"-day.png");}
        if(tick==730)c.getNetworkHandler().sendChatCommand("time set midnight");
        if(tick==765)shot(c,"woodwork-night.png");
        if(tick==800){c.options.hudHidden=false;c.scheduleStop();}
    }
}
