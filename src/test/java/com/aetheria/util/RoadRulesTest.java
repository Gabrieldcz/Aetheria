package com.aetheria.util;

import static org.junit.jupiter.api.Assertions.*;

import com.aetheria.util.RoadRules.P;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class RoadRulesTest {
    // The five cities of the QA seed 24102026 (capital first).
    static final List<P> CITIES=List.of(new P(-442,240),new P(267,-121),new P(37,-736),new P(-834,529),new P(446,695));

    @Test void theNetworkReachesEveryCityWithFourRoads(){
        var links=RoadRules.links(CITIES);
        assertEquals(4,links.size());
        var reached=new HashSet<Integer>();reached.add(0);
        for(int round=0;round<4;round++)for(var l:links)if(reached.contains(l[0])||reached.contains(l[1])){reached.add(l[0]);reached.add(l[1]);}
        assertEquals(5,reached.size());
    }

    @Test void aRoadLeavesByTheGateFacingTheOtherCity(){
        var a=new P(0,0);
        assertEquals(new P(104,0),RoadRules.gate(a,new P(500,100),104));
        assertEquals(new P(0,-104),RoadRules.gate(a,new P(100,-500),104));
        var route=RoadRules.route(a,104,new P(600,50),112,7);
        assertEquals(new P(104,0),route.get(0));
        assertEquals(new P(128,0),route.get(1)); // straight out of the gate first
        assertEquals(new P(488,50),route.get(route.size()-1));
    }

    @Test void theSameRoadEveryTimeAndBendsStayNearTheLine(){
        long seed=RoadRules.pairSeed("limiar","valcoroa");
        assertEquals(seed,RoadRules.pairSeed("valcoroa","limiar"));
        var a=RoadRules.route(CITIES.get(0),112,CITIES.get(1),104,seed);
        assertEquals(a,RoadRules.route(CITIES.get(0),112,CITIES.get(1),104,seed));
        for(var p:a.subList(2,a.size()-2)){
            // distance from the straight line between the two straight stretches' ends
            var s=a.get(1);var e=a.get(a.size()-2);
            double len=Math.hypot(e.x()-s.x(),e.z()-s.z());
            double off=Math.abs((e.x()-s.x())*(s.z()-p.z())-(s.x()-p.x())*(e.z()-s.z()))/len;
            assertTrue(off<=RoadRules.WANDER+1,"bend "+p+" is "+off+" off the line");
        }
    }

    @Test void theMiddleIsUnbrokenAndThreeWide(){
        var route=RoadRules.route(CITIES.get(0),112,CITIES.get(3),104,RoadRules.pairSeed("valcoroa","forjaluto"));
        var cols=RoadRules.columns(route);
        // every middle column touches another (no gaps a player would step over)
        int lonely=0;
        for(var e:cols.entrySet()){
            if(e.getValue()!=RoadRules.MIDDLE)continue;int x=RoadRules.x(e.getKey()),z=RoadRules.z(e.getKey()),n=0;
            for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)if((dx|dz)!=0&&cols.getOrDefault(RoadRules.pack(x+dx,z+dz),0)==RoadRules.MIDDLE)n++;
            if(n==0)lonely++;
        }
        assertEquals(0,lonely);
        // every middle column has verge or middle on all eight sides
        for(var e:cols.entrySet())if(e.getValue()==RoadRules.MIDDLE){int x=RoadRules.x(e.getKey()),z=RoadRules.z(e.getKey());
            for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)assertTrue(cols.containsKey(RoadRules.pack(x+dx,z+dz)));}
        assertEquals(-1,RoadRules.x(RoadRules.pack(-1,-7)));
        assertEquals(-7,RoadRules.z(RoadRules.pack(-1,-7)));
        assertEquals(RoadRules.pack(-1,-1),RoadRules.chunk(RoadRules.pack(-1,-7)));
    }

    @Test void lampPostsStandBesideTheRoadNotOnIt(){
        var route=RoadRules.route(CITIES.get(0),112,CITIES.get(1),104,RoadRules.pairSeed("valcoroa","limiar"));
        var cols=RoadRules.columns(route);var posts=RoadRules.posts(route);
        assertTrue(posts.size()>=4,"posts "+posts.size()); // about 560 blocks of wandering road: one every 96
        int on=0;for(var p:posts)if(cols.getOrDefault(RoadRules.pack(p.x(),p.z()),0)==RoadRules.MIDDLE)on++;
        assertTrue(on<=posts.size()/4,on+" of "+posts.size()+" on the middle of the road");
    }

    @Test void walkingAlongTheRoad(){
        var bends=List.of(new P(0,0),new P(10,0),new P(10,20));
        var len=RoadRules.lengths(bends);
        assertArrayEquals(new double[]{0,10,30},len,1e-9);
        var n=RoadRules.nearest(bends,len,4,3);
        assertEquals(4,n[0],1e-9);assertEquals(3,n[1],1e-9);
        assertEquals(15,RoadRules.nearest(bends,len,13,5)[0],1e-9);
        assertArrayEquals(new double[]{10,5},RoadRules.at(bends,len,15),1e-9);
        assertArrayEquals(new double[]{10,20},RoadRules.at(bends,len,99),1e-9);
        assertArrayEquals(new double[]{0,0},RoadRules.at(bends,len,-5),1e-9);
    }

    @Test void campsLieOffTheRoadAwayFromThePosts(){
        var route=RoadRules.route(CITIES.get(0),112,CITIES.get(4),104,RoadRules.pairSeed("valcoroa","mare_vela"));
        var cols=RoadRules.columns(route);var camps=RoadRules.camps(route);var posts=RoadRules.posts(route);
        assertFalse(camps.isEmpty());
        for(var c:camps){
            for(var p:posts)assertTrue(Math.hypot(c.x()-p.x(),c.z()-p.z())>6,"camp "+c+" by post "+p);
            assertNotEquals(RoadRules.MIDDLE,cols.getOrDefault(RoadRules.pack(c.x(),c.z()),0),"camp "+c+" on the road");
        }
    }
    @Test void milestonesFaceTheRoadAndCountWhatIsLeft(){
        assertEquals(0,RoadRules.rotationToward(0,1));assertEquals(4,RoadRules.rotationToward(-1,0));
        assertEquals(8,RoadRules.rotationToward(0,-1));assertEquals(12,RoadRules.rotationToward(1,0));
        var route=RoadRules.route(CITIES.get(0),112,CITIES.get(1),104,RoadRules.pairSeed("valcoroa","limiar"));
        var marks=RoadRules.marks(route);var posts=RoadRules.posts(route);double[] lengths=RoadRules.lengths(route);
        assertEquals(2,marks.size());
        assertEquals(posts.getFirst(),marks.get(0).at());assertEquals(posts.getLast(),marks.get(1).at());
        assertTrue(marks.get(0).toEnd()&&!marks.get(1).toEnd());
        double total=lengths[lengths.length-1];
        // Near the start, nearly the whole road is left to the far city; near the end, nearly all of it back.
        for(var m:marks){assertEquals(0,m.metres()%10);assertTrue(m.metres()>total-250&&m.metres()<=total+10,m+" of "+total);}
        // The sign's face points at the road, within one step of the 16.
        for(var m:marks){double along=RoadRules.nearest(route,lengths,m.at().x(),m.at().z())[0];double[] r=RoadRules.at(route,lengths,along);
            double yaw=m.rotation()*22.5,fx=-Math.sin(Math.toRadians(yaw)),fz=Math.cos(Math.toRadians(yaw));
            double dx=r[0]-m.at().x(),dz=r[1]-m.at().z(),len=Math.hypot(dx,dz);
            assertTrue((fx*dx+fz*dz)/len>Math.cos(Math.toRadians(23)),m+" faces away from the road");}
    }

    @Test void milestonesCarryARumorOfTheRoad(){
        // Every rumor a sign can carry is one the diary knows, none of them a city (the front already names one).
        for(String id:RoadRules.SIGN_RUMORS){assertTrue(com.aetheria.journey.DiaryRules.RUMORS.containsKey(id),id);assertFalse(id.startsWith("city_"),id);}
        // Fixed by the place, and spread over all of them along a few hundred posts.
        assertEquals(RoadRules.signRumor(228,-287),RoadRules.signRumor(228,-287));
        var seen=new java.util.HashSet<String>();
        for(int i=0;i<400;i++)seen.add(RoadRules.signRumor(i*37-7000,i*-53+900));
        assertEquals(RoadRules.SIGN_RUMORS.size(),seen.size());
    }
}

