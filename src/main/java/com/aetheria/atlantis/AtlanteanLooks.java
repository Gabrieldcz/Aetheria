package com.aetheria.atlantis;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * A aparência de cada atlante (assets/aetheria/atlanteans.json, gerado por tools/generate_atlanteans.py): pele, camada
 * de runas brilhantes, braços finos, as barbatanas, coroas e ombreiras de concha que usam com suas cores, e o que carregam. Lido do
 * jar do mod, para que servidor (equipamento) e cliente (modelo) concordem.
 */
public final class AtlanteanLooks {
 public record Variant(int index,String id,String role,boolean female,boolean slim,List<String> accessories,Map<String,Integer> tint,String main){}
 private static List<Variant> variants;
 public static synchronized List<Variant> all(){
  if(variants==null){
   JsonObject json;
   try(var in=AtlanteanLooks.class.getResourceAsStream("/assets/aetheria/atlanteans.json")){json=JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();}
   catch(Exception e){throw new IllegalStateException("atlanteans.json",e);}
   var list=new ArrayList<Variant>();
   for(var el:json.getAsJsonArray("variants")){
    var v=el.getAsJsonObject();var acc=new ArrayList<String>();for(var a:v.getAsJsonArray("accessories"))acc.add(a.getAsString());
    var tint=new HashMap<String,Integer>();for(var t:v.getAsJsonObject("tint").entrySet())tint.put(t.getKey(),Integer.parseInt(t.getValue().getAsString(),16));
    list.add(new Variant(list.size(),v.get("id").getAsString(),v.get("role").getAsString(),v.get("female").getAsBoolean(),v.get("slim").getAsBoolean(),
     List.copyOf(acc),Map.copyOf(tint),v.get("main").isJsonNull()?null:v.get("main").getAsString()));
   }
   variants=List.copyOf(list);
  }
  return variants;
 }
 public static Variant get(int index){var all=all();return index<0||index>=all.size()?null:all.get(index);}
 public static Variant byId(String id){for(var v:all())if(v.id().equals(id))return v;return null;}
 public static Variant pick(String role,long seed){
  var pool=all().stream().filter(v->v.role().equals(role)).toList();if(pool.isEmpty())pool=all();
  return pool.get((int)Math.floorMod(seed,(long)pool.size()));
 }
 private AtlanteanLooks(){}
}
