package com.aetheria.client;

import com.aetheria.client.config.ClientPreferences;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Util;

/**
 * The beat a heavy blow holds for: when a rock of the player's own strikes a foe, the client's world stands still for
 * two or three ticks (the camera still turns with the mouse) and then goes on. Only the picture waits; the server is
 * not slowed. Off with the option, with reduced motion, and never twice within half a second.
 */
@Environment(EnvType.CLIENT)
public final class HitStop {
    private static final int LONGEST=4,REST_MILLIS=450;
    private static long until,rested;
    public static void trigger(int ticks){
        var prefs=ClientPreferences.get();long now=Util.getMeasuringTimeMs();
        if(!prefs.hitStop||prefs.reducedMotion||now<rested)return;
        until=now+Math.clamp(ticks,1,LONGEST)*50L;rested=until+REST_MILLIS;
    }
    /** Asked by the game's clock every frame: while true, no time passes for the world. */
    public static boolean holding(long timeMillis){return timeMillis<until;}
    public static void reset(){until=rested=0;}
    private HitStop(){}
}
