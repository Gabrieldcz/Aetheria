package com.aetheria.city;

import com.aetheria.Aetheria;
import com.aetheria.util.CitySiteRules;
import com.aetheria.util.CitySiteRules.Land;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;
import java.util.*;

/**
 * F11: where the four cities and the capital stand in a world made after this change. The spot of each one is chosen
 * once from the world generator (noise heights and biome source, so no chunk is loaded or generated), scored by
 * {@link CitySiteRules}, and kept in {@link CityWorldState#planned} so it never moves.
 *
 * <p>A world that already had cities when it was first opened with this version keeps the old fixed offsets
 * ({@link #legacy}): its towns, crypts and catacombs were laid around them.</p>
 */
public final class CitySiting {
    /** Version of the siting written into a world's city state. */
    public static final int VERSION=1;
    private enum Mode { UNKNOWN, LEGACY, PLANNED }
    private static volatile Mode mode=Mode.UNKNOWN;
    /** id -> absolute x, z of the town centre. */
    private static volatile Map<String,int[]> plan;
    private static volatile boolean unsaved;
    private static volatile MinecraftServer server;
    private static volatile boolean drawing;

    public static void init(){
        CityMapQa.init();
        ServerLifecycleEvents.SERVER_STARTING.register(s->{server=s;mode=Mode.UNKNOWN;plan=null;unsaved=false;drawing=false;});
        ServerLifecycleEvents.SERVER_STOPPED.register(s->{server=null;mode=Mode.UNKNOWN;plan=null;unsaved=false;});
        // The plan reads a few thousand columns of noise (seconds of work): it is drawn on its own thread once the
        // spawn is set, and the towns wait for it (pending()). Nothing waits for it on the server thread.
        ServerLifecycleEvents.SERVER_STARTED.register(CitySiting::draw);
        // Decided on the main thread as the overworld loads, before its spawn area is generated (worldgen asks reserved()).
        ServerWorldEvents.LOAD.register((s,w)->{if(w.getRegistryKey()==World.OVERWORLD)decide(w);});
        ServerTickEvents.END_SERVER_TICK.register(s->{if(unsaved)save(s.getOverworld());});
    }
    private static void decide(ServerWorld w){
        var st=CityWorldState.get(w);
        if(!st.planned.isEmpty()){var m=new LinkedHashMap<String,int[]>();st.planned.forEach((id,p)->m.put(id,new int[]{(int)(p>>32),(int)(long)p}));plan=m;mode=Mode.PLANNED;}
        else if(!st.cities.isEmpty()||st.storySpawnX!=null)mode=Mode.LEGACY;
        else mode=Mode.PLANNED; // a new world: the plan is drawn the first time anyone asks, once its spawn is set
        Aetheria.LOGGER.info("[CitySiting] mode={} planned={}",mode,st.planned.size());
    }
    /** True while a new world's plan is still being drawn: the towns wait, crypts keep clear of the land round spawn. */
    public static boolean pending(){return mode==Mode.PLANNED&&plan==null;}
    /** True when this world keeps the fixed pre-F11 offsets. */
    public static boolean legacy(){return mode!=Mode.PLANNED;}
    /** Absolute centre (x, z) chosen for a city or the capital, or null in a legacy world. */
    public static int[] centre(String id){
        if(mode!=Mode.PLANNED)return null;
        var p=plan;return p==null?null:p.get(id);
    }
    /**
     * Mixed into the seeds of the lots, houses and shops so two worlds made after F11 lay out their towns differently.
     * Zero in a legacy world: its towns keep the layout they were built with (plans are recomputed after a restart).
     */
    public static long salt(){
        var s=server;if(mode!=Mode.PLANNED||s==null)return 0;var w=s.getOverworld();
        return w==null?0:w.getSeed()*0x9E3779B97F4A7C15L;
    }
    /** Every planned centre (empty in a legacy world). */
    public static Map<String,int[]> all(){var p=plan;return mode!=Mode.PLANNED||p==null?Map.of():p;}

