package com.aetheria.entity;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The look of every city folk variant (assets/aetheria/citizens.json, written by tools/generate_citizens.py): its skin,
 * whether it is a woman (slim arms, her own voice and name), the 3D accessories it wears with their tints, and what it
 * carries. Read from the mod jar, so the server (equipment, voice) and the client (model) agree on the same table.
 */
public final class CitizenLooks {
    public record Variant(int index,String id,String role,String city,boolean female,boolean slim,List<String> accessories,Map<String,Integer> tint,String main,String off){}
    private static List<Variant> variants;
    private static JsonObject json;

    public static synchronized JsonObject json(){
        if(json==null)try(var in=CitizenLooks.class.getResourceAsStream("/assets/aetheria/citizens.json")){
            json=JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();
        }catch(Exception e){throw new IllegalStateException("citizens.json",e);}
        return json;
    }
    public static synchronized List<Variant> all(){
        if(variants==null){
            var list=new ArrayList<Variant>();
            for(var el:json().getAsJsonArray("variants")){
                var v=el.getAsJsonObject();var acc=new ArrayList<String>();for(var a:v.getAsJsonArray("accessories"))acc.add(a.getAsString());
                var tint=new HashMap<String,Integer>();for(var t:v.getAsJsonObject("tint").entrySet())tint.put(t.getKey(),Integer.parseInt(t.getValue().getAsString(),16));
                list.add(new Variant(list.size(),v.get("id").getAsString(),v.get("role").getAsString(),v.get("city").isJsonNull()?null:v.get("city").getAsString(),
                    v.get("female").getAsBoolean(),v.get("slim").getAsBoolean(),List.copyOf(acc),Map.copyOf(tint),
                    v.get("main").isJsonNull()?null:v.get("main").getAsString(),v.has("off")&&!v.get("off").isJsonNull()?v.get("off").getAsString():null));
            }
            variants=List.copyOf(list);
        }
        return variants;
    }
    public static Variant get(int index){var all=all();return index<0||index>=all.size()?null:all.get(index);}
    /** By id: what a saved citizen keeps, so a regenerated table (new variants, new order) never hands it someone else's skin. */
    public static Variant byId(String id){if(id==null||id.isEmpty())return null;for(var v:all())if(v.id().equals(id))return v;return null;}
    /** The trade in a townsfolk id (townsfolk_<trade>_...), or null. */
    public static String trade(Variant v){if(v==null||!v.role().equals("townsfolk"))return null;var parts=v.id().split("_");return parts.length>1?parts[1]:null;}
    /** A variant for this role (guards: of this city), chosen by `seed`. */
    public static Variant pick(String role,String city,long seed){
        var pool=all().stream().filter(v->v.role().equals(role)&&(v.city()==null||v.city().equals(city))).toList();
        if(pool.isEmpty())pool=all().stream().filter(v->v.role().equals(role)).toList();
        return pool.get((int)Math.floorMod(seed,(long)pool.size()));
    }
    private CitizenLooks(){}
}
