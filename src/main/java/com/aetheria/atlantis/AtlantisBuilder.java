package com.aetheria.atlantis;

import com.aetheria.Aetheria;
import net.minecraft.block.*;
import net.minecraft.server.world.ChunkTicketType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.*;
import java.util.*;
import static com.aetheria.atlantis.AtlantisLayout.*;

/**
 * Raises Atlantis a few columns per tick inside a time budget, only on chunks its ticket already loaded (never a
 * synchronous chunk load). Pass 1 lays the plinth, floor, shell and everything in the open sea, but no air: until
 * every shell is closed there is nowhere for water to go. Pass 2 empties the domes and furnishes them; pass 3 checks
 * that no water was left inside; pass 4 brings the people. Blocks are set without neighbour or shape updates, so no
 * fluid tick is ever scheduled and nothing drops.
 */
final class AtlantisBuilder {
 static final int FLAGS=Block.NOTIFY_LISTENERS|Block.FORCE_STATE|Block.SKIP_DROPS;
 static final long BUDGET=Long.getLong("aetheria.atlantisBudgetNanos",5_000_000L);
 private static final ChunkTicketType<ChunkPos> BUILD=ChunkTicketType.create("aetheria_atlantis_build",Comparator.comparingLong(ChunkPos::toLong),300);
 final ServerWorld w;final int ox,oy,oz,sea;
 int pass=1,cursor,waits;long changed,leaks;long startedTick;
 private final int size=PLATFORM*2+1;
 private final BlockPos.Mutable pos=new BlockPos.Mutable();
 AtlantisBuilder(ServerWorld w,BlockPos origin){this.w=w;ox=origin.getX();oy=origin.getY();oz=origin.getZ();sea=w.getSeaLevel();startedTick=w.getTime();}
 /** 0..1 over the three block passes (QA and /aetheria atlantis status). */
 double progress(){return pass>3?1:((pass-1)+cursor/(double)(size*size))/3;}
 void hold(){
  if(w.getTime()%100!=0&&w.getTime()-startedTick>2)return;
  var center=new ChunkPos(ox>>4,oz>>4);w.getChunkManager().addTicket(BUILD,center,(PLATFORM>>4)+2,center);
 }
 /** True when finished. */
 boolean step(){
  hold();
  long end=System.nanoTime()+BUDGET;
  while(System.nanoTime()<end){
   if(pass>3)return true;
   if(cursor>=size*size){Aetheria.LOGGER.info("[Atlantis] pass {} done changed={} leaks={} ticks={}",pass,changed,leaks,w.getTime()-startedTick);pass++;cursor=0;continue;}
   int x=cursor%size-PLATFORM,z=cursor/size-PLATFORM;
   if(x*x+z*z>PLATFORM*PLATFORM){cursor++;continue;}
   if(!w.isChunkLoaded((ox+x)>>4,(oz+z)>>4)){waits++;return false;} // the ticket brings it in; come back next tick
   switch(pass){case 1->outer(x,z);case 2->inner(x,z,false);default->inner(x,z,true);}
   cursor++;
  }
  return false;
 }
 private void put(int x,int y,int z,BlockState s){
  pos.set(ox+x,oy+y,oz+z);
  var cur=w.getBlockState(pos);if(cur.equals(s))return;
  w.setBlockState(pos,s,FLAGS);changed++;
 }
 private void outer(int x,int z){
  // The plinth goes down to the first solid ground (at most 40 blocks); basins and the canal sink one block into it.
  for(int y=-1;y>=-40&&oy+y>w.getBottomY();y--){
   var st=floor(x,y,z);if(st!=null){put(x,y,z,st);continue;}
   pos.set(ox+x,oy+y,oz+z);var cur=w.getBlockState(pos);
   if(cur.isOpaqueFullCube(w,pos)&&cur.getFluidState().isEmpty())break;
   put(x,y,z,foundation(x,y,z));
  }
  put(x,0,z,floor(x,0,z));
  boolean near=near(x,z);var here=featuresAt(x,z);var water=Blocks.WATER.getDefaultState();
  int top=Math.min(TOP,sea-1-oy);
  for(int y=1;y<=top;y++){
   int kind=near&&y<=DOME_TOP+1?kind(x,y,z):OUTSIDE;
   if(kind==INSIDE)continue;
   if(kind==SHELL){put(x,y,z,shell(x,y,z));continue;}
   var st=exterior(x,y,z,here);
   if(st!=null){put(x,y,z,st);continue;}
   // Open sea: whatever stood here (sand, rock, a stray kelp) gives way to water.
   pos.set(ox+x,oy+y,oz+z);var cur=w.getBlockState(pos);
   if(!cur.isOf(Blocks.WATER)||!cur.getFluidState().isStill())put(x,y,z,water);
  }
 }
 private void inner(int x,int z,boolean check){
  if(!near(x,z))return;
  var d=domeAt(x,z);
  for(int y=1;y<=DOME_TOP;y++){
   if(!inside(x,y,z))continue;
   var st=d==null?null:AtlantisDistricts.interior(d,x-d.x(),y,z-d.z());
   if(st==null)st=Blocks.AIR.getDefaultState();else st=st.isOf(Blocks.WATER)||st.isOf(Blocks.CONDUIT)||st.isOf(Blocks.SEA_PICKLE)?st:dry(st);
   if(check){pos.set(ox+x,oy+y,oz+z);var cur=w.getBlockState(pos);if(!cur.getFluidState().isEmpty()&&st.getFluidState().isEmpty())leaks++;}
   put(x,y,z,st);
  }
 }
}
