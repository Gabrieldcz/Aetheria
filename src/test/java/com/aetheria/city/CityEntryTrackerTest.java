package com.aetheria.city;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CityEntryTrackerTest {
 @Test void entryExitAndCooldown(){var t=new CityEntryTracker();assertTrue(t.enter("limiar",0));assertFalse(t.enter("limiar",50));assertFalse(t.enter("",60));assertFalse(t.enter("limiar",100));assertFalse(t.enter("limiar",1300));assertFalse(t.enter("",1320));assertTrue(t.enter("limiar",1340));}
 @Test void differentCitiesAndBoundary(){var t=new CityEntryTracker();assertTrue(t.enter("limiar",20));assertTrue(t.enter("vidral",40));assertFalse(t.enter("limiar",60));var r=new CityRegion("a","A","B",224,70,0,64,true);assertTrue(r.contains(160,71,0));assertFalse(r.contains(159.99,71,0));assertFalse(r.contains(224,120,0));}
 @Test void naturalHostilesBlockedInEveryCityButOtherSpawnsUnchanged(){
  for(int[] center:new int[][]{{240,0},{0,-736},{-832,0},{0,1056}}){
   var r=new CityRegion("a","A","B",center[0],70,center[1],64,true);
   for(int dx:new int[]{-64,0,65})for(int dy:new int[]{-8,0,40})for(int dz:new int[]{-64,0,65})assertTrue(r.blocksSpawn(true,true,center[0]+dx,70+dy,center[1]+dz));
   assertFalse(r.blocksSpawn(false,true,center[0],71,center[1]));assertFalse(r.blocksSpawn(true,false,center[0],71,center[1]));
   assertFalse(r.blocksSpawn(true,true,center[0]+66,71,center[1]));assertFalse(r.blocksSpawn(true,true,center[0],111,center[1]));
  }
 }
}
