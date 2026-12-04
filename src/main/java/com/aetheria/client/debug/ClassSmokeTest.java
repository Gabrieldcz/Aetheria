package com.aetheria.client.debug;
import com.aetheria.Aetheria;
import com.aetheria.character.CharacterCatalog;
import com.aetheria.client.*;
import com.aetheria.network.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.text.Text;

/** Cenário opcional de UI/rede/combate no mundo isolado de validação de classes. */
public final class ClassSmokeTest {
    private int tick;private int ability=-1;private int classIndex=-1;
    private void cmd(MinecraftClient c,String s){c.getNetworkHandler().sendChatCommand(s);}
    private void capture(MinecraftClient c,String name){c.inGameHud.getChatHud().clear(false);c.getToastManager().clear();ScreenshotRecorder.saveScreenshot(c.runDirectory,name,c.getFramebuffer(),m->Aetheria.LOGGER.info("[ClassQA] {}",m.getString()));}
    private void click(MinecraftClient c,double x,double y){float scale=Math.min(1.5F,Math.min((c.getWindow().getScaledWidth()-12F)/600,(c.getWindow().getScaledHeight()-12F)/350));int ox=Math.round((c.getWindow().getScaledWidth()-600*scale)/2),oy=Math.round((c.getWindow().getScaledHeight()-350*scale)/2);c.currentScreen.mouseClicked(ox+x*scale,oy+y*scale,0);}
    public void tick(MinecraftClient c){if(c.player==null)return;tick++;c.getToastManager().clear();if(Boolean.getBoolean("aetheria.classVisualOnly")&&tick==270)tick=3579;
        switch(tick){
            case 5->{cmd(c,"gamemode creative");cmd(c,"gamerule keepInventory true");cmd(c,"gamerule doDaylightCycle false");cmd(c,"gamerule sendCommandFeedback false");cmd(c,"time set day");cmd(c,"weather clear");cmd(c,"effect give @s night_vision 10000 0 true");cmd(c,"forceload remove all");cmd(c,"forceload add -20 -10 25 35");cmd(c,"fill -20 109 -10 25 109 35 minecraft:stone_bricks");cmd(c,"tp @s 0.5 110 0.5 0 0");cmd(c,"classqa prepare");}
            case 60->{var s=new CharacterScreen();s.preview("mage","astral");c.setScreen(s);}
            case 90->capture(c,"01-dez-classes.png");
            case 100->click(c,480,297);
            case 125->capture(c,"02-linhagens-atributos.png");
            case 135->click(c,480,297);
            case 165->cmd(c,"classqa creation");
            case 180->{var s=new ClassTreeScreen();s.selectNode("mage_b0_1");c.setScreen(s);}
            case 210->capture(c,"03-arvore-do-mago.png");
            case 220->click(c,480,257);
            case 250->capture(c,"04-talento-aprendido.png");
            case 270->{c.setScreen(null);cmd(c,"classqa persistence");cmd(c,"gamemode survival");}
            case 280->cmd(c,"damage @s 1000 minecraft:out_of_world");
            case 300->c.player.requestRespawn();
            case 350->cmd(c,"classqa contracts");
            case 355->cmd(c,"classqa respec");
            case 345->{cmd(c,"classqa respawn");cmd(c,"gamemode creative");cmd(c,"classqa combinations");}
            case 380->c.setScreen(null);
        }
        if(tick>=420&&tick<420+70*44){
            int i=(tick-420)/44,phase=(tick-420)%44;var all=CharacterCatalog.abilities();var a=all.get(i);int owner=CharacterCatalog.classes().indexOf(CharacterCatalog.vocation(a.owner()));
            if(phase==0){if(owner!=classIndex){classIndex=owner;cmd(c,"classqa "+a.owner());}cmd(c,"classqa targets");}
            if(phase==8)ClientPlayNetworking.send(new CastSkillPayload(a.id()));
            if(phase==25&&i%7==3)capture(c,String.format("habilidade-%02d-%s.png",i,a.owner()));
        }
        if(tick==3540)cmd(c,"classqa casts");
        if(tick>=3580&&tick<3580+10*25){int i=(tick-3580)/25,phase=(tick-3580)%25;var v=CharacterCatalog.classes().get(i);if(phase==0){cmd(c,"classqa "+v.id());}if(phase==8){var s=new ClassTreeScreen();s.selectNode(v.id()+"_b0_6");c.setScreen(s);}if(phase==18)capture(c,"arvore-"+v.id()+".png");}
        switch(tick){
            case 3860->{c.setScreen(null);cmd(c,"gamemode creative");cmd(c,"forceload add 144 -736 212 -702");cmd(c,"forceload add 144 -752 176 -736");cmd(c,"place template aetheria:enchanted_village/plaza_plains 144 71 -736");cmd(c,"place template aetheria:enchanted_village/plains/inn 194 71 -736");cmd(c,"gamemode spectator");cmd(c,"tp @s 161.5 95 -750.5 0 20");c.options.hudHidden=true;}
            case 3980->capture(c,"05-praca-renovada.png");
            case 4000->{cmd(c,"execute positioned 203 88 -728 run kill @e[type=minecraft:villager,distance=..24]");cmd(c,"tp @s 203 88 -728 0 0");}
            case 4120->capture(c,"06-hospedaria.png");
            case 4140->{cmd(c,"gamemode creative");cmd(c,"give @s aetheria:aetherite_pickaxe");cmd(c,"give @s aetheria:embersteel_pickaxe");cmd(c,"give @s aetheria:carved_limestone");cmd(c,"give @s aetheria:mossbound_bricks");c.options.hudHidden=false;c.setScreen(new net.minecraft.client.gui.screen.ingame.InventoryScreen(c.player));}
            case 4200->capture(c,"07-picaretas-2d.png");
            case 4230->c.setScreen(new GuildContractScreen());
            case 4260->capture(c,"08-contratos.png");
            case 4280->c.setScreen(new StatsScreen());
            case 4310->capture(c,"09-atributos.png");
            case 4340->{Aetheria.LOGGER.info("[ClassQA] clientFullRender=PASS");cmd(c,"stop");c.scheduleStop();}
        }
    }
}
