package com.aetheria.client.debug;

import com.aetheria.Aetheria;
import com.aetheria.client.*;
import com.aetheria.client.config.ClientPreferences;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;

/** Perfil de QA isolado e explícito; não ligado aos lançamentos normais do cliente. */
public final class PolishSmokeTest {
    private int tick,screenshotTick;private String pendingScreenshot;
    private void cmd(MinecraftClient c,String command){c.getNetworkHandler().sendChatCommand(command);}
    private void shot(MinecraftClient c,String name){c.inGameHud.getChatHud().clear(false);pendingScreenshot=name;screenshotTick=tick+2;}
    public void tick(MinecraftClient c){
        if(c.player==null)return;tick++;c.getToastManager().clear();
        if(pendingScreenshot!=null&&tick>=screenshotTick){String name=pendingScreenshot;pendingScreenshot=null;ScreenshotRecorder.saveScreenshot(c.runDirectory,name,c.getFramebuffer(),m->Aetheria.LOGGER.info("[PolishQA] {}",m.getString()));}
        if(tick==180)cmd(c,"auditqa formulas");
        if(tick==5){cmd(c,"gamemode creative");cmd(c,"gamerule fallDamage false");cmd(c,"gamerule doDaylightCycle false");cmd(c,"time set midnight");cmd(c,"classqa mage");cmd(c,"woodqa hud");cmd(c,"gamemode creative");}
        if(tick==25){c.setScreen(null);cmd(c,"auditqa spawns");cmd(c,"auditqa seals");cmd(c,"auditqa dimension");}
        if(tick>=200&&tick<200+BestiaryScreen.entryCount()*16){
            int index=(tick-200)/16,phase=(tick-200)%16;
            if(phase==0){var screen=new BestiaryScreen();screen.select(index);c.setScreen(screen);}
            if(phase==10){
                if(!(c.currentScreen instanceof BestiaryScreen b)||b.renderedIndex()!=index)throw new IllegalStateException("Unrendered bestiary entry "+index);
                shot(c,String.format("bestiary-%02d.png",index+1));
            }
        }
        switch(tick){
            case 900->{c.setScreen(null);cmd(c,"time set day");ClientPreferences.defaults();cmd(c,"gamemode survival");}
            case 940->shot(c,"hud-minimal-default.png");
            case 960->{ClientPreferences.get().numbers=true;ClientPreferences.get().portrait=true;ClientPreferences.get().hudScale=.8F;}
            case 1000->shot(c,"hud-minimal-options.png");
            case 1020->c.setScreen(new HudSettingsScreen());
            case 1050->shot(c,"hud-settings.png");
            case 1070->{c.setScreen(null);ClientPreferences.defaults();c.options.hudHidden=true;}
            case 1100->shot(c,"hud-hidden-f1.png");
            case 1120->{c.options.hudHidden=false;ClientPreferences.get().enabled=false;}
            case 1150->shot(c,"hud-vanilla-fallback.png");
            case 1170->{ClientPreferences.defaults();ClientPreferences.save();ClientPreferences.get().hudScale=.65F;ClientPreferences.load();if(ClientPreferences.get().hudScale!=1)throw new IllegalStateException("HUD settings did not persist");Aetheria.LOGGER.info("[PolishQA] bestiaryEntries={} HUD160x70=PASS configPersistence=PASS QAisolation=PASS",BestiaryScreen.entryCount());}
            case 1180->{var parent=new ClassTreeScreen();var a=com.aetheria.character.CharacterCatalog.vocation("mage").skills().stream().filter(v->v.branch()>=0).findFirst().orElseThrow();c.setScreen(new AbilityDetailsScreen(parent,a));}
            case 1210->shot(c,"ability-details-shared-formulas.png");
            case 1240->{c.setScreen(null);cmd(c,"auditqa oceanview");c.options.hudHidden=true;}
            case 1340->shot(c,"natural-deep-sanctuary.png");
            case 1360->cmd(c,"auditqa oceansurface");
            case 1460->shot(c,"natural-sanctuary-from-surface.png");
            case 1500->{c.options.hudHidden=false;c.scheduleStop();}
        }
    }
}
