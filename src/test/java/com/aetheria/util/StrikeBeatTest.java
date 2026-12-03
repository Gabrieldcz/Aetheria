package com.aetheria.util;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StrikeBeatTest {
    private static final int[][] SWINGS={{7,20},{10,24},{14,30},{16,34}};
    @Test void theContactPoseIsWholeOnTheTickTheDamageLands(){
        var b=new StrikeBeat();
        for(int[] s:SWINGS){
            b.strike(s[0],s[0],s[1]);assertEquals(1,b.hit,1e-6,"windup "+s[0]);assertEquals(0,b.gather,1e-6);assertEquals(0,b.open,1e-6,"jaws shut on the prey");
            // Held while the server may still land a lunging blow, then let go.
            b.strike(s[0]+StrikeBeat.HOLD-.01F,s[0],s[1]);assertEquals(1,b.hit,1e-6);
            b.strike(s[1],s[0],s[1]);assertEquals(0,b.hit,1e-6,"back at rest when the swing is over");assertEquals(0,b.gather,1e-6);
        }
    }
    @Test void itGathersFirstAndThrowsTheBlowInTheLastFewTicks(){
        var b=new StrikeBeat();
        for(int[] s:SWINGS){
            float thrown=StrikeBeat.throwTicks(s[0]),start=s[0]-thrown;
            assertTrue(thrown>=2&&thrown<=4,"a blow is quick: "+thrown);assertTrue(start>=s[0]*.6F,"most of the windup is the warning");
            b.strike(0,s[0],s[1]);assertEquals(0,b.gather,1e-6);assertEquals(0,b.hit,1e-6);
            b.strike(start-.001F,s[0],s[1]);assertEquals(1,b.gather,1e-3,"fully gathered when the blow starts");assertEquals(0,b.hit,1e-6);assertEquals(1,b.open,1e-3,"jaws wide");
            // Through the throw the pose goes from the one to the other, never past either, and never back.
            float last=0;
            for(float t=start;t<=s[0];t+=.125F){b.strike(t,s[0],s[1]);assertEquals(1,b.gather+b.hit,1e-5);assertTrue(b.hit>=last-1e-6);last=b.hit;}
            // Recovery only ever lets go.
            last=1;for(float t=s[0];t<=s[1];t+=.25F){b.strike(t,s[0],s[1]);assertTrue(b.hit<=last+1e-6);assertEquals(0,b.gather,1e-6);last=b.hit;}
        }
    }
    @Test void aSpinTurnsOnceAndASwipeHopsOnlyWhileItIsThrown(){
        var b=new StrikeBeat();
        b.strike(5,10,24);assertTrue(b.turn<0&&b.turn>-.1F,"wound back a little");assertEquals(0,b.arc,1e-6);
        b.strike(10,10,24);assertEquals(1,b.turn,1e-6);b.strike(20,10,24);assertEquals(1,b.turn,1e-6,"a whole turn is where it started: no unwinding");
        b.strike(10-StrikeBeat.throwTicks(10)/2,10,24);assertEquals(1,b.arc,1e-3);
    }
    @Test void anAuthoredClipIsWarpedSoItsContactFrameFallsOnTheDamageTick(){
        var b=new StrikeBeat();
        // The drop bear's bite: nine ticks long with its teeth meeting at seven, on a swing whose damage lands at tick 7 of 20.
        b.strike(0,7,20);assertEquals(0,b.warp(7,9),1e-6);
        b.strike(7,7,20);assertEquals(7,b.warp(7,9),1e-6);
        b.strike(20,7,20);assertEquals(9,b.warp(7,9),1e-6);
        // The mosco's slam: contact at 20 of 30, on a swing that lands at 14 of 30. The clip is hurried up to the blow.
        b.strike(14,14,30);assertEquals(20,b.warp(20,30),1e-6);b.strike(7,14,30);assertEquals(10,b.warp(20,30),1e-6);
        float last=-1;for(float t=0;t<=30;t+=.5F){b.strike(t,14,30);float w=b.warp(20,30);assertTrue(w>=last,"time in the clip never runs backwards");assertTrue(w<=30);last=w;}
    }
    @Test void aLeapCrouchesThenStretchesThenLands(){
        var b=new StrikeBeat();
        b.pounce(0,16);assertEquals(0,b.gather,1e-6);assertEquals(0,b.hit,1e-6);
        b.pounce(15.9F,16);assertTrue(b.gather>.95F);assertEquals(0,b.hit,1e-6);
        b.pounce(20,16);assertEquals(0,b.gather,1e-6);assertEquals(1,b.hit,1e-6,"stretched out in the air");
        b.pounce(31,16);assertEquals(0,b.hit,1e-6,"down again");
    }
}
