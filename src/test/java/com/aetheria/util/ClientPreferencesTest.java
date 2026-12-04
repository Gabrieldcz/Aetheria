package com.aetheria.util;

import com.aetheria.client.config.ClientPreferences;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class ClientPreferencesTest {
    @Test void CorruptedFloatsCannotBreakTheHudTransform(){
        var p=new ClientPreferences();p.hudScale=Float.NaN;p.opacity=Float.POSITIVE_INFINITY;p.validate();
        assertEquals(1,p.hudScale);assertEquals(.82F,p.opacity);
    }
    @Test void HandEditedValuesStayWithinTheUsableRange(){
        var p=new ClientPreferences();p.hudScale=20;p.opacity=-2;p.validate();
        assertEquals(1.25F,p.hudScale);assertEquals(.25F,p.opacity);
    }
}
