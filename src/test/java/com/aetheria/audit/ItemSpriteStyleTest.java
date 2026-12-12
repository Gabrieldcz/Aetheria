package com.aetheria.audit;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Every item sprite in one house style (docs/STYLE_GUIDE.md, front F19): 16 x 16, and no continuous black outline: the
 * edge of the silhouette takes the object's own darkest tone (tools/f16_selout.py). A sprite that is dark through and
 * through (obsidian, the void sigil) may keep a dark edge, because there it is the object's own colour.
 */
class ItemSpriteStyleTest {
    private static final File DIR=new File("src/main/resources/assets/aetheria/textures/item");

    private static double lum(int rgb){return .299*(rgb>>16&255)+.587*(rgb>>8&255)+.114*(rgb&255);}
    private static boolean solid(BufferedImage im,int x,int y){return x>=0&&y>=0&&x<im.getWidth()&&y<im.getHeight()&&(im.getRGB(x,y)>>>24)>127;}

    @Test void everyItemSpriteIsSixteenBySixteenWithoutABlackOutline()throws Exception{
        File[] files=DIR.listFiles((d,n)->n.endsWith(".png"));
        assertNotNull(files);assertTrue(files.length>300,"item sprites: "+(files==null?0:files.length));
        List<String> wrong=new ArrayList<>();
        for(File f:files){
            BufferedImage im=ImageIO.read(f);String n=f.getName();
            if(im.getWidth()!=16||im.getHeight()!=16){wrong.add(n+" is "+im.getWidth()+"x"+im.getHeight());continue;}
            int edge=0,black=0,inner=0,darkInner=0;
            for(int y=0;y<16;y++)for(int x=0;x<16;x++){
                if(!solid(im,x,y))continue;
                int c=im.getRGB(x,y);
                boolean onEdge=!solid(im,x+1,y)||!solid(im,x-1,y)||!solid(im,x,y+1)||!solid(im,x,y-1);
                if(onEdge){edge++;if(Math.max(c>>16&255,Math.max(c>>8&255,c&255))<24)black++;}
                else{inner++;if(lum(c)<40)darkInner++;}
            }
            boolean darkThrough=inner>0&&darkInner>.4*inner;
            if(edge>0&&!darkThrough&&black>.5*edge)wrong.add(n+" has a black outline ("+black+" of "+edge+" edge pixels)");
        }
        assertTrue(wrong.isEmpty(),String.join("\n",wrong));
    }
}
