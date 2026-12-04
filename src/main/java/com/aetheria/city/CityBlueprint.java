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
 private static CityBlueprint read(ServerWorld w,String id){
  if(!List.of("limiar","vidral","forjaluto","mare_vela").contains(id))throw new IllegalArgumentException("Cidade desconhecida: "+id);
  var resource=w.getServer().getResourceManager().getResource(Identifier.of("aetheria","cities/"+id+".json")).orElseThrow();
  try(var in=new InputStreamReader(resource.getInputStream(),StandardCharsets.UTF_8)){
   var b=new Gson().fromJson(in,CityBlueprint.class);
   if(!id.equals(b.id)||b.radius!=64||b.pieces.size()>24||b.residents.size()>8||b.streets.width!=3||b.lamps.spacing<4)throw new IllegalArgumentException("Blueprint inválido: "+id);
   for(var p:b.pieces)if(!p.template.startsWith("aetheria:")||Math.abs(p.x)>56||Math.abs(p.z)>56)throw new IllegalArgumentException("Lote inválido");
   return b;
  }catch(IOException e){throw new IllegalStateException(e);}
 }
}
