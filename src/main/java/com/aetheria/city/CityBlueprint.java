package com.aetheria.city;
import com.google.gson.*;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
public record CityBlueprint(String id,String name,String subtitle,int offsetX,int offsetZ,int waterStep,int radius,String plaza,List<Piece> pieces,Streets streets,Wall wall,Lamps lamps,List<Garden> gardens,List<Resident> residents,List<String> districts){
 public record Piece(String id,String template,int x,int y,int z,String role){}
 public record Streets(List<Integer> x,List<Integer> z,int width){}
 public record Wall(int radius,int height,int gateHalfWidth,int approachLength){}
 public record Lamps(int spacing){}
 public record Garden(int x,int z){}
 public record Resident(String type,int x,int z){}
 /** Lido uma vez a cada recarga de recursos: missões e viajantes pedem isto a cada segundo. */
 private static final Map<String,CityBlueprint> CACHE=new java.util.concurrent.ConcurrentHashMap<>();
 private static volatile Object cachedFor;
 public static CityBlueprint load(ServerWorld w,String id){
  var manager=w.getServer().getResourceManager();
  if(manager!=cachedFor){CACHE.clear();cachedFor=manager;}
  var cached=CACHE.get(id);if(cached!=null)return cached;
  var loaded=read(w,id);CACHE.put(id,loaded);return loaded;
 }
 /** Smallest town that still fits a plaza, a street ring and its lots. */
 static final int MIN_RADIUS=40;
 /** The generator levels {@code HALF} blocks around the centre and keeps {@code APRON} of them for the slope down: a town may not reach past that. */
 static final int MAX_RADIUS=CityGenerator.HALF-CityGenerator.APRON;
 /** A lot's centre keeps this far inside the town edge, so a building never pokes through the wall. */
 static final int LOT_MARGIN=8;
 /** One piece is placed per generator step; past this many a town would keep building long after the player arrived. */
 static final int MAX_PIECES=32,MAX_RESIDENTS=12;
 /**
  * F11: what a blueprint must keep, in place of the old fixed lock (radius exactly 64, street exactly 3, 24 lots at
  * 56 blocks). A town may now be smaller, hold more lots and have its own street width, as long as everything fits
  * inside the ground the generator levels. Each problem is named, so a bad file says what is wrong.
  */
 static List<String> problems(String id,CityBlueprint b){
  var out=new ArrayList<String>();
  if(b==null){out.add("vazio");return out;}
  if(!id.equals(b.id))out.add("id "+b.id+" != "+id);
  if(b.radius<MIN_RADIUS||b.radius>MAX_RADIUS)out.add("raio "+b.radius+" fora de "+MIN_RADIUS+".."+MAX_RADIUS);
  if(b.pieces==null||b.pieces.isEmpty()||b.pieces.size()>MAX_PIECES)out.add("lotes "+(b.pieces==null?0:b.pieces.size())+" fora de 1.."+MAX_PIECES);
  if(b.residents!=null&&b.residents.size()>MAX_RESIDENTS)out.add("moradores "+b.residents.size()+" > "+MAX_RESIDENTS);
  if(b.streets==null||b.streets.width<1||b.streets.width>7)out.add("largura de rua fora de 1..7");
  if(b.lamps==null||b.lamps.spacing<4)out.add("postes a menos de 4 blocos");
  if(b.wall!=null&&(b.wall.radius>b.radius||b.wall.radius<b.radius-LOT_MARGIN))out.add("muralha "+b.wall.radius+" longe da borda "+b.radius);
  if(b.pieces!=null){var ids=new HashSet<String>();int reach=b.radius-LOT_MARGIN;
   for(var p:b.pieces){
    if(p.template==null||!p.template.startsWith("aetheria:"))out.add("molde de fora em "+p.id);
    if(Math.abs(p.x)>reach||Math.abs(p.z)>reach)out.add("lote "+p.id+" fora do raio "+reach);
    if(!ids.add(p.id))out.add("lote repetido "+p.id);
   }}
  return out;
 }
 private static CityBlueprint read(ServerWorld w,String id){
  if(!List.of("limiar","vidral","forjaluto","mare_vela").contains(id))throw new IllegalArgumentException("Cidade desconhecida: "+id);
  var resource=w.getServer().getResourceManager().getResource(Identifier.of("aetheria","cities/"+id+".json")).orElseThrow();
  try(var in=new InputStreamReader(resource.getInputStream(),StandardCharsets.UTF_8)){
   var b=new Gson().fromJson(in,CityBlueprint.class);
   var problems=problems(id,b);if(!problems.isEmpty())throw new IllegalArgumentException("Blueprint inválido: "+id+" "+problems);
   return b;
  }catch(IOException e){throw new IllegalStateException(e);}
 }
}
