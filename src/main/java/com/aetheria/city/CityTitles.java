package com.aetheria.city;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.networking.v1.*;
import java.util.*;
public final class CityTitles {
    private static final Map<UUID,CityEntryTracker> entries=new HashMap<>();
    public static void init(){
        ServerLifecycleEvents.SERVER_STOPPED.register(s->entries.clear());
        ServerPlayConnectionEvents.DISCONNECT.register((h,s)->entries.remove(h.player.getUuid()));
        ServerTickEvents.END_SERVER_TICK.register(s->{if(s.getTicks()%20!=0)return;
            for(var p:s.getPlayerManager().getPlayerList()){
                var r=CityWorldState.get(p.getServerWorld()).cities.values().stream().filter(c->c.built()&&c.contains(p.getX(),p.getY(),p.getZ())).findFirst().orElse(null);
                if(entries.computeIfAbsent(p.getUuid(),k->new CityEntryTracker()).enter(r==null?"":r.id(),s.getOverworld().getTime())&&r!=null){
                    ServerPlayNetworking.send(p,new com.aetheria.network.CityTitlePayload(r.id(),r.name(),r.subtitle()));
                    com.aetheria.Aetheria.LOGGER.info("[City] title player={} city={} tick={}",p.getUuid(),r.id(),s.getOverworld().getTime());
                }
            }
        });
    }
}
