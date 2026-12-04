package com.aetheria.util;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.File;

import static org.junit.jupiter.api.Assertions.*;

/** Every creature listed as glowing really has its layer, and the layer is a detail cut from its own texture. */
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
                // The layer never invents light: a lit pixel is the texture's own colour, on a painted pixel.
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
        // Two creatures side by side do not pulse in step.
        assertNotEquals(CreatureGlow.alpha(10,1,false),CreatureGlow.alpha(10,9,false));
    }
}
