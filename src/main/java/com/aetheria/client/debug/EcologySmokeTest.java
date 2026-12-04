package com.aetheria.client.debug;
import com.aetheria.Aetheria;
import com.aetheria.client.BestiaryScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;

/** Cada entrada precisa renderizar num cliente real, incluindo os chefes originais depois que o catálogo cresce. */
public final class EcologySmokeTest {
    private int tick,shotAt,disconnectedTicks;private String pending;
    private void shot(String file){pending=file;shotAt=tick+2;}
    private void click(MinecraftClient c,double x,double y){
        float scale=Math.min(1.5F,Math.min((c.currentScreen.width-12F)/600,(c.currentScreen.height-12F)/350));int ox=Math.round((c.currentScreen.width-600*scale)/2),oy=Math.round((c.currentScreen.height-350*scale)/2);
        c.currentScreen.mouseClicked(ox+x*scale,oy+y*scale,0);
    }
    public void tick(MinecraftClient c){
        if(c.player==null){if(tick>0&&++disconnectedTicks>60)c.scheduleStop();return;}disconnectedTicks=0;tick++;c.getToastManager().clear();
        if(pending!=null&&tick>=shotAt){String file=pending;pending=null;ScreenshotRecorder.saveScreenshot(c.runDirectory,file,c.getFramebuffer(),message->Aetheria.LOGGER.info("[EcologyVisualQA] {}",message.getString()));}
        if(Boolean.getBoolean("aetheria.ecologyBehaviorOnly")){
            if(tick==10){c.setScreen(null);c.getNetworkHandler().sendChatCommand("ecologyqa behaviors");}
            if(tick==80)shot("ecology-native-feeding.png");
            if(tick==360){if(!com.aetheria.client.ClientFieldNotes.discovered("platypus"))throw new IllegalStateException("Server field discovery did not synchronize");Aetheria.LOGGER.info("[EcologyVisualQA] field_notes_network=PASS");c.setScreen(new BestiaryScreen());shot("ecology-discovery-sync.png");}
            if(tick==420)c.scheduleStop();return;
        }
        if(tick==10){c.setScreen(null);c.getNetworkHandler().sendChatCommand("ecologyqa start");}
        int end=80+BestiaryScreen.entryCount()*16;
        if(tick>=80&&tick<end){int index=(tick-80)/16,phase=(tick-80)%16;
            if(phase==0){var screen=new BestiaryScreen();screen.select(index);c.setScreen(screen);}
            if(phase==10){if(!(c.currentScreen instanceof BestiaryScreen screen)||screen.renderedIndex()!=index)throw new IllegalStateException("Bestiary entry failed to render "+index);shot(String.format("ecology-entry-%03d.png",index));}
        }
        if(tick==end+20){var screen=new BestiaryScreen();screen.select(108);c.setScreen(screen);click(c,30,64);for(char ch:"tigre".toCharArray())screen.charTyped(ch,0);if(screen.filteredEntryCount()!=1)throw new IllegalStateException("Localized native bestiary search");shot("ecology-search-tiger.png");}
        if(tick==end+40){c.setScreen(new BestiaryScreen());click(c,30,310);click(c,80,130);var screen=(BestiaryScreen)c.currentScreen;if(!screen.activeBiomeFilter().equals("minecraft:badlands")||screen.filteredEntryCount()<10)throw new IllegalStateException("Exact biome bestiary filter");shot("ecology-biome-badlands.png");}
        if(tick==end+60){var screen=new BestiaryScreen();screen.select(108);c.setScreen(screen);click(c,470,209);shot("ecology-materials-tiger.png");}
        if(tick==end+80){var screen=new BestiaryScreen();screen.select(83);c.setScreen(screen);click(c,470,209);shot("ecology-materials-platypus.png");}
        if(tick==end+100){Aetheria.LOGGER.info("[EcologyVisualQA] {} real entry renders, native search, biome filter and material pages complete",BestiaryScreen.entryCount());c.setScreen(null);c.scheduleStop();}
    }
}
