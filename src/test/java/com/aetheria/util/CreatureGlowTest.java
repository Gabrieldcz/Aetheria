package com.aetheria.util;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.File;

import static org.junit.jupiter.api.Assertions.*;

/** Toda criatura listada como brilhante tem mesmo sua camada, e a camada é um detalhe recortado da própria textura. */
class CreatureGlowTest {
    private static final String DIR="src/main/resources/assets/aetheria/textures/entity/fantasy/";

    @Test void everyGlowingCreatureHasALayerCutFromItsOwnTexture() throws Exception {
        assertTrue(CreatureGlow.IDS.size()>=15);
        for(String id:CreatureGlow.IDS){
            File baseFile=new File(DIR+id+".png"),glowFile=new File(DIR+id+"_glow.png");
            assertTrue(baseFile.isFile(),id+" has no texture");assertTrue(glowFile.isFile(),id+" has no glow layer");
            var base=ImageIO.read(baseFile);var glow=ImageIO.read(glowFile);
            assertEquals(base.getWidth(),glow.getWidth(),id);assertEquals(base.getHeight(),glow.getHeight(),id);
            int painted=0,lit=0;
            for(int y=0;y<base.getHeight();y++)for(int x=0;x<base.getWidth();x++){
                int b=base.getRGB(x,y),g=glow.getRGB(x,y);
                if((b>>>24)>=200)painted++;
                if((g>>>24)==0)continue;
                lit++;
                // A camada nunca inventa luz: um pixel aceso tem a cor da própria textura, sobre um pixel pintado.
                assertTrue((b>>>24)>=200,id+" glows where the texture is empty at "+x+","+y);
                assertEquals(b&0xFFFFFF,g&0xFFFFFF,id+" glows in another colour at "+x+","+y);
            }
            assertTrue(lit>=2,id+" glow layer is empty");
            assertTrue(lit<=painted*.16,id+" glow layer covers "+lit+" of "+painted+" pixels: that is a body, not a detail");
        }
    }
    @Test void theGlowBreathesGentlyAndHoldsStillWhenMotionIsReduced(){
        int low=255,high=0;
        for(int t=0;t<400;t++){int a=CreatureGlow.alpha(t,7,false);low=Math.min(low,a);high=Math.max(high,a);assertTrue(a>=190&&a<=255);}
        assertTrue(high-low>=40,"the breath is visible");
        for(int t=0;t<50;t++)assertEquals(235,CreatureGlow.alpha(t,7,true));
        // Duas criaturas lado a lado não pulsam em sincronia.
        assertNotEquals(CreatureGlow.alpha(10,1,false),CreatureGlow.alpha(10,9,false));
    }
}
