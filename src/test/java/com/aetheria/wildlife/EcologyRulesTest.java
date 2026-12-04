package com.aetheria.wildlife;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class EcologyRulesTest {
    private boolean allowed(String medium,boolean water,boolean lava,boolean support){return EcologyRules.allowed(false,false,medium,false,water,lava,support,true,true,0,7);}
    @Test void flyingFaunaCanUseEmptySkyWithoutInventingGround(){assertTrue(allowed("air",false,false,false));assertFalse(allowed("land",false,false,false));}
    @Test void lavaFaunaRequiresLavaRatherThanWater(){assertTrue(allowed("lava",false,true,false));assertFalse(allowed("lava",true,false,false));assertFalse(allowed("water",false,true,false));}
    @Test void peacefulAndLightingStillProtectPlayers(){assertFalse(EcologyRules.allowed(true,true,"air",false,false,false,false,true,true,0,15));assertFalse(EcologyRules.allowed(true,false,"air",false,false,false,false,true,true,12,7));}
    @Test void amphibiansCanSpawnInWaterButOrdinaryLandAnimalsCannot(){assertTrue(EcologyRules.allowed(false,false,"land",true,true,false,false,true,true,10,15));assertFalse(allowed("land",true,false,true));}
    @Test void activityAndClearanceAreRequired(){assertFalse(EcologyRules.allowed(false,false,"air",false,false,false,false,false,true,0,15));assertFalse(EcologyRules.allowed(false,false,"air",false,false,false,false,true,false,0,15));}
    @Test void samplingUsesMonotonicTicksAndDamageCannotOneShot(){assertEquals(1,EcologyRules.sampleDay(24001));assertEquals(0,EcologyRules.sampleDay(-5));assertEquals(5.6F,EcologyRules.chainDamage(100,20),.001);}
}
