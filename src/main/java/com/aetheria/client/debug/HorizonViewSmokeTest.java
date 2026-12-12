package com.aetheria.client.debug;

import com.aetheria.Aetheria;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

/**
 * F12 QA (isolated runs only): visits the views listed in -Daetheria.horizonViewSpots, as
 * "name:x:y:z:yaw:pitch:time[:weather[:dwell]];..." (time: noon or midnight or ticks; weather: clear, rain or thunder),
 * and takes one screenshot of each once the land around has loaded, so the ground of each biome, its haze and the
 * landmarks on the horizon can be looked at. Stops the server at the end. Started from AetheriaClient when
 * -Daetheria.horizonViewQa is set.
 * <p>F13 dives: y may be "f+N" (N blocks above the sea floor under x,z, found once the column has loaded) or "s-N" (N
 * below sea level) or "g+N" (N above the top block, F15 contact sheets). With a dwell (ticks), the view is held that long and the life in sight is counted every second:
 * fish and gulls drawn by the client (AmbientSea) and living creatures within 32 blocks, logged as "[HorizonQA] life".
 */
public final class HorizonViewSmokeTest {
    /** mode: the game mode for this view (spectator unless given; F10 uses survival to stand on puzzle stones). */
    record Spot(String name,double x,String y,double z,float yaw,float pitch,String time,String weather,int dwell,String mode,String dim){}
    private final List<Spot> spots=new ArrayList<>();
    private int tick,index=-1,at,samples,sum,min=Integer.MAX_VALUE,mobs,drawn;
    private boolean done,placed;

    public HorizonViewSmokeTest(){
        for(String s:System.getProperty("aetheria.horizonViewSpots","").split(";")){
            String[] p=s.split(":");if(p.length<7)continue;
            spots.add(new Spot(p[0],Double.parseDouble(p[1]),p[2],Double.parseDouble(p[3]),Float.parseFloat(p[4]),Float.parseFloat(p[5]),p[6],
                p.length>7?p[7]:"clear",p.length>8?Integer.parseInt(p[8]):0,p.length>9?p[9]:"spectator",p.length>10?p[10].replace('.',':'):""));
        }
        Aetheria.LOGGER.info("[HorizonQA] {} views",spots.size());
    }
    private static void command(MinecraftClient c,String cmd){if(c.getNetworkHandler()!=null)c.getNetworkHandler().sendChatCommand(cmd);}
    private static int length(Spot s){return Math.max(400,s.dwell()+160);}

