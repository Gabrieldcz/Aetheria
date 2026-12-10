package com.aetheria.puzzle;

/**
 * F14/F10: "O Caminho do Sol", the buried temple of the Dunas de Ossos. Five unlit braziers stand in the hall: one by
 * each of its four walls and one on top of the obelisk in the middle. They must be lit the way the sun walks the sky -
 * rising in the east, high at noon, setting in the west - and those of the north and the south, the night's, never.
 * (One by every wall, so that however the temple was turned there is always one in the east and one in the west.)
 * A brazier lit out of turn puts them all out. Each brazier's part comes from where it stands in the world, not in the
 * template, so the temple reads right however it was turned when placed. Pure, so the tests pin it.
 */
public final class SunPath {
    public enum Part{DAWN,NOON,DUSK,NIGHT}
    /** The sun's way: what must be lit, in order. */
    public static final Part[] ORDER={Part.DAWN,Part.NOON,Part.DUSK};
    /** After this many wrong tries the temple whispers a hint. */
    public static final int HINT_AFTER=3;
    private SunPath(){}

    /**
     * A brazier's part from its offset to the obelisk's foot (x east, z south, as in the world): the one high above the
     * floor is noon; of the others, the one east is dawn, west dusk, and any to the north (or south) is night.
     */
    public static Part part(int dx,int dy,int dz){
        if(dy>=3)return Part.NOON;
        if(Math.abs(dx)>Math.abs(dz))return dx>0?Part.DAWN:Part.DUSK;
        return Part.NIGHT;
    }

    /** The progress after lighting {@code lit} with {@code done} braziers already right: done+1, or -1 when out of turn. */
    public static int light(int done,Part lit){
        if(done<0||done>=ORDER.length)return -1;
        return ORDER[done]==lit?done+1:-1;
    }

    public static boolean solved(int done){return done==ORDER.length;}
}