    private static void draw(MinecraftServer s){
        if(mode!=Mode.PLANNED||plan!=null||drawing)return;
        var w=s.getOverworld();if(w==null)return;drawing=true;
        var t=new Thread(()->{
            try{var p=compute(w);if(server==s)plan=p;unsaved=true;}
            catch(Throwable e){Aetheria.LOGGER.error("[CitySiting] plan failed; the towns keep the old offsets",e);if(server==s)mode=Mode.LEGACY;}
        },"Aetheria-CitySiting");
        t.setDaemon(true);t.setPriority(Thread.NORM_PRIORITY-1);t.start();
    }
    private static Map<String,int[]> compute(ServerWorld w){
        long t0=System.nanoTime();
        var spawn=w.getSpawnPos();int sea=w.getSeaLevel();
        var sampler=new Sampler(w);var placed=new LinkedHashMap<String,CitySiteRules.Site>();var out=new LinkedHashMap<String,int[]>();
        for(var spec:CitySiteRules.SPECS){
            // Its own band first, then steeper land (and a port inland), then every bearing over a wider band; the old
            // fixed offset only if even that finds no dry land (it can lie in the sea: seed 1 put Vidral on an island).
            CitySiteRules.Site best=pick(spec,w.getSeed(),spawn.getX(),spawn.getZ(),sea,sampler,placed,false,false);
            if(best==null)best=pick(spec,w.getSeed(),spawn.getX(),spawn.getZ(),sea,sampler,placed,true,false);
            if(best==null){best=pick(spec,w.getSeed(),spawn.getX(),spawn.getZ(),sea,sampler,placed,true,true);
                if(best!=null)Aetheria.LOGGER.info("[CitySiting] {} found only by the wide search",spec.id());}
            if(best==null){int[] l=CitySiteRules.legacy(spec.id());best=new CitySiteRules.Site(spec.id(),l[0],l[1],Double.NaN);
                Aetheria.LOGGER.warn("[CitySiting] {}: no dry site anywhere; the old offset is used",spec.id());}
            placed.put(spec.id(),best);out.put(spec.id(),new int[]{spawn.getX()+best.dx(),spawn.getZ()+best.dz()});
            Aetheria.LOGGER.info("[CitySiting] {} at relative=({}, {}) score={}",spec.id(),best.dx(),best.dz(),String.format(Locale.ROOT,"%.1f",best.score()));
        }
        Aetheria.LOGGER.info("[CitySiting] plan drawn columns={} ms={}",sampler.columns,(System.nanoTime()-t0)/1_000_000);
        return Collections.unmodifiableMap(out);
    }
    private static CitySiteRules.Site pick(CitySiteRules.Spec spec,long seed,int sx,int sz,int sea,Sampler sampler,Map<String,CitySiteRules.Site> placed,boolean relaxed,boolean wide){
        var footprint=CitySiteRules.footprint(spec);CitySiteRules.Site best=null;
        // Coarse look first: the centre and four corners of the town, scored by the same rules (a port's sea is only
        // looked for in the fine pass); the ten best go on to the full footprint.
        var coarse=new ArrayList<double[]>();
        for(int[] c:CitySiteRules.candidates(spec,seed,wide)){
            if(!CitySiteRules.clear(spec,c[0],c[1],placed))continue;
            int x=sx+c[0],z=sz+c[1];
            var centre=sampler.sample(x,z,0,0);
            if(centre.land()==Land.WATER||centre.height()<sea+1)continue;
            var few=new ArrayList<CitySiteRules.Sample>();few.add(centre);int q=(int)Math.round(spec.radius()*.64);
            for(int[] o:new int[][]{{q,q},{-q,q},{q,-q},{-q,-q}})few.add(sampler.sample(x+o[0],z+o[1],o[0],o[1]));
            double rough=CitySiteRules.score(spec,few,sea,(int)Math.round(Math.hypot(c[0],c[1])),true);
            if(Double.isNaN(rough))continue;
            if(!relaxed){int lo=Integer.MAX_VALUE,hi=Integer.MIN_VALUE;for(var p:few){lo=Math.min(lo,p.height());hi=Math.max(hi,p.height());}if(hi-lo>CitySiteRules.MAX_RELIEF)continue;}
            coarse.add(new double[]{rough,c[0],c[1]});
        }
        coarse.sort(Comparator.comparingDouble(a->-a[0]));
        for(var k:coarse.subList(0,Math.min(10,coarse.size()))){
            int[] c={(int)k[1],(int)k[2]};int x=sx+c[0],z=sz+c[1];
            var centre=sampler.sample(x,z,0,0);
            var samples=new ArrayList<CitySiteRules.Sample>(footprint.size());samples.add(centre);
            for(int[] o:footprint)if(o[0]!=0||o[1]!=0)samples.add(sampler.sample(x+o[0],z+o[1],o[0],o[1]));
            double score=CitySiteRules.score(spec,samples,sea,(int)Math.round(Math.hypot(c[0],c[1])),relaxed);
            if(!Double.isNaN(score)&&(best==null||score>best.score()))best=new CitySiteRules.Site(spec.id(),c[0],c[1],score);
        }
        return best;
    }
    private static void save(ServerWorld w){
        var p=plan;if(p==null)return;unsaved=false;
        var st=CityWorldState.get(w);if(!st.planned.isEmpty())return;
        p.forEach((id,c)->st.planned.put(id,((long)c[0]<<32)|(c[1]&0xFFFFFFFFL)));st.siting=VERSION;st.markDirty();
    }

