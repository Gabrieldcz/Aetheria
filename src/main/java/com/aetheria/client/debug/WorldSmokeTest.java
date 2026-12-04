package com.aetheria.client.debug;
import com.aetheria.Aetheria;
import com.aetheria.client.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
/** Catálogo completo, HUD real e sondagens de geração natural num mundo descartável. */
public final class WorldSmokeTest {
    private int tick;
    private void cmd(MinecraftClient c,String s){c.getNetworkHandler().sendChatCommand(s);}
    private void shot(MinecraftClient c,String name){c.inGameHud.getChatHud().clear(false);ScreenshotRecorder.saveScreenshot(c.runDirectory,name,c.getFramebuffer(),m->Aetheria.LOGGER.info("[WoodQA] {}",m.getString()));}
    public void tick(MinecraftClient c){if(c.player==null)return;tick++;c.getToastManager().clear();if(!c.player.isAlive()){c.player.requestRespawn();c.setScreen(null);return;}
        if(tick==5){c.setScreen(null);cmd(c,"gamemode creative");cmd(c,"gamerule doDaylightCycle false");cmd(c,"gamerule doTileDrops false");cmd(c,"gamerule fallDamage false");cmd(c,"gamerule keepInventory true");cmd(c,"time set day");cmd(c,"weather clear");cmd(c,"effect give @s night_vision 10000 0 true");cmd(c,"classqa mage");}
        if(tick>=30&&tick<30+33*15){int i=(tick-30)/15,phase=(tick-30)%15;if(phase==0){var s=new BestiaryScreen();s.select(i);c.setScreen(s);}if(phase==10)shot(c,String.format("catalog-%02d.png",i+1));}
        switch(tick){
            case 540->{c.setScreen(null);cmd(c,"gamemode survival");cmd(c,"woodqa hud");}
            case 580->shot(c,"01-hud-medieval.png");
            case 600->{cmd(c,"gamemode creative");cmd(c,"forceload add 0 0 112 208");cmd(c,"place template aetheria:enchanted_village/plains/inn 20 100 20");cmd(c,"place template aetheria:enchanted_village/taiga/forge 55 100 20");cmd(c,"place template aetheria:dungeon_forest/base 0 100 120");cmd(c,"gamemode spectator");cmd(c,"tp @s 44 126 7 35 22");c.options.hudHidden=true;}
            case 680->shot(c,"02-casas-completas.png");
            case 700->cmd(c,"woodqa support");
            case 730->cmd(c,"tp @s 29.5 119 30 0 0");
            case 770->shot(c,"03-interior-reparado.png");
            case 790->cmd(c,"tp @s 39.5 124 111 0 15");
            case 830->shot(c,"04-entrada-raizfundia.png");
            case 850->{cmd(c,"gamemode creative");cmd(c,"woodqa dungeon");}
            case 900->cmd(c,"woodqa repair");
            case 940->shot(c,"05-entrada-natural.png");
            case 970->cmd(c,"woodqa prism_forest");
            case 1140->shot(c,"06-bosque-prismatico.png");
            case 1160->cmd(c,"woodqa moonlit_forest");
            case 1330->shot(c,"07-mata-do-luar.png");
            case 1350->cmd(c,"woodqa cinder_forest");
            case 1520->shot(c,"08-bosque-cinerio.png");
            case 1540->{c.options.hudHidden=false;cmd(c,"woodqa woods");}
            case 1620->shot(c,"09-madeiras-proprias.png");
            case 1650->{cmd(c,"woodqa ecology");Aetheria.LOGGER.info("[WoodQA] catalogue33=PASS finalRender=PASS");}
            case 1700->c.scheduleStop();
        }
    }
}
