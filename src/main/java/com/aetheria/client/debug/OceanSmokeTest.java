package com.aetheria.client.debug;
import com.aetheria.Aetheria;
import com.aetheria.client.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
public final class OceanSmokeTest {
    private int tick;
    private void cmd(MinecraftClient c,String s){c.getNetworkHandler().sendChatCommand(s);}
    private void capture(MinecraftClient c,String s){c.inGameHud.getChatHud().clear(false);ScreenshotRecorder.saveScreenshot(c.runDirectory,s,c.getFramebuffer(),m->Aetheria.LOGGER.info("[OceanQA] {}",m.getString()));}
    public void tick(MinecraftClient c){if(c.player==null)return;if(Boolean.getBoolean("aetheria.oceanPolishOnly")){polish(c);return;}switch(++tick){
        case 10->{cmd(c,"gamemode creative");cmd(c,"time set day");cmd(c,"gamerule doDaylightCycle false");cmd(c,"weather clear");cmd(c,"effect give @s night_vision 10000 0 true");cmd(c,"effect give @s water_breathing 10000 0 true");cmd(c,"forceload add 0 0 80 80");cmd(c,"tp @s 32 110 0");}
        case 40->cmd(c,"place template aetheria:ocean/tidal_sanctum 0 80 0");
        case 80->{cmd(c,"oceanqa quests");cmd(c,"tp @s 32.5 92 4 0 0");c.options.hudHidden=true;}
        case 130->capture(c,"01-santuario-entrada.png");
        case 140->cmd(c,"tp @s 10 91 16 0 5");
        case 180->capture(c,"02-ala-perola.png");
        case 200->{cmd(c,"gamemode survival");cmd(c,"effect give @s resistance 10000 4 true");cmd(c,"effect give @s regeneration 10000 4 true");cmd(c,"oceanqa seals");c.options.hudHidden=false;}
        case 350->capture(c,"03-leviata-investida.png");
        case 450->cmd(c,"data merge entity @e[type=aetheria:abyssal_leviathan,limit=1] {Health:300.0f}");
        case 600->capture(c,"04-leviata-redemoinho.png");
        case 750->cmd(c,"data merge entity @e[type=aetheria:abyssal_leviathan,limit=1] {Health:100.0f}");
        case 1000->capture(c,"05-leviata-jato.png");
        case 1150->cmd(c,"oceanqa boss");
        case 1180->{cmd(c,"data merge entity @e[type=aetheria:abyssal_leviathan,limit=1] {Health:1.0f}");cmd(c,"damage @e[type=aetheria:abyssal_leviathan,limit=1] 10 minecraft:player_attack by @s");}
        case 1200->cmd(c,"oceanqa reward");
        case 1230->{var screen=new QuestScreen();screen.selectQuest("senhor_mares");c.setScreen(screen);}
        case 1260->capture(c,"06-diario-mares.png");
        case 1290->{var screen=new QuestScreen();screen.selectQuest("bosque_prismatico");c.setScreen(screen);}
        case 1320->capture(c,"07-diario-exploracao.png");
        case 1350->{var screen=new BestiaryScreen();screen.select(32);c.setScreen(screen);}
        case 1380->capture(c,"08-leviata-bestiario.png");
        case 1410->{c.setScreen(null);cmd(c,"gamemode creative");cmd(c,"tp @s 84 120 -8 48 24");c.options.hudHidden=true;}
        case 1450->capture(c,"09-santuario-exterior.png");
        case 1470->cmd(c,"oceanqa generation");
        case 1500->cmd(c,"oceanqa ecology");
        case 1540->cmd(c,"realmqa prism_forest");
        case 1680->cmd(c,"oceanqa trees");
        case 1700->capture(c,"10-bosque-corrigido.png");
        case 1720->cmd(c,"realmqa moonlit_forest");
        case 1860->cmd(c,"oceanqa trees");
        case 1880->capture(c,"11-bosque-luar.png");
        case 1900->cmd(c,"realmqa cinder_forest");
        case 2040->cmd(c,"oceanqa trees");
        case 2060->capture(c,"12-bosque-cinzas.png");
        case 2100->{Aetheria.LOGGER.info("[OceanQA] clientRender=PASS");c.scheduleStop();}
    }}
    private void polish(MinecraftClient c){switch(++tick){
        case 10->{cmd(c,"gamemode creative");cmd(c,"effect give @s night_vision 10000 0 true");cmd(c,"effect give @s water_breathing 10000 0 true");cmd(c,"forceload add 496 496 576 576");cmd(c,"tp @s 532 120 500");c.options.hudHidden=true;}
        case 50->cmd(c,"place template aetheria:ocean/tidal_sanctum 500 80 500");
        case 100->cmd(c,"tp @s 532.5 88 550 180 -8");
        case 180->capture(c,"13-arena-polida.png");
        case 240->cmd(c,"oceanqa polish");
        case 280->cmd(c,"tp @s 505.5 89 522.5 0 -10");
        case 330->capture(c,"14-refugio-de-ar.png");
        case 350->cmd(c,"tp @s 532.5 89 559 0 15");
        case 400->capture(c,"15-relicario-acessivel.png");
        case 420->cmd(c,"realmqa cinder_forest");
        case 540->cmd(c,"oceanqa visits");
        case 570->{Aetheria.LOGGER.info("[OceanQA] finalPolishRender=PASS");c.scheduleStop();}
    }}
}