    /** F4: -Daetheria.bestiaryShots=id,id,...: each creature's bestiary page twice, 3 ticks apart (at full stride), to see its gait move. */
    private final String[] gait=System.getProperty("aetheria.bestiaryShots","").isBlank()?null:System.getProperty("aetheria.bestiaryShots").split(",");
    private void gait(MinecraftClient c){
        if(tick==60){c.setScreen(null);c.options.hudHidden=true;}
        if(tick<100)return;
        int i=(tick-100)/30,ph=(tick-100)%30;
        if(i>=gait.length){if(ph==10){done=true;Aetheria.LOGGER.info("[HorizonQA] finished");command(c,"stop");}return;}
        String id=gait[i].trim();
        if(ph==0){int at=com.aetheria.client.BestiaryScreen.indexOf(id);if(at<0){Aetheria.LOGGER.warn("[HorizonQA] no bestiary entry {}",id);return;}
            var screen=new com.aetheria.client.BestiaryScreen();screen.select(at);c.setScreen(screen);}
        if(ph==20||ph==23)ScreenshotRecorder.saveScreenshot(c.runDirectory,"f12-gait-"+id+(ph==20?"-a":"-b")+".png",c.getFramebuffer(),t->{});
    }
    public void tick(MinecraftClient c){
        if(done||c.player==null||c.getNetworkHandler()==null)return;
        tick++;
        if(gait!=null){gait(c);return;}
        if(tick==60){c.setScreen(null);c.options.hudHidden=true;command(c,"gamemode spectator");command(c,"gamerule doDaylightCycle false");command(c,"weather clear 100000");}
        if(tick<100)return;
        if(index<0||tick==at+length(spots.get(index))){
            if(index>=0){Spot s=spots.get(index);
                ScreenshotRecorder.saveScreenshot(c.runDirectory,"f12-"+s.name()+".png",c.getFramebuffer(),t->Aetheria.LOGGER.info("[HorizonQA] {}",t.getString()));
                // F12 stage 2: the client-only land life around the camera when the picture was taken.
                Aetheria.LOGGER.info("[HorizonQA] land {} flocks {} birds {} butterflies {} fireflies {}",s.name(),com.aetheria.client.AmbientLand.flocks(),
                    com.aetheria.client.AmbientLand.birds(),com.aetheria.client.AmbientLand.butterflies(),com.aetheria.client.AmbientLand.fireflies());
                Aetheria.LOGGER.info("[HorizonQA] cold {} frozen {} strays {}",s.name(),c.player.getFrozenTicks(),
                    c.world.getEntitiesByClass(net.minecraft.entity.mob.StrayEntity.class,c.player.getBoundingBox().expand(32),e->true).size());
                Aetheria.LOGGER.info("[HorizonQA] heat {} mirage {} heat {}",s.name(),String.format(java.util.Locale.ROOT,"%.1f",com.aetheria.client.AmbientDesert.qaMirage()),com.aetheria.client.AmbientDesert.qaHeat()+" "+com.aetheria.client.AmbientDesert.qaWhy());
                // F12: people and llamas within 48 blocks (travellers on a road), with the nearest one's distance.
                var folk=c.world.getEntitiesByClass(com.aetheria.entity.CitizenEntity.class,c.player.getBoundingBox().expand(48),e->true);
                var llamas=c.world.getEntitiesByClass(net.minecraft.entity.passive.LlamaEntity.class,c.player.getBoundingBox().expand(48),e->true);
                Aetheria.LOGGER.info("[HorizonQA] folk {} citizens {} llamas {} nearest {}",s.name(),folk.size(),llamas.size(),
                    folk.stream().mapToDouble(e->e.distanceTo(c.player)).min().orElse(-1));
                if(s.dwell()>0)Aetheria.LOGGER.info("[HorizonQA] life {} avg {} min {} samples {} creatures {} drawn {} depth {}",s.name(),
                    samples==0?0:String.format(java.util.Locale.ROOT,"%.1f",sum/(double)samples),samples==0?0:min,samples,mobs,drawn,c.world.getSeaLevel()-c.player.getBlockY());}
            index++;at=tick;placed=false;samples=sum=mobs=drawn=0;min=Integer.MAX_VALUE;
            if(index>=spots.size()){done=true;Aetheria.LOGGER.info("[HorizonQA] finished");command(c,"stop");return;}
            Spot s=spots.get(index);
            command(c,"time set "+s.time());
            // F16: a view named "nv-..." is shot with night vision (dark places such as the Nether citadel).
            command(c,s.name().startsWith("nv-")?"effect give @s minecraft:night_vision 9999 0 true":"effect clear @s minecraft:night_vision");
            // A view named "...-hud" keeps the HUD on, for what only the HUD shows (the frost frame of the cold nights, F14).
            c.options.hudHidden=!s.name().endsWith("-hud");
            command(c,"gamemode "+s.mode());
            // F14: a view stood in survival (the cold nights, a lair's master waking) must not kill the camera: not the fall
            // from y=200 of a "g+N" view, nor a cactus, nor the night's creatures (resistance does not stop the freezing,
            // which never hurts anyway).
            command(c,s.mode().equals("survival")?"effect give @s minecraft:resistance 9999 4 true":"effect clear @s minecraft:resistance");
            command(c,"weather "+s.weather()+" 100000");
            // Relative heights first go to the surface, so the column below loads before the floor is looked for.
            double y=s.y().startsWith("g")?200:s.y().startsWith("f")||s.y().startsWith("s")?c.world.getSeaLevel()-1:Double.parseDouble(s.y());
            // 11th field: a dimension, with "." for ":" (aetheria.olympus), since ":" separates the fields.
            command(c,(s.dim().isEmpty()?"":"execute in "+s.dim()+" run ")+"tp @s "+s.x()+" "+y+" "+s.z()+" "+s.yaw()+" "+s.pitch());
            placed=!(s.y().startsWith("f")||s.y().startsWith("s")||s.y().startsWith("g"));
        }
        Spot s=spots.get(index);
        if(!placed&&tick==at+80){
            int sea=c.world.getSeaLevel();double y;
            if(s.y().startsWith("s"))y=sea-Integer.parseInt(s.y().substring(2));
            // F15: "g+N", N blocks above the top of whatever stands there (ground, trees), once the column has loaded.
            else if(s.y().startsWith("g"))y=c.world.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING,(int)Math.floor(s.x()),(int)Math.floor(s.z()))+Integer.parseInt(s.y().substring(2));
            else{
                var p=new BlockPos.Mutable((int)Math.floor(s.x()),sea-1,(int)Math.floor(s.z()));
                while(p.getY()>c.world.getBottomY()&&c.world.getFluidState(p).isIn(FluidTags.WATER))p.move(0,-1,0);
                y=Math.min(sea-2,p.getY()+1+Integer.parseInt(s.y().substring(2)));
            }
            // 11th field: a dimension, with "." for ":" (aetheria.olympus), since ":" separates the fields.
            command(c,(s.dim().isEmpty()?"":"execute in "+s.dim()+" run ")+"tp @s "+s.x()+" "+y+" "+s.z()+" "+s.yaw()+" "+s.pitch());placed=true;
        }
        // F12: a view named "bando-..." sends one flock across the frame, timed to be in it when the picture is taken.
        // F12: a view named "viajante-..." calls travellers onto the nearest road, 24 blocks along it, 5 s before the picture.
        // F14: a view named "ossada-..." calls the dunes' bones up in front of the camera, 5 s before the picture.
        if(s.name().startsWith("ossada")&&tick==at+length(s)-100)command(c,"desertnight rise");
        // F14: a view named "covil-rei..." steps in front of the nearest Scorpion King's treasure once the land has loaded.
        if(s.name().startsWith("covil-rei")&&tick==at+100)command(c,"scorpionlair tp");
        // F14: a view with "templo-dentro" in its name steps into the nearest Temple of the Sun; "templo-resolver" also
        // solves its puzzle there (first out of turn, then the sun's way) before the picture.
        if((s.name().contains("templo-dentro")||s.name().contains("templo-resolver"))&&tick==at+100)command(c,"suntemple tp");
        if(s.name().contains("templo-resolver")&&tick==at+200)command(c,"suntemple qa");
        // ... "templo-selo" looks at its treasure from the middle of the hall, "templo-arco" at the arch from outside.
        if(s.name().contains("templo-selo")&&tick==at+120)command(c,"suntemple look");
        // F13: a view with "caca" in its name reports the hunting fish around it at the start and just before the picture.
        if(s.name().contains("caca")&&(tick==at+100||tick==at+length(s)-10))command(c,"oceanqa hunt");
        // ... "golfinho" puts the camera in the nearest boat (the setup leaves one on the spot), for the dolphins to keep it
        // company, and later reports what they did.
        if(s.name().contains("golfinho")&&(tick==at+20||tick==at+90))command(c,"ride @s mount @e[type=minecraft:boat,sort=nearest,limit=1,distance=..8]");
        if(s.name().contains("golfinho")&&tick==at+length(s)-10)command(c,"oceanqa dolphins");
        // ... "reliquias" (F5) lays the relics of the seal guardians in the hotbar and holds the first, so its name shows.
        if(s.name().startsWith("reliquias")&&tick==at+20){String[] r={"tideblade","rootblade","voidblade","tide_sigil","root_sigil","void_sigil","moonblade","sunblade"};
            for(int i=0;i<r.length;i++)command(c,"item replace entity @s hotbar."+i+" with aetheria:"+r[i]);c.player.getInventory().selectedSlot=0;}
        // ... "placa-toque" (F9) touches the block in the crosshair (a milestone's back) as a player would, to note its rumor.
        if(s.name().startsWith("placa-toque")&&tick==at+80&&c.crosshairTarget instanceof net.minecraft.util.hit.BlockHitResult hit&&c.interactionManager!=null)
            c.interactionManager.interactBlock(c.player,net.minecraft.util.Hand.MAIN_HAND,hit);
        // ... "desova" brings a nesting turtle ashore near the camera and, before the picture, counts the eggs laid.
        if(s.name().contains("desova")&&tick==at+100)command(c,"oceanqa nest");
        // ... "gruta" and "ruina" go to the nearest sea cave treasure or sunken ruin chest and look at it.
        if(s.name().contains("gruta")&&tick==at+100)command(c,"oceanqa find cave");
        if(s.name().contains("ruina")&&tick==at+100)command(c,"oceanqa find ruin");
        if(s.name().contains("desova")&&tick==at+length(s)-10)command(c,"oceanqa nest status");
        if(s.name().contains("templo-arco")&&tick==at+120)command(c,"suntemple arch");
        // ... and "covil-rei-vencer..." then strikes him down, to see the lair stay quiet afterwards.
        if(s.name().startsWith("covil-rei-vencer")&&tick==at+300)command(c,"kill @e[type=aetheria:scorpion_king,distance=..64]");
        if((s.name().startsWith("ossada")||s.name().startsWith("frio"))&&tick==at+length(s)-10)command(c,"desertnight status");
        if(s.name().startsWith("viajante")&&tick==at+length(s)-100)command(c,s.name().startsWith("viajante-caravana")?"city traveller caravan":s.name().startsWith("viajante-deserto")?"city traveller desert":"city traveller");
        if(s.name().startsWith("bando")&&tick==at+length(s)-120)com.aetheria.client.AmbientLand.qaFlockAhead(c.player.getEyePos(),c.player.getYaw());
        // Count once a second during the dwell, after the place has had a few seconds to fill.
        if(s.dwell()>0&&tick>at+140&&tick<=at+140+s.dwell()&&(tick-at)%20==0){
            var eye=c.player.getEyePos();
            int fish=com.aetheria.client.ocean.AmbientSea.inSight(eye,32);
            int living=c.world.getEntitiesByClass(net.minecraft.entity.LivingEntity.class,c.player.getBoundingBox().expand(32),e->e!=c.player&&!(e instanceof net.minecraft.entity.player.PlayerEntity)&&e.squaredDistanceTo(eye)<32*32).size();
            int n=fish+living;samples++;sum+=n;min=Math.min(min,n);mobs+=living;drawn+=fish;
        }
    }
}
