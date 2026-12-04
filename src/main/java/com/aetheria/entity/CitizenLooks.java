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
 * A aparência de cada variante de morador da cidade (assets/aetheria/citizens.json, escrito por tools/generate_citizens.py): sua pele,
 * se é uma mulher (braços finos, voz e nome próprios), os acessórios 3D que usa com suas tonalidades, e o que
 * carrega. Lido do jar do mod, para que o servidor (equipamento, voz) e o cliente (modelo) concordem sobre a mesma tabela.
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
    /** Por id: o que um cidadão salvo guarda, para que uma tabela regenerada (variantes novas, ordem nova) nunca lhe dê a pele de outro. */
    public static Variant byId(String id){if(id==null||id.isEmpty())return null;for(var v:all())if(v.id().equals(id))return v;return null;}
    /** O ofício num id de morador (townsfolk_<trade>_...), ou null. */
    public static String trade(Variant v){if(v==null||!v.role().equals("townsfolk"))return null;var parts=v.id().split("_");return parts.length>1?parts[1]:null;}
    /** Uma variante para este papel (guardas: desta cidade), escolhida por `seed`. */
    public static Variant pick(String role,String city,long seed){
        var pool=all().stream().filter(v->v.role().equals(role)&&(v.city()==null||v.city().equals(city))).toList();
        if(pool.isEmpty())pool=all().stream().filter(v->v.role().equals(role)).toList();
        return pool.get((int)Math.floorMod(seed,(long)pool.size()));
    }
    private CitizenLooks(){}
}
