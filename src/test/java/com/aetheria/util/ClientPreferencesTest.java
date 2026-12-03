package com.aetheria.util;

import com.aetheria.client.config.ClientPreferences;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class ClientPreferencesTest {
    @Test void CorruptedFloatsCannotBreakTheHudTransform(){
        var p=new ClientPreferences();p.hudVersion=3;p.hudScale=Float.NaN;p.opacity=Float.POSITIVE_INFINITY;p.validate();
        assertEquals(1,p.hudScale);assertEquals(1,p.opacity);
    }
    @Test void HandEditedValuesStayWithinTheUsableRange(){
        var p=new ClientPreferences();p.hudVersion=3;p.hudScale=20;p.opacity=-2;p.hudLayout="sideways";p.validate();
        assertEquals(1.25F,p.hudScale);assertEquals(.4F,p.opacity);assertEquals("brasao",p.hudLayout);
        p.hudLayout="minimo";p.validate();assertEquals("minimo",p.hudLayout);
    }
    /** Found in the HUD captures: new settings were treated as an old file, and the first save undid the layout chosen. */
    @Test void ALayoutChosenOnAFreshInstallSurvivesBeingSaved(){
        var p=new ClientPreferences();p.hudLayout="cantos";p.opacity=.7F;p.validate();p.validate();
        assertEquals("cantos",p.hudLayout);assertEquals(.7F,p.opacity);assertEquals(3,p.hudVersion);
    }
    /** A file written before the HUD was remade: its see-through setting belonged to the old panel's background. */
    @Test void AFileFromTheOldPanelMovesToTheNewHudOnce(){
        var p=new ClientPreferences();p.hudVersion=2;p.opacity=.5F;p.hudLayout=null;p.questTracker=false;p.skillBar=false;p.validate();
        assertEquals(3,p.hudVersion);assertEquals(1,p.opacity);assertEquals("brasao",p.hudLayout);assertTrue(p.lowHealthVignette);
        assertFalse(p.questTracker,"what the player had switched off stays off");assertFalse(p.skillBar);
        p.opacity=.6F;p.hudLayout="cantos";p.validate();
        assertEquals(.6F,p.opacity,"the move happens once");assertEquals("cantos",p.hudLayout);
    }
}
