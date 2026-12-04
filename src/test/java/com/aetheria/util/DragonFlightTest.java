package com.aetheria.util;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.aetheria.util.DragonFlight.*;

class DragonFlightTest {
    @Test void aRiddenDragonTakesOffAndTouchesDownOnTheSameRuleOnBothSides(){
        assertTrue(wantsUp(-25,1));assertFalse(wantsUp(-25,0));assertFalse(wantsUp(0,1));
        // On the ground it leaves only when asked; with no ground under it, it is flying whether asked or not.
        assertFalse(takesOff(true,0,1));assertTrue(takesOff(true,-30,1));assertTrue(takesOff(false,40,0));
        // Touchdown: nose down, or the reins slack. Never while the rider asks for the sky, never in the air.
        assertTrue(lands(true,35,1));assertTrue(lands(true,0,0));assertTrue(lands(true,5,-1));
        assertFalse(lands(true,-30,1));assertFalse(lands(false,60,0));
        // Skimming the ground at speed with the head level is still flight (the old rule, kept).
        assertFalse(lands(true,0,1));assertFalse(lands(true,20,1));
        // The same inputs can never both take off and land.
        for(float pitch=-90;pitch<=90;pitch+=5)for(float forward=-1;forward<=1;forward++)
            assertFalse(lands(true,pitch,forward)&&takesOff(true,pitch,forward),pitch+" "+forward);
    }
    @Test void theBodyTurnsAtADragonsPaceAndNeverPastTheRider(){
        assertTrue(turnRate(true,1.3)<turnRate(true,0));assertTrue(turnRate(true,0)<turnRate(false,0)); // wide at speed, quick hovering, quicker on foot
        assertEquals(4.5F,turnRate(true,5),1e-6);assertEquals(10F,turnRate(true,0),1e-6);
        // A small correction is made at once; a big one is spread over several ticks, the short way round.
        assertEquals(3,turn(0,3,true,1),1e-4);
        float step=turn(0,170,true,1);assertEquals(6,step,1e-4);
        assertEquals(-turnRate(true,0),turn(0,-170,true,0),1e-4);
        assertEquals(360-10,turn(360,190,true,0)+0,1e-3); // 360 -> 190 is 170 to the left: one step of 10
        float yaw=0;int ticks=0;while(Math.abs(yaw-179)>1e-3&&ticks<100){yaw=turn(yaw,179,true,1.3);ticks++;}
        assertTrue(ticks>20&&ticks<50,"a half turn at full speed is a second or two, not a snap: "+ticks);
        // Hovering, the same turn takes under a second.
        yaw=0;ticks=0;while(Math.abs(yaw-179)>1e-3&&ticks<100){yaw=turn(yaw,179,true,0);ticks++;}
        assertTrue(ticks<=18,"hovering half turn: "+ticks);
    }
    @Test void itFlaresBeforeItTouches(){
        assertEquals(-1.2,flare(-1.2,9),1e-9);           // high up the dive is the rider's
        assertEquals(.3,flare(.3,0),1e-9);               // climbing is never slowed
        assertEquals(-.1,flare(-1.2,0),1e-9);            // the last block is taken gently
        assertTrue(flare(-1.2,1)>flare(-1.2,3));         // slower the nearer the ground
        assertEquals(-.05,flare(-.05,0),1e-9);           // already slower than the limit: untouched
        double v=-1.2;for(int c=4;c>=0;c--){double f=flare(v,c);assertTrue(f>=v);v=f;}
    }
    @Test void headwayInTheAirIsMeasuredInThreeDimensions(){
        var stall=new Stall();
        // Climbing a cliff face straight up is headway: it never reads as stuck.
        for(int i=0;i<40;i++)assertFalse(stall.sample(0,i*1.2,0,true,8));
        stall.reset();
        // Pressed against a ceiling, trying: stuck after the limit, and not before.
        for(int i=0;i<8;i++)assertFalse(stall.sample(5,60,5,true,8),"sample "+i);
        assertTrue(stall.sample(5.1,60.05,5,true,8));assertEquals(8,stall.samples());
        // Hovering on purpose is not being stuck.
        assertFalse(stall.sample(5,60,5,false,8));assertEquals(0,stall.samples());
    }
    @Test void underARoofItFliesBetweenFloorAndCeilingNotAboveTheHeightmap(){
        // In the open: the wanted height, kept clear of the terrain there.
        assertEquals(90,cruise(70,83,7,false,Double.NaN,Double.NaN,2.6),1e-9);
        assertEquals(100,cruise(100,83,7,false,Double.NaN,Double.NaN,2.6),1e-9);
        // The Nether: the "terrain top" is the bedrock roof at 128. Aiming seven above it pinned the dragon to the rock.
        double y=cruise(45,128,7,true,34,52,2.6);
        assertTrue(y<52-2.6&&y>34,"between floor and ceiling: "+y);
        // A low cave: it keeps off the floor even when there is no room for the height it wanted.
        assertEquals(35,cruise(45,128,7,true,34,36,2.6),1e-9);
        // Nothing measured: the wanted height stands.
        assertEquals(45,cruise(45,128,7,true,Double.NaN,Double.NaN,2.6),1e-9);
    }
    @Test void aTameDragonNeverComesDownWhereThereIsNothingToStandOn(){
        // The plain cases still follow Tactics.follow.
        assertEquals(Follow.TELEPORT,follow(80,0,false,false,0,0,true,false));
        assertEquals(Follow.STAY,follow(5,0,false,false,0,0,true,false));
        assertEquals(Follow.WALK,follow(12,0,false,false,0,0,true,false));
        assertEquals(Follow.FLY,follow(30,0,false,false,0,0,true,false));
        assertEquals(Follow.FLY,follow(12,0,false,false,8,0,true,false));
        assertEquals(Follow.LAND,follow(6,0,true,false,0,0,true,false));
        assertEquals(Follow.FLY,follow(6,0,true,true,0,0,true,false));
        // Owner in a boat, on a treetop, on a spire: no landing ground, so it hovers instead of dropping into the sea.
        assertEquals(Follow.HOVER,follow(6,0,true,false,0,0,false,false));
    }
    @Test void aFlightThatLeadsNowhereEndsOnTheGroundOrBesideItsOwner(){
        // Three seconds of no headway in the air: near, it settles where it is; far, it is brought to its owner.
        assertEquals(Follow.FLY,follow(18,-6,true,false,0,FLIGHT_STUCK-1,false,false));
        assertEquals(Follow.SETTLE,follow(18,-6,true,false,0,FLIGHT_STUCK,false,false));
        assertEquals(Follow.TELEPORT,follow(30,-20,true,false,0,FLIGHT_STUCK,false,false));
        // Settled, it waits: it does not take off into the same roof again, even though the plain rule says fly.
        assertEquals(Follow.FLY,follow(30,-6,false,false,0,0,false,false));
        assertEquals(Follow.STAY,follow(30,-6,false,false,0,0,false,true));
        assertEquals(Follow.STAY,follow(18,-6,false,false,0,0,false,true));
        assertEquals(Follow.STAY,follow(40,-20,false,false,9,0,false,true));
        // ...but it is never left behind for good: past 64 blocks it is brought along as always.
        assertEquals(Follow.TELEPORT,follow(70,-20,false,false,0,0,false,true));
        // The wait ends when the owner is back under the sky, has gone elsewhere, or has come to it.
        assertTrue(stopsWaiting(true,0,18));assertTrue(stopsWaiting(false,13,18));assertTrue(stopsWaiting(false,0,5));
        assertFalse(stopsWaiting(false,6,18));
    }
    @Test void aWildDragonDoesNotSpendFireOnAWall(){
        assertFalse(abortsBreath(0));assertFalse(abortsBreath(BREATH_BLIND-1));assertTrue(abortsBreath(BREATH_BLIND));
        // It circles wide and high with a line, and draws in and down as the seconds without one add up, to a floor.
        assertEquals(16,orbitRadius(0),1e-9);assertEquals(11,orbitHeight(0),1e-9);
        assertTrue(orbitRadius(60)<orbitRadius(0)&&orbitHeight(60)<orbitHeight(0));
        assertEquals(9,orbitRadius(100000),1e-9);assertEquals(5,orbitHeight(100000),1e-9);
        for(int b=0;b<400;b+=20){assertTrue(orbitRadius(b+20)<=orbitRadius(b));assertTrue(orbitHeight(b+20)<=orbitHeight(b));}
    }
    @Test void onFootItNeitherSitsBlindNorLeavesPreyItCanSeeInPeace(){
        // The old reasons to leave the ground still hold.
        assertTrue(leavesGround(241,5,false,false,false,0));assertTrue(leavesGround(50,19,false,false,false,0));
        assertTrue(leavesGround(50,5,true,false,false,0));assertTrue(leavesGround(50,5,false,true,false,0));assertTrue(leavesGround(50,5,false,false,true,0));
        assertFalse(leavesGround(50,5,false,false,false,0));
        // New: three seconds without a sight of its prey, and it is off the roof of their hole.
        assertFalse(leavesGround(70,3,false,false,false,59));assertTrue(leavesGround(70,3,false,false,false,60));
        assertFalse(leavesGround(30,3,false,false,false,200)); // not in the first three seconds after landing
        // Prey in sight that it cannot get to is breathed on from the ground, once it has stopped making headway.
        assertTrue(groundBreath(9,true,0,2));assertTrue(groundBreath(13,true,0,5));
        assertFalse(groundBreath(9,false,0,6));  // needs a line
        assertFalse(groundBreath(4,true,0,6));   // in reach of the bite
        assertFalse(groundBreath(20,true,0,6));  // out of the cone
        assertFalse(groundBreath(9,true,30,6));  // still cooling
        assertFalse(groundBreath(9,true,0,0));   // still running them down on open ground: the old fight, unchanged
        assertFalse(groundBreath(9,true,0,1));
    }
    @Test void theChosenMoveIsCheckedAgainstWhatItCanDoFromThere(){
        // A breath is not begun at prey it has no line to.
        assertEquals(1,wildMove(1,false,true,true));assertEquals(0,wildMove(1,false,false,true));
        // A landing stands when the ground is dry and the last one was not for nothing.
        assertEquals(4,wildMove(4,false,false,true));assertEquals(4,wildMove(4,false,true,true));
        // After a futile landing, or over water: a breath if it has a line, else it keeps circling.
        assertEquals(1,wildMove(4,true,true,true));assertEquals(0,wildMove(4,true,false,true));
        assertEquals(1,wildMove(4,false,true,false));assertEquals(0,wildMove(4,false,false,false));
        // Dives and strafing runs are left as chosen.
        assertEquals(2,wildMove(2,true,false,false));assertEquals(3,wildMove(3,true,true,false));
    }
}
