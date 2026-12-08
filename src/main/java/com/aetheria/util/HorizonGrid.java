package com.aetheria.util;

/**
 * F12: where the landmarks seen from afar stand. The world is cut into square cells of {@link #CELL} chunks and each
 * cell holds one landmark, in a chunk drawn from the world seed and kept away from the cell's edges, so two never
 * stand closer than {@link #MIN_GAP} chunks and something is always within sight (a cell is 320 blocks wide; the
 * default view reaches 192). Pure (no game types): the unit tests count them over a 1000 x 1000 square.
 */
public final class HorizonGrid {
    private HorizonGrid(){}
    /** Cell side, in chunks. */
    public static final int CELL=20;
    /** First and last chunk of a cell (inclusive) a landmark may take. */
    public static final int LO=3,HI=16;
    /** Two landmarks are at least this many chunks apart on one axis when their cells touch. */
    public static final int MIN_GAP=CELL-(HI-LO);

    /** The chunk of cell (cx, cz) that holds its landmark, as {chunkX, chunkZ}. */
    public static int[] chosen(long seed,int cx,int cz){
        long h=mix(seed^(cx*0x9E3779B97F4A7C15L)^(cz*0xC2B2AE3D27D4EB4FL));
        int span=HI-LO+1;
        int dx=LO+(int)Math.floorMod(h,span),dz=LO+(int)Math.floorMod(h>>>20,span);
        return new int[]{cx*CELL+dx,cz*CELL+dz};
    }
    /** True when this chunk holds its cell's landmark. */
    public static boolean holds(long seed,int chunkX,int chunkZ){
        int[] c=chosen(seed,Math.floorDiv(chunkX,CELL),Math.floorDiv(chunkZ,CELL));
        return c[0]==chunkX&&c[1]==chunkZ;
    }
    /** A number from 0 to 1 for the landmark of this chunk: picks the kind and the look, the same for every run. */
    public static double roll(long seed,int chunkX,int chunkZ,int salt){
        long h=mix(seed+chunkX*341873128712L+chunkZ*132897987541L+salt*0x632BE59BD9B4E019L);
        return (h>>>11)*0x1.0p-53;
    }
    private static long mix(long z){
        z=(z^(z>>>30))*0xBF58476D1CE4E5B9L;z=(z^(z>>>27))*0x94D049BB133111EBL;return z^(z>>>31);
    }
}
