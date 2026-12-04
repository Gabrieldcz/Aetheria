package com.aetheria.city;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;

class CitySitesTest {
    private static com.google.gson.JsonObject city(String id)throws Exception{
        try(var in=CitySitesTest.class.getResourceAsStream("/data/aetheria/cities/"+id+".json")){
            assertNotNull(in,id);return JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();}
    }
    @Test void linesMatchTheCityBlueprints()throws Exception{
        String[] ids={"limiar","vidral","forjaluto","mare_vela"};
        for(int i=0;i<ids.length;i++){var j=city(ids[i]);var l=CitySites.LINES.get(i);
            assertEquals(j.get("offsetX").getAsInt(),l.x(),ids[i]);assertEquals(j.get("offsetZ").getAsInt(),l.z(),ids[i]);
            int step=j.get("waterStep").getAsInt();
            assertEquals(Integer.signum(l.x())*step,l.stepX(),ids[i]);assertEquals(Integer.signum(l.z())*step,l.stepZ(),ids[i]);}
    }
    @Test void cityCentresAndTheirWaterStepsAreReserved(){
        assertTrue(CitySites.reserved(224,0,CitySites.LINES));
        assertTrue(CitySites.reserved(224+48,0,CitySites.LINES)); // saiu de cima da água
        assertTrue(CitySites.reserved(0,960+96+150,CitySites.LINES));
        assertTrue(CitySites.reserved(-480,0,CitySites.LINES));
        assertTrue(CitySites.reserved(-656,-176,CitySites.LINES));
    }
    @Test void openCountryIsNot(){
        assertFalse(CitySites.reserved(600,600,CitySites.LINES));
        assertFalse(CitySites.reserved(2000,0,CitySites.LINES));
        assertFalse(CitySites.reserved(0,-1400,CitySites.LINES));
    }
}
