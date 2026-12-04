package com.aetheria.client.debug;

import com.aetheria.Aetheria;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;

/** Teste opcional da geração natural e do combate animado com tempo num mundo isolado. */
public final class RealmSmokeTest {
    private int tick;
    private void cmd(MinecraftClient c,String s){c.getNetworkHandler().sendChatCommand(s);}
    private void capture(MinecraftClient c,String s){c.inGameHud.getChatHud().clear(false);ScreenshotRecorder.saveScreenshot(c.runDirectory,s,c.getFramebuffer(),m->Aetheria.LOGGER.info("[RealmQA] {}",m.getString()));}
    public void tick(MinecraftClient c){
        if(c.player==null)return;
        if(Boolean.getBoolean("aetheria.catalogPreview")){
            if(tick==0&&Boolean.getBoolean("aetheria.bossPreview"))tick=360;
            tick++;
            if(tick==3&&Boolean.getBoolean("aetheria.realmLootTest")){
                for(String id:new String[]{"astral_sentinel","cinder_archon"}){
                    cmd(c,"data merge entity @e[type=aetheria:"+id+",limit=1] {Health:1.0f}");
                    cmd(c,"damage @e[type=aetheria:"+id+",limit=1] 10 minecraft:player_attack by @s");
                }
            }
            if(tick==15&&Boolean.getBoolean("aetheria.realmLootTest"))for(String id:new String[]{"astral_sigil","cinder_sigil"})cmd(c,"execute if entity @e[type=item,nbt={Item:{id:\"aetheria:"+id+"\"}}] run tellraw @s {\"text\":\"[RealmQA] "+id+"Drop=PASS\"}");
            if(tick%12==1&&tick<=384){var screen=new com.aetheria.client.BestiaryScreen();screen.select((tick-1)/12);c.setScreen(screen);}
            if(tick%12==8&&tick<=384){
                int expected=(tick-1)/12;
                if(!(c.currentScreen instanceof com.aetheria.client.BestiaryScreen screen)||screen.renderedIndex()!=expected){tick--;return;}
                capture(c,String.format("catalog-%02d.png",expected+1));
            }
            if(tick==396){Aetheria.LOGGER.info("[RealmQA] animatedCatalog32=PASS");c.scheduleStop();}
            return;
        }
        if(tick==0&&Boolean.getBoolean("aetheria.realmVisualOnly"))tick=1879;
        switch(++tick){
            case 10->{cmd(c,"gamemode creative");cmd(c,"time set day");cmd(c,"gamerule doDaylightCycle false");cmd(c,"gamerule doWeatherCycle false");cmd(c,"weather clear");cmd(c,"effect give @s night_vision 10000 0 true");c.options.hudHidden=true;}
            case 30->cmd(c,"realmqa prism_forest");
            case 180->capture(c,"01-bosque-prismatico.png");
            case 200->cmd(c,"realmqa moonlit_forest");
            case 350->capture(c,"02-mata-lunar.png");
            case 370->cmd(c,"realmqa cinder_forest");
            case 520->capture(c,"03-bosque-cinzas.png");
            case 540->cmd(c,"realmqa astral_sanctum");
            case 700->capture(c,"04-santuario-natural.png");
            case 720->{cmd(c,"forceload add 0 0 200 80");cmd(c,"place template aetheria:realms/astral_sanctum 0 100 0");cmd(c,"place template aetheria:realms/cinder_citadel 140 100 0");}
            case 740->cmd(c,"tp @s 24.5 102 17.5 0 0");
            case 800->capture(c,"05-sentinela-repouso.png");
            case 820->{cmd(c,"gamemode survival");cmd(c,"effect give @s resistance 10000 4 true");cmd(c,"effect give @s regeneration 10000 4 true");c.options.hudHidden=false;}
            case 930->capture(c,"06-sentinela-conjurando.png");
            case 980->cmd(c,"data merge entity @e[type=aetheria:astral_sentinel,sort=nearest,limit=1] {Health:250.0f}");
            case 1050->capture(c,"07-sentinela-meteoros.png");
            case 1120->cmd(c,"data merge entity @e[type=aetheria:astral_sentinel,sort=nearest,limit=1] {Health:110.0f}");
            case 1280->{cmd(c,"gamemode creative");cmd(c,"tp @s 164.5 102 17.5 0 0");}
            case 1330->capture(c,"08-arconte-repouso.png");
            case 1350->cmd(c,"gamemode survival");
            case 1470->capture(c,"09-arconte-raio.png");
            case 1510->cmd(c,"data merge entity @e[type=aetheria:cinder_archon,sort=nearest,limit=1] {Health:270.0f}");
            case 1650->capture(c,"10-arconte-meteoros.png");
            case 1690->cmd(c,"data merge entity @e[type=aetheria:cinder_archon,sort=nearest,limit=1] {Health:110.0f}");
            case 1860->cmd(c,"realmqa assertbosses");
            case 1880->{cmd(c,"gamemode creative");cmd(c,"forceload add 0 112 128 208");c.options.hudHidden=true;}
            case 1890->cmd(c,"place template aetheria:dungeon_forest/base 0 160 120");
            case 1900->cmd(c,"tp @s 39.5 161 137.5 0 -10");
            case 1940->capture(c,"11-raizfundia-abobada.png");
            case 1960->cmd(c,"place template aetheria:enchanted_village/arcane_hall 100 160 120");
            case 1980->{cmd(c,"gamemode spectator");cmd(c,"tp @s 124 176 111 40 25");}
            case 2040->capture(c,"12-casa-detalhada.png");
            case 2060->{c.options.hudHidden=false;cmd(c,"gamemode creative");cmd(c,"tp @s 109.5 167 127.5 0 0");for(String slot:new String[]{"head","chest","legs","feet"}){String item=switch(slot){case "head"->"helmet";case "chest"->"chestplate";case "legs"->"leggings";default->"boots";};cmd(c,"item replace entity @s armor."+slot+" with aetheria:aetherite_"+item);cmd(c,"give @s aetheria:embersteel_"+item);}for(String item:new String[]{"aetherite_sword","embersteel_sword","aetherite_pickaxe","embersteel_pickaxe","moonblade","sunblade"})cmd(c,"give @s aetheria:"+item);cmd(c,"gamemode survival");}
            case 2100->c.setScreen(new InventoryScreen(c.player));
            case 2140->capture(c,"13-equipamentos-renovados.png");
            case 2160->{c.setScreen(null);cmd(c,"gamemode creative");cmd(c,"aetheria adventureqa village");}
            case 2170->{var screen=new com.aetheria.client.BestiaryScreen();screen.select(30);c.setScreen(screen);}
            case 2200->capture(c,"15-sentinela-bestiario.png");
            case 2220->{var screen=new com.aetheria.client.BestiaryScreen();screen.select(31);c.setScreen(screen);}
            case 2250->capture(c,"16-arconte-bestiario.png");
            case 2280->c.setScreen(null);
            case 2380->cmd(c,"aetheria adventureqa villageview");
            case 2420->c.options.hudHidden=true;
            case 2500->capture(c,"14-vila-renovada.png");
            case 2520->{c.options.hudHidden=false;Aetheria.LOGGER.info("[RealmQA] clientRender=PASS");c.scheduleStop();}
        }
    }
}
