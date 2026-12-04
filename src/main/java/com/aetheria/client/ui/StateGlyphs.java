package com.aetheria.client.ui;

import com.aetheria.util.ComboRules;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;

/**
 * Um pictograma 7x7 para cada estado elemental, para os estados num inimigo serem distinguidos pela forma e não só pela
 * cor: chama, floco de neve, raio, mira, cruz, gota, pedra rachada, vento. Desenhado pixel a pixel no HUD e, com
 * o mesmo bitmap, nas runas acima das cabeças.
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
    /** Um bit por pixel, linha por linha a partir do topo, o bit 6 é a coluna mais à esquerda. */
    private static final int[][] ROWS=new int[ART.length][SIZE];
    static{
        for(int s=0;s<ART.length;s++)for(int y=0;y<SIZE;y++){int bits=0;for(int x=0;x<SIZE;x++)if(ART[s][y].charAt(x)=='#')bits|=1<<(SIZE-1-x);ROWS[s][y]=bits;}
    }
    /** Se o pictograma do estado tem um pixel na coluna x, linha y (0,0 é o canto superior esquerdo). */
    public static boolean pixel(ComboRules.State state,int x,int y){
        int s=state.ordinal();return s<ROWS.length&&x>=0&&x<SIZE&&y>=0&&y<SIZE&&(ROWS[s][y]&(1<<(SIZE-1-x)))!=0;
    }
    public static boolean known(ComboRules.State state){return state.ordinal()<ROWS.length;}
    /** Desenha o pictograma com o canto superior esquerdo em (x, y), um pixel de GUI por célula, sequências de pixels juntadas num só preenchimento. */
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
