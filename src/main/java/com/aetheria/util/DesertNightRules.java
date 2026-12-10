package com.aetheria.util;

/**
 * F14: the desert's cold nights. Out on the dunes after dark, under the open sky and far from any fire, the cold creeps
 * in: the game's own freezing (the frost at the screen's edge, a little slowness) grows to {@link #CHILL_CAP}, kept
 * under the 140 ticks at which freezing starts to hurt - the night chills, it does not kill. Leather, a campfire, fire
 * or lava nearby keep it off (leather through the game's own freeze-immune wearables). And the dunes' bones rise:
 * now and then a skeleton digs itself out of the sand near a walker, never more than {@link #RISEN_NEAR} at once; the
 * sun burns them at dawn. Pure, so the tests pin it.
 */
public final class DesertNightRules {
    /** Freezing ticks the cold climbs to; the game hurts from 140. */
    public static final int CHILL_CAP=120;
    /** How far a fire keeps the cold off, and how far the bones rise from a walker. */
    public static final int HEAT=5,RISE_MIN=10,RISE_MAX=20;
    /** At most this many risen within {@link #RISEN_RANGE} blocks of a walker; one chance in {@link #RISE_ODDS} per try. */
    public static final int RISEN_NEAR=3,RISEN_RANGE=48,RISE_ODDS=5;
    private DesertNightRules(){}

    /** The deep of the night: from dusk's end (13000) to just before dawn (23000). */
    public static boolean night(long timeOfDay){long t=Math.floorMod(timeOfDay,24000L);return t>=13000&&t<23000;}

    /** Whether the cold reaches this walker. */
    public static boolean chilled(long timeOfDay,boolean dunes,boolean openSky,boolean nearHeat,boolean canFreeze){
        return night(timeOfDay)&&dunes&&openSky&&!nearHeat&&canFreeze;
    }

    /**
     * The freezing ticks after one game tick. The game itself takes 2 away each tick when not in powder snow, so a
     * chilled walker gains 3 for a net climb of 1 a tick (about 6 s to the cap); warmed, the game's own thaw runs.
     */
    public static int next(int frozen,boolean chilled){
        if(!chilled)return frozen;
        return Math.min(CHILL_CAP+2,frozen+3);
    }

    /** Whether bones may rise near a walker now: night, on the dunes, few enough risen, and the dice say so. */
    public static boolean rise(long timeOfDay,boolean dunes,boolean peaceful,int risenNear,int roll){
        return night(timeOfDay)&&dunes&&!peaceful&&risenNear<RISEN_NEAR&&Math.floorMod(roll,RISE_ODDS)==0;
    }
}
