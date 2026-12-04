package com.aetheria.city;
import net.minecraft.nbt.*;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.PersistentState;
import java.util.*;
public final class CityWorldState extends PersistentState {
    private static final Type<CityWorldState> TYPE=new Type<>(CityWorldState::new,CityWorldState::read,null);
    public final Map<String,long[]> cleanup=new LinkedHashMap<>();
    public final Map<String,CityRegion> cities=new LinkedHashMap<>();
    public final Map<String,CityRegion> seals=new LinkedHashMap<>();
    public final Map<String,UUID> guardians=new LinkedHashMap<>();
    /** City id -> centre of its catacombs' entrance (CityCatacombs). */
    public final Map<String,Long> catacombs=new LinkedHashMap<>();
    /** City id -> version of its paved streets (CityStreets.VERSION). */
    public final Map<String,Integer> streets=new LinkedHashMap<>();
    /** City id -> version of its town-house quarters, towers and banners (CityQuarters.VERSION). */
    public final Map<String,Integer> quarters=new LinkedHashMap<>();
    /** City id -> version of its outer districts and second wall (CityOutskirts.VERSION). */
    public final Map<String,Integer> outskirts=new LinkedHashMap<>();
    /** "city/player uuid" -> what that city holds against the player (CityStreetLife crimes), kept across restarts. */
    public final Map<String,CitizenSchedule.Ledger> ledgers=new HashMap<>();
    /** City id -> version of its watch-tower platforms (CityDefense.VERSION). */
    public final Map<String,Integer> defense=new LinkedHashMap<>();
    /** "city/player uuid" -> the city's gratitude for its defenders (CityRaids victories, defence contracts). */
    public final Map<String,Integer> gratitude=new HashMap<>();
    /** City id -> version of its architectural embellishments and interactive plaza fixtures (CityEmbellishment.VERSION). */
    public final Map<String,Integer> embellish=new LinkedHashMap<>();
    public Integer storySpawnX,storySpawnZ;
    public boolean finalDefeated,endDefeated;
    public static CityWorldState get(ServerWorld w){return w.getPersistentStateManager().getOrCreate(TYPE,"aetheria_cities");}
    public void put(CityRegion r){cities.put(r.id(),r);markDirty();}
    @Override public NbtCompound writeNbt(NbtCompound n,RegistryWrapper.WrapperLookup lookup){
        n.putBoolean("finalDefeated",finalDefeated);n.putBoolean("endDefeated",endDefeated);n.put("cities",regions(cities));n.put("seals",regions(seals));
        var g=new NbtCompound();guardians.forEach(g::putUuid);n.put("guardians",g);
        if(storySpawnX!=null){n.putInt("storySpawnX",storySpawnX);n.putInt("storySpawnZ",storySpawnZ);}
        var c=new NbtCompound();cleanup.forEach(c::putLongArray);n.put("cleanup",c);
        var k=new NbtCompound();catacombs.forEach(k::putLong);n.put("catacombs",k);
        var st=new NbtCompound();streets.forEach(st::putInt);n.put("streets",st);
        var q=new NbtCompound();quarters.forEach(q::putInt);n.put("quarters",q);
        var o=new NbtCompound();outskirts.forEach(o::putInt);n.put("outskirts",o);
        var lg=new NbtCompound();ledgers.forEach((key,v)->lg.putLongArray(key,v.save()));n.put("ledgers",lg);
        var df=new NbtCompound();defense.forEach(df::putInt);n.put("defense",df);
        var gr=new NbtCompound();gratitude.forEach(gr::putInt);n.put("gratitude",gr);
        var em=new NbtCompound();embellish.forEach(em::putInt);n.put("embellish",em);return n;
    }
    private static CityWorldState read(NbtCompound n,RegistryWrapper.WrapperLookup lookup){
        var s=new CityWorldState();s.finalDefeated=n.getBoolean("finalDefeated");s.endDefeated=n.getBoolean("endDefeated");readRegions(n,"cities",s.cities);readRegions(n,"seals",s.seals);
        if(n.contains("storySpawnX")){s.storySpawnX=n.getInt("storySpawnX");s.storySpawnZ=n.getInt("storySpawnZ");}
        var g=n.getCompound("guardians");for(var id:g.getKeys())if(g.containsUuid(id))s.guardians.put(id,g.getUuid(id));
        var c=n.getCompound("cleanup");for(var id:c.getKeys())s.cleanup.put(id,c.getLongArray(id));
        var k=n.getCompound("catacombs");for(var id:k.getKeys())s.catacombs.put(id,k.getLong(id));
        var st=n.getCompound("streets");for(var id:st.getKeys())s.streets.put(id,st.getInt(id));
        var q=n.getCompound("quarters");for(var id:q.getKeys())s.quarters.put(id,q.getInt(id));
        var o=n.getCompound("outskirts");for(var id:o.getKeys())s.outskirts.put(id,o.getInt(id));
        var lg=n.getCompound("ledgers");for(var id:lg.getKeys())s.ledgers.put(id,CitizenSchedule.Ledger.load(lg.getLongArray(id)));
        var df=n.getCompound("defense");for(var id:df.getKeys())s.defense.put(id,df.getInt(id));
        var gr=n.getCompound("gratitude");for(var id:gr.getKeys())s.gratitude.put(id,gr.getInt(id));
        var em=n.getCompound("embellish");for(var id:em.getKeys())s.embellish.put(id,em.getInt(id));return s;
    }
    private static NbtList regions(Map<String,CityRegion> regions){
        var list=new NbtList();for(var r:regions.values()){var e=new NbtCompound();e.putString("id",r.id());e.putString("name",r.name());e.putString("subtitle",r.subtitle());e.putInt("x",r.x());e.putInt("y",r.y());e.putInt("z",r.z());e.putInt("radius",r.radius());e.putBoolean("built",r.built());list.add(e);}return list;
    }
    private static void readRegions(NbtCompound n,String key,Map<String,CityRegion> target){
        var l=n.getList(key,NbtElement.COMPOUND_TYPE);for(int i=0;i<l.size();i++){var e=l.getCompound(i);var r=new CityRegion(e.getString("id"),e.getString("name"),e.getString("subtitle"),e.getInt("x"),e.getInt("y"),e.getInt("z"),e.getInt("radius"),e.getBoolean("built"));target.put(r.id(),r);}
    }
}
