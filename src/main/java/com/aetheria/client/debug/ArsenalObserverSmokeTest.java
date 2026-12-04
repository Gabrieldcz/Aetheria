package com.aetheria.client.debug;

import com.aetheria.Aetheria;
import com.aetheria.client.ClientResources;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
import java.util.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;

/** Independent real client: receives health/resources, sees the same world and requests a real respawn. */
public final class ArsenalObserverSmokeTest {
    private int tick,respawns;private final Set<Float> health=new TreeSet<>();private final List<Integer> fps=new ArrayList<>();
    public void tick(MinecraftClient c){
        if(c.player==null)return;tick++;c.getToastManager().clear();
        if(!c.player.isAlive()){c.player.requestRespawn();c.setScreen(null);respawns++;return;}
        if(tick%20==0){c.setScreen(null);health.add(c.player.getHealth());if(tick>80)fps.add(c.getCurrentFps());
            var r=ClientResources.get();if(r.mana()<0||r.mana()>r.maxMana()||r.vigor()<0||r.vigor()>r.maxVigor())throw new IllegalStateException("Invalid synchronized resources on second client");}
        if(tick==100||tick==180||tick==360)ScreenshotRecorder.saveScreenshot(c.runDirectory,"observer-"+tick+".png",c.getFramebuffer(),m->Aetheria.LOGGER.info("[ArsenalObserverQA] {}",m.getString()));
        if(tick==1000){try{var out=Path.of("../docs/runtime-audit/arsenal-observer-client.json");Files.createDirectories(out.toAbsolutePath().getParent());Files.writeString(out,new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(Map.of("actual_received_health_values",health,"real_respawn_requests",respawns,"bounded_resource_packets",true,"fps_samples",fps,"limits","FPS measured in this QA scene on a second simultaneous client; not a vanilla comparison or 100-mob benchmark.")),StandardCharsets.UTF_8);}catch(Exception e){throw new RuntimeException(e);}c.scheduleStop();}
    }
}