    /** Heights and land of columns, read from the world generator. */
    static final class Sampler {
        final ServerWorld w;int columns;
        Sampler(ServerWorld w){this.w=w;}
        CitySiteRules.Sample sample(int x,int z,int dx,int dz){
            columns++;
            var gen=w.getChunkManager().getChunkGenerator();var noise=w.getChunkManager().getNoiseConfig();
            int ground=gen.getHeight(x,z,Heightmap.Type.OCEAN_FLOOR_WG,w,noise);
            var biome=gen.getBiomeSource().getBiome(x>>2,Math.max(ground,w.getSeaLevel())>>2,z>>2,noise.getMultiNoiseSampler());
            return new CitySiteRules.Sample(dx,dz,ground,land(biome,ground<w.getSeaLevel()));
        }
    }
    static Land land(RegistryEntry<Biome> b,boolean underSea){
        if(underSea||b.isIn(BiomeTags.IS_OCEAN)||b.isIn(BiomeTags.IS_RIVER))return Land.WATER;
        if(b.isIn(BiomeTags.IS_BEACH))return Land.BEACH;
        if(b.matchesKey(BiomeKeys.SWAMP)||b.matchesKey(BiomeKeys.MANGROVE_SWAMP))return Land.WET;
        if(b.matchesKey(BiomeKeys.MEADOW)||b.matchesKey(BiomeKeys.CHERRY_GROVE))return Land.PLAIN;
        if(b.matchesKey(BiomeKeys.JAGGED_PEAKS)||b.matchesKey(BiomeKeys.FROZEN_PEAKS)||b.matchesKey(BiomeKeys.STONY_PEAKS)||b.matchesKey(BiomeKeys.SNOWY_SLOPES)||b.matchesKey(BiomeKeys.GROVE))return Land.MOUNTAIN;
        if(b.isIn(BiomeTags.IS_HILL)||b.matchesKey(BiomeKeys.STONY_SHORE)||b.matchesKey(BiomeKeys.WINDSWEPT_SAVANNA))return Land.HILL;
        if(b.isIn(BiomeTags.IS_BADLANDS)||b.isIn(BiomeTags.IS_SAVANNA)||b.matchesKey(BiomeKeys.DESERT))return Land.DRY;
        if(b.value().getTemperature()<.15F)return Land.COLD;
        if(b.isIn(BiomeTags.IS_FOREST)||b.isIn(BiomeTags.IS_TAIGA)||b.isIn(BiomeTags.IS_JUNGLE))return Land.FOREST;
        if(b.matchesKey(BiomeKeys.PLAINS)||b.matchesKey(BiomeKeys.SUNFLOWER_PLAINS))return Land.PLAIN;
        return Land.OTHER;
    }
    private CitySiting(){}
}
