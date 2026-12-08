package com.aetheria.client.debug;

import com.aetheria.Aetheria;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;

import java.util.ArrayList;
import java.util.List;

/**
 * F12 QA (isolated runs only): visits the views listed in -Daetheria.horizonViewSpots, as
 * "name:x:y:z:yaw:pitch:time;..." (time: noon or midnight), and takes one screenshot of each once the land around has
 * loaded, so the ground of each biome, its haze and the landmarks on the horizon can be looked at. Stops the server at
 * the end. Started from AetheriaClient when -Daetheria.horizonViewQa is set.
 */
public final class HorizonViewSmokeTest {
    record Spot(String name,double x,double y,double z,float yaw,float pitch,String time,String weather){}
    private final List<Spot> spots=new ArrayList<>();
    private int tick,index=-1,at;
    private boolean done;

    public HorizonViewSmokeTest(){
        for(String s:System.getProperty("aetheria.horizonViewSpots","").split(";")){
            // name:x:y:z:yaw:pitch:time[:weather], weather clear (default), rain or thunder (F14 sandstorm views).
            String[] p=s.split(":");if(p.length<7)continue;
            spots.add(new Spot(p[0],Double.parseDouble(p[1]),Double.parseDouble(p[2]),Double.parseDouble(p[3]),Float.parseFloat(p[4]),Float.parseFloat(p[5]),p[6],p.length>7?p[7]:"clear"));
        }
        Aetheria.LOGGER.info("[HorizonQA] {} views",spots.size());
    }
    private static void command(MinecraftClient c,String cmd){if(c.getNetworkHandler()!=null)c.getNetworkHandler().sendChatCommand(cmd);}

    public void tick(MinecraftClient c){
        if(done||c.player==null||c.getNetworkHandler()==null)return;
        tick++;
        if(tick==60){c.setScreen(null);c.options.hudHidden=true;command(c,"gamemode spectator");command(c,"gamerule doDaylightCycle false");command(c,"weather clear 100000");}
        if(tick<100)return;
        if(index<0||tick==at+400){
            if(index>=0){Spot s=spots.get(index);
                ScreenshotRecorder.saveScreenshot(c.runDirectory,"f12-"+s.name()+".png",c.getFramebuffer(),t->Aetheria.LOGGER.info("[HorizonQA] {}",t.getString()));}
            index++;at=tick;
            if(index>=spots.size()){done=true;Aetheria.LOGGER.info("[HorizonQA] finished");command(c,"stop");return;}
            Spot s=spots.get(index);
            command(c,"time set "+s.time());
            command(c,"weather "+s.weather()+" 100000");
            command(c,"tp @s "+s.x()+" "+s.y()+" "+s.z()+" "+s.yaw()+" "+s.pitch());
        }
    }
}
