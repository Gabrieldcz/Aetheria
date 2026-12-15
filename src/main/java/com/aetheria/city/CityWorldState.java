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
    /** Id da cidade -> centro da entrada das suas catacumbas (CityCatacombs). */
    public final Map<String,Long> catacombs=new LinkedHashMap<>();
    /** Id da cidade -> versão das suas ruas calçadas (CityStreets.VERSION). */
    public final Map<String,Integer> streets=new LinkedHashMap<>();
    /** Id da cidade -> versão dos seus bairros de sobrados, torres e estandartes (CityQuarters.VERSION). */
    public final Map<String,Integer> quarters=new LinkedHashMap<>();
    /** Id da cidade -> versão dos seus distritos externos e da segunda muralha (CityOutskirts.VERSION). */
    public final Map<String,Integer> outskirts=new LinkedHashMap<>();
    /**
     * City id -> what players had built where its outer districts went, found before the first block was laid. Saved, because
     * a job cut short by a restart starts over, and would take the chests of its own new houses for a player's.
     */
    public final Map<String,long[]> outskirtsKept=new LinkedHashMap<>();
    /** "cidade/uuid do jogador" -> o que aquela cidade tem contra o jogador (crimes de CityStreetLife), mantido entre reinícios. */
    public final Map<String,CitizenSchedule.Ledger> ledgers=new HashMap<>();
    /** Id da cidade -> versão das plataformas das suas torres de vigia (CityDefense.VERSION). */
    public final Map<String,Integer> defense=new LinkedHashMap<>();
    /** "cidade/uuid do jogador" -> a gratidão da cidade aos seus defensores (vitórias em CityRaids, contratos de defesa). */
    public final Map<String,Integer> gratitude=new HashMap<>();
    /** Id da cidade -> versão dos seus ornamentos arquitetônicos e elementos interativos da praça (CityEmbellishment.VERSION). */
    public final Map<String,Integer> embellish=new LinkedHashMap<>();
    /** F11: city id -> planned centre (x in the high 32 bits, z in the low), drawn once for worlds made after it (CitySiting). */
    public final Map<String,Long> planned=new LinkedHashMap<>();
    /** F11: city id -> how far each stretch of its streets bows (CityLayout), drawn as the town is founded; absent: straight. */
    public final Map<String,int[]> bends=new LinkedHashMap<>();
    /** Version of the siting that drew {@link #planned} (0 for worlds sited before F11). */
    public int siting;
    public Integer storySpawnX,storySpawnZ;
    public boolean finalDefeated,endDefeated;
    public static CityWorldState get(ServerWorld w){return w.getPersistentStateManager().getOrCreate(TYPE,"aetheria_cities");}
    public void put(CityRegion r){cities.put(r.id(),r);markDirty();}
    /**
     * F11: writes this file alone, now, so a finished town is not built again after a crash. The whole manager's save
     * wrote every state of the world (raids, maps, every mod's data) on the tick the town completed: 6 to 34 ms in 194
     * of 196 measured saves, 117 and 159 ms in the other two. The file is the one the manager itself keeps,
     * {@code <dimension>/data/aetheria_cities.dat}.
     */
    public static void saveNow(ServerWorld w){
        var state=get(w);state.markDirty();
        var dir=net.minecraft.world.dimension.DimensionType.getSaveDirectory(w.getRegistryKey(),w.getServer().getSavePath(net.minecraft.util.WorldSavePath.ROOT)).resolve("data");
        try{java.nio.file.Files.createDirectories(dir);}catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}
        state.save(dir.resolve("aetheria_cities.dat").toFile(),w.getRegistryManager());
    }
    @Override public NbtCompound writeNbt(NbtCompound n,RegistryWrapper.WrapperLookup lookup){
        n.putBoolean("finalDefeated",finalDefeated);n.putBoolean("endDefeated",endDefeated);n.put("cities",regions(cities));n.put("seals",regions(seals));
        var g=new NbtCompound();guardians.forEach(g::putUuid);n.put("guardians",g);
        if(storySpawnX!=null){n.putInt("storySpawnX",storySpawnX);n.putInt("storySpawnZ",storySpawnZ);}
        var c=new NbtCompound();cleanup.forEach(c::putLongArray);n.put("cleanup",c);
        var k=new NbtCompound();catacombs.forEach(k::putLong);n.put("catacombs",k);
        var st=new NbtCompound();streets.forEach(st::putInt);n.put("streets",st);
        var q=new NbtCompound();quarters.forEach(q::putInt);n.put("quarters",q);
        var o=new NbtCompound();outskirts.forEach(o::putInt);n.put("outskirts",o);
        var ok=new NbtCompound();outskirtsKept.forEach(ok::putLongArray);n.put("outskirtsKept",ok);
        var lg=new NbtCompound();ledgers.forEach((key,v)->lg.putLongArray(key,v.save()));n.put("ledgers",lg);
        var df=new NbtCompound();defense.forEach(df::putInt);n.put("defense",df);
        var gr=new NbtCompound();gratitude.forEach(gr::putInt);n.put("gratitude",gr);
        var em=new NbtCompound();embellish.forEach(em::putInt);n.put("embellish",em);
        if(!planned.isEmpty()){var pl=new NbtCompound();planned.forEach(pl::putLong);n.put("planned",pl);n.putInt("siting",siting);}
        if(!bends.isEmpty()){var bn=new NbtCompound();bends.forEach(bn::putIntArray);n.put("bends",bn);}
        return n;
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
        var ok=n.getCompound("outskirtsKept");for(var id:ok.getKeys())s.outskirtsKept.put(id,ok.getLongArray(id));
        var lg=n.getCompound("ledgers");for(var id:lg.getKeys())s.ledgers.put(id,CitizenSchedule.Ledger.load(lg.getLongArray(id)));
        var df=n.getCompound("defense");for(var id:df.getKeys())s.defense.put(id,df.getInt(id));
        var gr=n.getCompound("gratitude");for(var id:gr.getKeys())s.gratitude.put(id,gr.getInt(id));
        var em=n.getCompound("embellish");for(var id:em.getKeys())s.embellish.put(id,em.getInt(id));
        var pl=n.getCompound("planned");for(var id:pl.getKeys())s.planned.put(id,pl.getLong(id));s.siting=n.getInt("siting");
        var bn=n.getCompound("bends");for(var id:bn.getKeys())s.bends.put(id,bn.getIntArray(id));
        return s;
    }
    private static NbtList regions(Map<String,CityRegion> regions){
        var list=new NbtList();for(var r:regions.values()){var e=new NbtCompound();e.putString("id",r.id());e.putString("name",r.name());e.putString("subtitle",r.subtitle());e.putInt("x",r.x());e.putInt("y",r.y());e.putInt("z",r.z());e.putInt("radius",r.radius());e.putBoolean("built",r.built());list.add(e);}return list;
    }
    private static void readRegions(NbtCompound n,String key,Map<String,CityRegion> target){
        var l=n.getList(key,NbtElement.COMPOUND_TYPE);for(int i=0;i<l.size();i++){var e=l.getCompound(i);var r=new CityRegion(e.getString("id"),e.getString("name"),e.getString("subtitle"),e.getInt("x"),e.getInt("y"),e.getInt("z"),e.getInt("radius"),e.getBoolean("built"));target.put(r.id(),r);}
    }
}
