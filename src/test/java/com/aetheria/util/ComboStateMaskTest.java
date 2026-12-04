package com.aetheria.util;

import com.aetheria.util.ComboRules.State;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Estados elementais no fio (mascara + ticks restantes) e a contabilidade do cliente para as runas sobre os inimigos. */
class ComboStateMaskTest {
    @Test void maskRoundTripsEverySubset(){
        for(int m=0;m<=ComboStateMask.ALL;m++)assertEquals(m,ComboStateMask.mask(ComboStateMask.states(m)));
        assertEquals(EnumSet.of(State.BURN,State.SHOCK),ComboStateMask.states(ComboStateMask.mask(List.of(State.SHOCK,State.BURN))));
        // Oito estados desde as classes elementais (água, terra e ar se juntaram aos cinco primeiros): um bit cada.
        assertEquals(255,ComboStateMask.ALL);assertEquals(8,State.values().length);
        // Os cinco primeiros mantêm os bits pelos quais clientes e logs antigos os conhecem.
        assertEquals(1,ComboStateMask.bit(State.BURN));assertEquals(2,ComboStateMask.bit(State.CHILL));assertEquals(4,ComboStateMask.bit(State.SHOCK));assertEquals(8,ComboStateMask.bit(State.EXPOSE));assertEquals(16,ComboStateMask.bit(State.STAGGER));
    }
    @Test void encodeDropsExpiredAndKeepsOrdinalOrder(){
        var expiry=new EnumMap<State,Long>(State.class);expiry.put(State.STAGGER,150L);expiry.put(State.BURN,120L);expiry.put(State.CHILL,100L);
        var enc=ComboStateMask.encode(expiry,100);
        assertEquals(ComboStateMask.bit(State.BURN)|ComboStateMask.bit(State.STAGGER),enc.mask());
        assertArrayEquals(new int[]{20,50},enc.ticks());
        assertEquals(0,ComboStateMask.encode(Map.of(),0).mask());
    }
    @Test void trackerExpiresEachStateOnItsOwnClock(){
        var t=new ComboStateMask.Tracker();var enc=ComboStateMask.encode(Map.of(State.BURN,120L,State.EXPOSE,200L),100);
        t.apply(7,enc.mask(),enc.ticks(),1000);
        assertEquals(List.of(new ComboStateMask.Active(State.BURN,20),new ComboStateMask.Active(State.EXPOSE,100)),t.active(7,1000));
        assertEquals(List.of(new ComboStateMask.Active(State.EXPOSE,50)),t.active(7,1050));
        t.prune(1050);assertFalse(t.isEmpty());
        t.prune(1100);assertTrue(t.isEmpty());assertTrue(t.active(7,1100).isEmpty());
    }
    @Test void consumptionReplacesAndZeroMaskForgets(){
        var t=new ComboStateMask.Tracker();
        t.apply(3,ComboStateMask.bit(State.BURN)|ComboStateMask.bit(State.SHOCK),new int[]{80,60},0);
        t.apply(3,ComboStateMask.bit(State.SHOCK),new int[]{60},10);
        assertEquals(List.of(new ComboStateMask.Active(State.SHOCK,60)),t.active(3,10));
        t.apply(3,0,new int[0],11);assertTrue(t.isEmpty());
    }
    @Test void unknownIdsAndMalformedInputNeverThrow(){
        var t=new ComboStateMask.Tracker();
        assertTrue(t.active(42,0).isEmpty());
        t.apply(1,ComboStateMask.bit(State.CHILL)|ComboStateMask.bit(State.SHOCK),new int[]{30},0);
        assertEquals(List.of(new ComboStateMask.Active(State.CHILL,30)),t.active(1,0));
        t.apply(2,0xFFFF,null,0);assertTrue(t.active(2,0).isEmpty());
    }
}
