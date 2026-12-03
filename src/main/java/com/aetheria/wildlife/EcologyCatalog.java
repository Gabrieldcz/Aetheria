package com.aetheria.wildlife;

import com.google.gson.Gson;
import net.minecraft.util.Identifier;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Habitat, comportamento, sons e loot útil compartilham uma única definição entre servidor e cliente. */
public final class EcologyCatalog {
    public record Profile(String id,String ecology,String activity,String medium,boolean mundane,boolean fireImmune,
                          boolean amphibious,String food,String drop,String utility,String recipe,String ambientSound,
                          String hurtSound,String deathSound,String attackClip,int attackTicks,int windup,
                          int weight,int groupMin,int groupMax,boolean translucent,
                          double reach,double lunge,List<String> attacks) {
        /** The blows it has (tools/renascimento_attacks.py); never empty. */
        public List<String> blows(){return attacks==null||attacks.isEmpty()?List.of("bite"):attacks;}
        public boolean airBreather(){return ecology.equals("whale")||Set.of("orca","seal").contains(id);}
    }
    public record BiomePlan(String id,String family,List<String> species,String sharing_reason,String validation){
        public boolean underground(){return Set.of("lush","dripstone","deepdark").contains(family);}
        public boolean emptySky(){return family.equals("void");}
    }
    private record Manifest(int schema_version,List<Profile> profiles,List<BiomePlan> biomes){}
    private static final Manifest DATA=load();
    public static final Map<String,Profile> PROFILES=indexProfiles();
    public static final Map<String,BiomePlan> BIOMES=indexBiomes();
    private static Manifest load(){
        try(var stream=Objects.requireNonNull(EcologyCatalog.class.getResourceAsStream("/aetheria_ecology.json"));var reader=new InputStreamReader(stream,StandardCharsets.UTF_8)){
            var d=new Gson().fromJson(reader,Manifest.class);if(d.schema_version()!=1||d.profiles()==null||d.biomes()==null)throw new IllegalStateException("Invalid ecology schema");return d;
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    private static Map<String,Profile> indexProfiles(){
        var out=new LinkedHashMap<String,Profile>();
        for(var p:DATA.profiles()){
            if(out.putIfAbsent(p.id(),p)!=null||!Set.of("day","night","any").contains(p.activity())||!Set.of("land","water","lava","air").contains(p.medium())||p.groupMin()<1||p.groupMax()<p.groupMin()||p.groupMax()>5||p.weight()<1||p.windup()<4||p.windup()>40||p.attackTicks()<p.windup()||p.reach()<0||p.reach()>3||p.lunge()<0||p.lunge()>2)throw new IllegalStateException("Invalid ecology profile "+p.id());
        }
        return Collections.unmodifiableMap(out);
    }
    private static Map<String,BiomePlan> indexBiomes(){
        var out=new LinkedHashMap<String,BiomePlan>();
        for(var b:DATA.biomes()){
            if(Identifier.tryParse(b.id())==null||out.putIfAbsent(b.id(),b)!=null||new HashSet<>(b.species()).size()!=b.species().size()||b.species().size()<10)throw new IllegalStateException("Invalid habitat coverage "+b.id());
            for(String id:b.species())if(!PROFILES.containsKey(id))throw new IllegalStateException("Unregistered habitat species "+id+" in "+b.id());
        }
        return Collections.unmodifiableMap(out);
    }
    public static Profile profile(String id){return PROFILES.get(id);}
    /** Indexado por Identifier para que o caminho de spawn nunca monte uma string a cada consulta. */
    private static final Map<Identifier,BiomePlan> BY_ID=byIdentifier();
    private static Map<Identifier,BiomePlan> byIdentifier(){var out=new HashMap<Identifier,BiomePlan>();BIOMES.forEach((k,v)->out.put(Identifier.of(k),v));return Map.copyOf(out);}
    public static BiomePlan biome(Identifier id){return BY_ID.get(id);}
    public static boolean matches(String species,Identifier biome){var b=biome(biome);return b!=null&&b.species().contains(species);}
    public static boolean activity(Profile p,boolean night,boolean fixed,boolean underground){return p==null||p.activity().equals("any")||fixed||underground||p.activity().equals(night?"night":"day");}
    private EcologyCatalog(){}
}
