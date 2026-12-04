package com.aetheria.client.debug;

import com.aetheria.Aetheria;
import com.aetheria.client.ArsenalGuideScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;

/** Nunca ativado no jogo normal: renderizações reais gravadas junto com asserções do servidor dedicado. */
public final class ArsenalSmokeTest {
    private int tick,pendingAt;private String pending;
    private final java.util.Set<String> consumed=new java.util.HashSet<>();
    private String using="";private int useUntil;
    private boolean sawMultiplayerSurvival;private int galleryTick=-1;
    private void shot(MinecraftClient c,String name){c.inGameHud.getChatHud().clear(false);pending=name;pendingAt=tick+2;}
    public void tick(MinecraftClient c){
        if(c.player==null)return;tick++;c.getToastManager().clear();
        if(Boolean.getBoolean("aetheria.arsenalVisualOnly")){visualOnly(c);return;}
        var supply=com.aetheria.arsenal.Arsenal.spec(c.player.getMainHandStack().getItem());
        if(supply!=null&&supply.kind().equals("consumable")&&consumed.add(supply.id())){using=supply.id();useUntil=tick+38;c.setScreen(null);c.options.useKey.setPressed(true);c.interactionManager.interactItem(c.player,net.minecraft.util.Hand.MAIN_HAND);}
        if(!using.isEmpty()&&(tick>useUntil||supply==null||!supply.id().equals(using))){c.options.useKey.setPressed(false);using="";}
        if(pending!=null&&tick>=pendingAt){var name=pending;pending=null;ScreenshotRecorder.saveScreenshot(c.runDirectory,name,c.getFramebuffer(),m->Aetheria.LOGGER.info("[ArsenalVisualQA] {}",m.getString()));}
        if(tick==10){c.setScreen(null);c.getNetworkHandler().sendChatCommand("arsenalqa start");}
        if(tick>=60&&tick<60+50*12){int index=(tick-60)/12;int phase=(tick-60)%12;if(phase==0){var screen=new ArsenalGuideScreen();screen.select(index);c.setScreen(screen);}if(phase==8)shot(c,String.format("arsenal-%02d.png",index+1));}
        if(tick==680)c.setScreen(null);
        if(tick%400==0)Aetheria.LOGGER.info("[ArsenalVisualQA] real-client tick={} server test running",tick);
        if(tick==5120)c.getNetworkHandler().sendChatCommand("arsenalqa enchants");
        if(tick==5140)c.setScreen(new com.aetheria.client.EnchantmentGuideScreen(new ArsenalGuideScreen()));
        if(tick==5170)shot(c,"six-enchantments-guide.png");
        if(tick==5200){c.setScreen(null);c.options.hudHidden=true;}
        if(tick==5260)shot(c,"armor-gallery-day.png");
        if(tick==5300)c.getNetworkHandler().sendChatCommand("time set midnight");
        if(tick==5360)shot(c,"armor-gallery-night.png");
        if(tick==5400){c.options.hudHidden=false;c.scheduleStop();}
    }
    private void visualOnly(MinecraftClient c){
        if(pending!=null&&tick>=pendingAt){String name=pending;pending=null;ScreenshotRecorder.saveScreenshot(c.runDirectory,name,c.getFramebuffer(),m->Aetheria.LOGGER.info("[ArsenalVisualQA] {}",m.getString()));}
        if(tick==10)c.setScreen(null);
        if(tick>=60&&tick<660){int index=(tick-60)/12,phase=(tick-60)%12;if(phase==0){var screen=new ArsenalGuideScreen();screen.select(index);if(index<12)screen.previewAngle(.28F+switch(index%4){case 1->(float)Math.PI;case 2->(float)Math.PI/2;case 3->-(float)Math.PI/2;default->0F;});c.setScreen(screen);}if(phase==8)shot(c,String.format("arsenal-%02d.png",index+1));}
        if(tick==690)c.setScreen(new com.aetheria.client.EnchantmentGuideScreen(new ArsenalGuideScreen()));
        if(tick==720)shot(c,"six-enchantments-guide.png");
        if(c.interactionManager.getCurrentGameMode()==net.minecraft.world.GameMode.SURVIVAL)sawMultiplayerSurvival=true;
        // O servidor só devolve o primeiro testador ao Criativo depois que todas as asserções de MP passam.
        if(tick>=760&&(Boolean.getBoolean("aetheria.arsenalVisualGalleryOnly")||sawMultiplayerSurvival&&c.interactionManager.getCurrentGameMode()==net.minecraft.world.GameMode.CREATIVE)&&galleryTick<0){galleryTick=tick;c.setScreen(null);c.getNetworkHandler().sendChatCommand("arsenalqa gallery");}
        if(galleryTick>0){int age=tick-galleryTick;
            if(age==25)shot(c,"armor-gallery-day.png");
            if(age==30)c.getNetworkHandler().sendChatCommand("arsenalqa scope");
            if(age==45){c.options.useKey.setPressed(true);c.interactionManager.interactItem(c.player,net.minecraft.util.Hand.MAIN_HAND);}
            if(age==60){if(!c.player.isUsingSpyglass())throw new IllegalStateException("Surveyor scope does not activate native zoom");shot(c,"surveyor-scope-zoom.png");Aetheria.LOGGER.info("[ArsenalVisualQA] nativeSurveyorZoom=PASS");}
            if(age==68){c.options.useKey.setPressed(false);c.interactionManager.stopUsingItem(c.player);}
            if(age==80)c.getNetworkHandler().sendChatCommand("time set midnight");if(age==115)shot(c,"armor-gallery-night.png");if(age==150)c.scheduleStop();}
        if(tick==2400)c.scheduleStop();
    }
}
