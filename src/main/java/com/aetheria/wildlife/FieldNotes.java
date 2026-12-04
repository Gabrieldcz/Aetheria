package com.aetheria.wildlife;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;

/** Observações imutáveis e que sobrevivem à morte, e cooldowns de amostragem. A idade do mundo não pode ser zerada com /time. */
public record FieldNotes(Set<String> discovered,Set<String> defeated,Map<String,Long> sampled,int rewards){
    public static final Codec<FieldNotes> CODEC=RecordCodecBuilder.create(i->i.group(
        Codec.INT.optionalFieldOf("schema_version",0).forGetter(v->1),
        Codec.STRING.listOf().optionalFieldOf("discovered",List.of()).forGetter(v->List.copyOf(v.discovered())),
        Codec.STRING.listOf().optionalFieldOf("defeated",List.of()).forGetter(v->List.copyOf(v.defeated())),
        Codec.unboundedMap(Codec.STRING,Codec.LONG).optionalFieldOf("sampled",Map.of()).forGetter(FieldNotes::sampled),
        Codec.INT.optionalFieldOf("rewards",0).forGetter(FieldNotes::rewards)
    ).apply(i,(version,seen,killed,samples,rewards)->new FieldNotes(new HashSet<>(seen),new HashSet<>(killed),samples,rewards)));
    public FieldNotes{discovered=Set.copyOf(discovered);defeated=Set.copyOf(defeated);sampled=Map.copyOf(sampled);rewards=Math.max(0,rewards);}
    public static FieldNotes empty(){return new FieldNotes(Set.of(),Set.of(),Map.of(),0);}
    public FieldNotes observe(String id,boolean victory){var seen=new HashSet<>(discovered);seen.add(id);var wins=new HashSet<>(defeated);if(victory)wins.add(id);return new FieldNotes(seen,wins,sampled,rewards);}
    public boolean canSample(String species,long now){return now>=0&&(!sampled.containsKey(species)||now>=sampled.get(species)&&now-sampled.get(species)>=24000);}
    public FieldNotes sample(String species,long now){var map=new HashMap<>(sampled);map.put(species,now);return new FieldNotes(discovered,defeated,map,rewards);}
    public FieldNotes reward(int tier){return new FieldNotes(discovered,defeated,sampled,Math.max(tier,rewards));}
}
