package com.aetheria.city;

import org.junit.jupiter.api.Test;
import java.util.HashSet;
import static org.junit.jupiter.api.Assertions.*;

class CityRaidRulesTest {
    @Test void raidsComeAtNightAndFadeAtDawn(){
        assertFalse(CityRaidRules.startHours(6000));assertTrue(CityRaidRules.startHours(13000));assertTrue(CityRaidRules.startHours(18000));assertFalse(CityRaidRules.startHours(21000));
        assertTrue(CityRaidRules.startHours(24000*5+15000));
        assertFalse(CityRaidRules.dawn(14000));assertFalse(CityRaidRules.dawn(22500));assertTrue(CityRaidRules.dawn(23100));assertTrue(CityRaidRules.dawn(1000));
    }
    @Test void wavesGrowAndTheLastBringsTheCaptain(){
        for(boolean capital:new boolean[]{false,true}){
            int waves=CityRaidRules.waves(capital);assertEquals(capital?4:3,waves);
            int last=0;
            for(int wave=1;wave<=waves;wave++){
                var list=CityRaidRules.wave(wave,waves,1,capital,42);
                assertEquals(CityRaidRules.size(wave,waves,1,capital),list.size());assertTrue(list.size()>last,"waves grow");last=list.size();
                assertEquals(wave==waves,list.contains(CityRaidRules.CAPTAIN),"captain only in the last wave");
                assertEquals(list,CityRaidRules.wave(wave,waves,1,capital,42),"stable for a seed");
                for(var id:list)assertTrue(id.equals(CityRaidRules.CAPTAIN)||id.startsWith("minecraft:")||id.startsWith("aetheria:"),id);
            }
        }
        assertTrue(CityRaidRules.size(1,3,4,false)>CityRaidRules.size(1,3,1,false),"more defenders, a bigger horde");
        for(int p=1;p<10;p++)for(int w=1;w<=4;w++)assertTrue(CityRaidRules.size(w,4,p,true)<=16,"never past sixteen at once");
        var kinds=new HashSet<String>();for(long seed=0;seed<20;seed++)kinds.addAll(CityRaidRules.wave(3,3,2,false,seed));
        assertTrue(kinds.size()>=6,"a mixed horde: "+kinds);
    }
    @Test void defendersAreRewarded(){
        var none=CityRaidRules.reward(3,0,false);var many=CityRaidRules.reward(3,12,false);var crown=CityRaidRules.reward(4,0,true);
        assertTrue(none.xp()>0&&none.emeralds()>0&&none.gems()>=1&&none.gratitude()>=10);
        assertTrue(many.xp()>none.xp()&&many.gems()>none.gems()&&many.gratitude()>none.gratitude(),"kills earn more");
        assertTrue(crown.xp()>none.xp()&&crown.gems()>none.gems(),"the capital pays more");
        assertTrue(CityRaidRules.REST_AFTER_VICTORY>=CityRaidRules.REST_AFTER_FADE&&CityRaidRules.CHANCE>=20,"attacks stay occasional");
    }
}
