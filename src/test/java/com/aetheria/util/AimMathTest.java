package com.aetheria.util;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.aetheria.util.AimMath.*;

class AimMathTest {
    private static double miss(double dx,double dy,double dz,int ticks,double gravity,double drag){
        double[] v=launch(dx,dy,dz,ticks,gravity,drag),at=fly(v[0],v[1],v[2],ticks,gravity,drag);
        return Math.sqrt((at[0]-dx)*(at[0]-dx)+(at[1]-dy)*(at[1]-dy)+(at[2]-dz)*(at[2]-dz));
    }
    @Test void theRockPassesThroughThePointUnderTheCrosshairAtEveryRangeOfTheAbility(){
        for(double distance:new double[]{1.5,6,12,18,22,25.3})for(double height:new double[]{-6,-.9,0,1.2,9}){
            int n=flightTicks(Math.sqrt(distance*distance+height*height),ROCK_SPEED);
            assertTrue(miss(distance*.6,height,distance*.8,n,ROCK_GRAVITY,ROCK_DRAG)<1e-9,"distance "+distance+" height "+height);
        }
    }
    @Test void theLaunchIsTheInverseOfTheSteppingWithAndWithoutDrag(){
        assertTrue(miss(3,2,-7,1,.05,.99)<1e-9);assertTrue(miss(3,2,-7,9,.05,1)<1e-9);assertTrue(miss(-11,0,4,40,.03,.95)<1e-9);
        assertEquals(0,sag(1,.02,.99),1e-12);assertEquals(.02,sag(2,.02,.99),1e-12);assertEquals(.02*3,sag(3,.02,1),1e-12);
        assertEquals(1,reach(1,.99),1e-12);assertEquals(1.99,reach(2,.99),1e-12);
    }
    @Test void theArcIsSlightNotALob(){
        // At the full 22 blocks the rock never rises more than a block over the straight line to the mark.
        int n=flightTicks(22,ROCK_SPEED);double[] v=launch(0,0,22,n,ROCK_GRAVITY,ROCK_DRAG);double top=0;
        for(int i=1;i<=n;i++)top=Math.max(top,fly(v[0],v[1],v[2],i,ROCK_GRAVITY,ROCK_DRAG)[1]);
        assertTrue(top<1,"rise "+top);assertTrue(top>.1,"flat "+top);
        // And it leaves the hand at about the speed it is meant to have.
        assertEquals(ROCK_SPEED,Math.sqrt(v[1]*v[1]+v[2]*v[2]),.2);
    }
    @Test void pastTheMarkTheRockComesDownInsteadOfSailingOn(){
        int n=flightTicks(22,ROCK_SPEED);double[] v=launch(0,0,22,n,ROCK_GRAVITY,ROCK_DRAG);
        double vy=v[1];for(int i=0;i<n;i++)vy=vy*ROCK_DRAG-ROCK_GRAVITY;
        double y=0;for(int i=0;i<12;i++){y+=vy;vy=vy*ROCK_DRAG-ROCK_FALL;}
        assertTrue(y<-6,"fell "+y);
    }
    @Test void aWalkingFoeIsLedToWhereItWillBe(){
        // Twelve blocks ahead, walking to the right at four blocks a second.
        double[] lead=intercept(0,0,12,.2,0,ROCK_SPEED);int n=(int)lead[3];
        assertEquals(.2*n,lead[0],1e-9);assertEquals(12,lead[2],1e-9);assertEquals(0,lead[1],1e-9);
        // The flight time it was led by is the flight time to the led point.
        assertEquals(n,flightTicks(Math.sqrt(lead[0]*lead[0]+lead[2]*lead[2]),ROCK_SPEED));
        // A standing foe is not led at all.
        double[] still=intercept(3,1,12,0,0,ROCK_SPEED);assertEquals(3,still[0],1e-9);assertEquals(1,still[1],1e-9);assertEquals(12,still[2],1e-9);
    }
    @Test void aDashIsNotPredictedAsAWalk(){
        double[] lead=intercept(0,0,12,5,0,ROCK_SPEED);
        assertTrue(lead[0]<=LEAD_LIMIT*lead[3]+1e-9,"led by "+lead[0]);
        // A foe running straight away still gets a finite answer.
        double[] away=intercept(0,0,12,0,.7,ROCK_SPEED);assertTrue(away[3]<=80&&away[2]>12);
    }
    @Test void anglesAndEasing(){
        assertEquals(0,degrees(0,0,1,0,0,5),1e-6);assertEquals(90,degrees(1,0,0,0,0,1),1e-6);assertEquals(180,degrees(0,0,0,0,0,1),1e-6);
        assertEquals(4,degrees(0,0,1,Math.sin(Math.toRadians(4)),0,Math.cos(Math.toRadians(4))),1e-6);
        assertEquals(0,ease(0),1e-12);assertEquals(1,ease(1),1e-12);assertEquals(.5,ease(.5),1e-12);assertEquals(1,ease(3),1e-12);
        assertTrue(ease(.1)<.1&&ease(.9)>.9,"slow at both ends");
        assertEquals(1,flightTicks(.2,ROCK_SPEED));assertEquals(8,flightTicks(12,ROCK_SPEED));assertEquals(80,flightTicks(1e6,ROCK_SPEED));
    }
}
