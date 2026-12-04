package com.aetheria.client.ui;

import com.aetheria.util.ComboRules;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;

/**
 * A 7x7 pictogram for each elemental state, so the states on an enemy are told apart by shape and not by colour
 * alone: flame, snowflake, bolt, crosshair, cross, drop, cracked stone, wind. Drawn pixel by pixel in the HUD and, as
 * the same bitmap, on the runes above heads.
 */
@Environment(EnvType.CLIENT)
public final class StateGlyphs {
    public static final int SIZE=7;
    private static final String[][] ART={
        /* BURN */      {"...#...","..##...","..###..",".####..",".#####.",".##.##.","..###.."},
        /* CHILL */     {"#..#..#",".#.#.#.","..###..","#######","..###..",".#.#.#.","#..#..#"},
        /* SHOCK */     {"...###.","..###..",".###...",".#####.","...###.","..###..",".##...."},
        /* EXPOSE */    {"..###..",".#...#.","#..#..#","#.###.#","#..#..#",".#...#.","..###.."},
        /* STAGGER */   {"#.....#",".#...#.","..#.#..","...#...","..#.#..",".#...#.","#.....#"},
        /* SOAKED */    {"...#...","..###..","..###..",".#####.",".#####.",".#####.","..###.."},
        /* FRACTURED */ {"###.###","###.###","##.####","##..###","###.###","####.##","####.##"},
        /* WINDSWEPT */ {".####..",".....#.","######.",".......",".#####.","......#",".#####."}};
    /** One bit per pixel, row by row from the top, bit 6 the leftmost column. */
    private static final int[][] ROWS=new int[ART.length][SIZE];
    static{
        for(int s=0;s<ART.length;s++)for(int y=0;y<SIZE;y++){int bits=0;for(int x=0;x<SIZE;x++)if(ART[s][y].charAt(x)=='#')bits|=1<<(SIZE-1-x);ROWS[s][y]=bits;}
    }
    /** Whether the state's pictogram has a pixel at column x, row y (0,0 is the top left). */
    public static boolean pixel(ComboRules.State state,int x,int y){
        int s=state.ordinal();return s<ROWS.length&&x>=0&&x<SIZE&&y>=0&&y<SIZE&&(ROWS[s][y]&(1<<(SIZE-1-x)))!=0;
    }
    public static boolean known(ComboRules.State state){return state.ordinal()<ROWS.length;}
    /** Draws the pictogram with its top left at (x, y), one GUI pixel per cell, runs of pixels merged into single fills. */
    public static void draw(DrawContext g,int x,int y,ComboRules.State state,int argb){
        int s=state.ordinal();if(s>=ROWS.length){g.fill(x+1,y+1,x+SIZE-1,y+SIZE-1,argb);return;}
        for(int row=0;row<SIZE;row++){
            int bits=ROWS[s][row],col=0;
            while(col<SIZE){
                if((bits&(1<<(SIZE-1-col)))==0){col++;continue;}
                int start=col;while(col<SIZE&&(bits&(1<<(SIZE-1-col)))!=0)col++;
                g.fill(x+start,y+row,x+col,y+row+1,argb);
            }
        }
    }
    private StateGlyphs(){}
}
