package com.aetheria.city;

import com.aetheria.Aetheria;
import com.aetheria.util.RoadRules;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtLongArray;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.PersistentState;

/**
 * F12: roads between the five cities (RoadRules draws them). Paved a little at a time and only where the world is
 * already loaded: a chunk the road crosses is done once its columns are, and remembered, so a world from before gets
 * its roads too as the player travels, and nothing is ever generated just for a road. Beaten earth in the middle and
 * coarse earth at the verges, gravel over sand, snow and rock, planks over water. The road stops at the city's gate;
 * near a city whose outer districts are not built yet it waits for them.
 */
public final class CityRoads {
    static final List<String> CITIES=List.of(CapitalCity.ID,"limiar","vidral","forjaluto","mare_vela");
    /** Where the road waits near a city still without its outer districts (those reshape the ground out to here). */
    static final int WAIT=150;
    private static final int FLAGS=Block.NOTIFY_LISTENERS|Block.FORCE_STATE;

    private static Map<Long,Integer> columns;private static Map<Long,LongArrayList> byChunk;private static LongArrayList pending;
    private static List<CityRegion> towns;private static final List<List<RoadRules.P>> ROUTES=new ArrayList<>();private static final List<String> NAMES=new ArrayList<>();private static int paved,bridged,posts,camps,marks;private static long paveNs;
    /** The milestones, by packed column: what the sign says (the city's region and the metres along the road) and where it faces. */
    private record Milestone(CityRegion to,int metres,int rotation){}
    private static final Map<Long,Milestone> MILESTONES=new HashMap<>();

    public static void init(){
        ServerLifecycleEvents.SERVER_STOPPED.register(s->reset());
        ServerTickEvents.END_SERVER_TICK.register(CityRoads::tick);
        // Touching a milestone's back: the rumor written there goes into the diary, as if someone had told it.
        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player,world,hand,hit)->{
            if(hand!=net.minecraft.util.Hand.MAIN_HAND||!(player instanceof net.minecraft.server.network.ServerPlayerEntity p))return net.minecraft.util.ActionResult.PASS;
            String id=signRumor(world.getBlockEntity(hit.getBlockPos()));
            if(id==null)return net.minecraft.util.ActionResult.PASS;
            com.aetheria.journey.TravelerDiary.heard(p,id,"sign",hit.getBlockPos());
            Aetheria.LOGGER.info("[Roads] sign rumor read id={} at {} by {}",id,hit.getBlockPos().toShortString(),p.getName().getString());
            return net.minecraft.util.ActionResult.SUCCESS;
        });
        // Isolated QA only: /aetheria roadmark <x> <z> <rotation> builds a milestone on the ground there, as a road would.
        if(Boolean.getBoolean("aetheria.isolatedQa"))net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d,reg,env)->d.register(
            net.minecraft.server.command.CommandManager.literal("aetheria").requires(s->s.hasPermissionLevel(2)).then(net.minecraft.server.command.CommandManager.literal("roadmark")
                .then(net.minecraft.server.command.CommandManager.argument("x",com.mojang.brigadier.arguments.IntegerArgumentType.integer())
                .then(net.minecraft.server.command.CommandManager.argument("z",com.mojang.brigadier.arguments.IntegerArgumentType.integer())
                .then(net.minecraft.server.command.CommandManager.argument("rotation",com.mojang.brigadier.arguments.IntegerArgumentType.integer(0,15)).executes(c->{
                    var w=c.getSource().getServer().getOverworld();
                    int x=com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"x"),z=com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"z");
                    var to=CityWorldState.get(w).cities.values().stream().findFirst().orElse(null);
                    if(to==null){Aetheria.LOGGER.error("[Roads] roadmark: no city");return 0;}
                    int y=w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,x,z)-1;
                    milestone(w,new BlockPos(x,y,z),new Milestone(to,120,com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"rotation")));
                    return 1;})))))));
    }
    /** The rumor on a milestone's back, read from its words (the keys written by {@link #milestone}); null for any other sign. */
    static String signRumor(net.minecraft.block.entity.BlockEntity be){
        if(!(be instanceof net.minecraft.block.entity.SignBlockEntity sign))return null;
        var back=sign.getBackText();
        if(!(back.getMessage(3,false).getContent() instanceof net.minecraft.text.TranslatableTextContent touch)||!touch.getKey().equals("sign.aetheria.road.touch"))return null;
        if(!(back.getMessage(1,false).getContent() instanceof net.minecraft.text.TranslatableTextContent line))return null;
        String key=line.getKey();
        if(!key.startsWith("sign.aetheria.rumor.")||!key.endsWith(".1"))return null;
        String id=key.substring(20,key.length()-2);
        return RoadRules.SIGN_RUMORS.contains(id)?id:null;
    }
    private static void reset(){ROUTES.clear();NAMES.clear();MILESTONES.clear();columns=null;byChunk=null;pending=null;towns=null;paved=bridged=posts=camps=marks=0;}

    private static void tick(MinecraftServer s){
        if(s.getTicks()%10!=3)return;
        var w=s.getOverworld();
        if(CityGenerator.jobRunning(w)||CapitalCity.busy()||CityOutskirts.busy())return;
        if(columns==null&&!plan(w))return;
        if(pending.isEmpty())return;
        long t0=System.nanoTime();var state=RoadState.get(w);int chunks=0,before=paved;paveNs=0;
        for(int i=0;i<pending.size()&&chunks<3;i++){
            long c=pending.getLong(i);
            // Only a chunk already whole: isChunkLoaded also says yes to one still being generated, and the first block read
            // there then held the server until it was done (160 to 1040 ms ticks in the first QA).
            if(w.getChunkManager().getWorldChunk(RoadRules.x(c),RoadRules.z(c))==null)continue;
            chunks++;long tp=System.nanoTime();boolean finished=paveChunk(w,c);paveNs+=System.nanoTime()-tp;
            if(finished){state.done.add(c);state.markDirty();pending.removeLong(i);i--;
                if(state.done.size()%25==0||pending.isEmpty())Aetheria.LOGGER.info("[Roads] chunks done={} pending={} paved={} bridged={} posts={}",state.done.size(),pending.size(),paved,bridged,posts);}
        }
        if(chunks>0)CityTerrain.slow("roads chunks="+chunks+" paved="+(paved-before)+" paveMs="+paveNs/1_000_000,t0);
    }

    /** Draws the network once every city stands; false until then. */
    private static boolean plan(ServerWorld w){
        var state=CityWorldState.get(w);var found=new ArrayList<CityRegion>();
        for(var id:CITIES){var r=state.cities.get(id);if(r==null||!r.built())return false;found.add(r);}
        towns=found;columns=new HashMap<>();byChunk=new HashMap<>();
        var points=found.stream().map(r->new RoadRules.P(r.x(),r.z())).toList();
        for(var l:RoadRules.links(points)){
            var a=found.get(l[0]);var b=found.get(l[1]);
            var bends=RoadRules.route(points.get(l[0]),gate(a),points.get(l[1]),gate(b),RoadRules.pairSeed(a.id(),b.id()));
            ROUTES.add(bends);NAMES.add(a.id()+"-"+b.id());
            var cols=RoadRules.columns(bends);cols.forEach((k,v)->columns.merge(k,v,Math::max));
            for(var p:RoadRules.posts(bends))columns.putIfAbsent(RoadRules.pack(p.x(),p.z()),RoadRules.POST);
            for(var p:RoadRules.camps(bends))columns.putIfAbsent(RoadRules.pack(p.x(),p.z()),RoadRules.CAMP);
            // The first and last post: a milestone naming the city at the other end (a lamp post where they would meet).
            for(var m:RoadRules.marks(bends)){long k=RoadRules.pack(m.at().x(),m.at().z());
                if(columns.get(k)!=null&&columns.get(k)==RoadRules.POST){columns.put(k,RoadRules.MARK);MILESTONES.put(k,new Milestone(m.toEnd()?b:a,m.metres(),m.rotation()));}}
            Aetheria.LOGGER.info("[Roads] camps {}-{}: {}",a.id(),b.id(),RoadRules.camps(bends).stream().map(p->p.x()+" "+p.z()).toList());
            var mid=bends.get(bends.size()/2);
            Aetheria.LOGGER.info("[Roads] road {}-{} from {} {} to {} {} mid {} {} columns={}",a.id(),b.id(),bends.get(0).x(),bends.get(0).z(),
                bends.get(bends.size()-1).x(),bends.get(bends.size()-1).z(),mid.x(),mid.z(),cols.size());
        }
        for(long k:columns.keySet())byChunk.computeIfAbsent(RoadRules.chunk(k),c->new LongArrayList()).add(k);
        var done=RoadState.get(w).done;pending=new LongArrayList();
        for(long c:byChunk.keySet())if(!done.contains(c))pending.add(c);
        Aetheria.LOGGER.info("[Roads] network columns={} chunks={} done={} pending={}",columns.size(),byChunk.size(),done.size(),pending.size());
        return true;
    }
    /** The roads' bends, gate to gate (empty until every city stands); and which two cities each one joins. */
    public static List<List<RoadRules.P>> routes(){return ROUTES;}
    public static String name(int road){return NAMES.get(road);}
    /** True inside a city's own ground, where nothing of the road is laid. */
    static boolean inTown(ServerWorld w,int x,int z){return towns!=null&&zone(CityWorldState.get(w),x,z)==1;}
    /** How far from its centre a city's road starts: the capital's gatehouses, or the outer wall's gates. */
    private static int gate(CityRegion r){return r.id().equals(CapitalCity.ID)?CapitalCity.R+1:CityOutskirts.E+1;}

    /** Paves what it can of one chunk; true once nothing is left waiting there. */
    private static boolean paveChunk(ServerWorld w,long chunk){
        boolean waiting=false;var state=CityWorldState.get(w);
        for(long k:byChunk.get(chunk)){
            int x=RoadRules.x(k),z=RoadRules.z(k),zone=zone(state,x,z);
            if(zone==1)continue;if(zone==2){waiting=true;continue;}
            int kind=columns.get(k);
            if(kind==RoadRules.CAMP){if(!campReady(w,x,z)){waiting=true;continue;}
                long at=camp(w,x,z);if(at!=Long.MIN_VALUE){RoadState.get(w).camps.add(at);RoadState.get(w).markDirty();}continue;}
            pave(w,x,z,kind);
        }
        return !waiting;
    }
    /** 0 open country, 1 inside a city (never paved), 2 near a city whose outer districts are still to come. */
    private static int zone(CityWorldState state,int x,int z){
        for(var r:towns){
            int d=Math.max(Math.abs(x-r.x()),Math.abs(z-r.z()));
            if(r.id().equals(CapitalCity.ID)){if(d<=CapitalCity.R+1)return 1;continue;}
            if(state.outskirts.containsKey(r.id())){if(d<=CityOutskirts.E+1)return 1;}
            else if(d<WAIT)return 2;
        }
        return 0;
    }

    private static void pave(ServerWorld w,int x,int z,int kind){
        int top=w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,x,z);var at=new BlockPos(x,top-1,z);var ground=w.getBlockState(at);
        // A lily pad is too thin to count for MOTION_BLOCKING, so the water under it is what the height map finds: it goes
        // with the bridge, or it would sit on the planks (seed 24102026, Vidral).
        if(ground.isOf(Blocks.WATER)){if(kind==RoadRules.POST||kind==RoadRules.MARK)return;w.setBlockState(at,Blocks.SPRUCE_PLANKS.getDefaultState(),FLAGS);
            if(w.getBlockState(at.up()).isOf(Blocks.LILY_PAD))w.setBlockState(at.up(),Blocks.AIR.getDefaultState(),FLAGS);bridged++;return;}
        boolean earth=ground.isIn(BlockTags.DIRT)&&!ground.isOf(Blocks.MOSS_BLOCK),loose=ground.isIn(BlockTags.SAND)||ground.isOf(Blocks.SNOW_BLOCK)
            ||ground.isIn(BlockTags.BASE_STONE_OVERWORLD)||ground.isIn(BlockTags.TERRACOTTA)||ground.isOf(Blocks.SANDSTONE)||ground.isOf(Blocks.RED_SANDSTONE)||ground.isOf(Blocks.CALCITE);
        if(!earth&&!loose)return;
        if(!clearAbove(w,at))return;
        if(kind==RoadRules.POST){post(w,at);return;}
        if(kind==RoadRules.MARK){milestone(w,at,MILESTONES.get(RoadRules.pack(x,z)));return;}
        BlockState road;
        if(kind==RoadRules.MIDDLE)road=earth?Blocks.DIRT_PATH.getDefaultState():Blocks.GRAVEL.getDefaultState();
        else if(earth&&Math.floorMod(x*31+z*17,4)!=0)road=Blocks.COARSE_DIRT.getDefaultState();
        else return;
        w.setBlockState(at,road,FLAGS);paved++;
    }
    /** The city nearest a spot (whose townsfolk camp there). */
    static String nearestTown(BlockPos at){
        String best=CapitalCity.ID;double d=Double.MAX_VALUE;
        if(towns!=null)for(var r:towns){double e=at.getSquaredDistance(r.x(),at.getY(),r.z());if(e<d){d=e;best=r.id();}}
        return best;
    }
    /** The camps laid so far (centre on the ground: the campfire stands one above). */
    static List<BlockPos> camps(ServerWorld w){
        var out=new ArrayList<BlockPos>();
        for(long k:RoadState.get(w).camps){int x=RoadRules.x(k),z=RoadRules.z(k);
            if(w.getChunkManager().getWorldChunk(x>>4,z>>4)!=null)out.add(new BlockPos(x,w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,x,z)-2,z));} // the campfire is the top block
        return out;
    }
    /** Every chunk the camp may touch is whole (setting a block in one that is not would hold the server). */
    private static boolean campReady(ServerWorld w,int x,int z){
        for(int cx=(x-5)>>4;cx<=(x+5)>>4;cx++)for(int cz=(z-5)>>4;cz<=(z+7)>>4;cz++)if(w.getChunkManager().getWorldChunk(cx,cz)==null)return false;
        return true;
    }
    /** How uneven the camp's ground is at (x,z), or -1 where it cannot stand (water, a tree, a wall, a cliff). */
    private static int unevenness(ServerWorld w,int x,int z){
        int lo=Integer.MAX_VALUE,hi=Integer.MIN_VALUE;
        for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=4;dz++){
            int gx=x+dx,gz=z+dz,g=w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,gx,gz)-1;
            var s=w.getBlockState(new BlockPos(gx,g,gz));
            if(!s.isIn(BlockTags.DIRT)&&!s.isIn(BlockTags.SAND)&&!s.isOf(Blocks.SNOW_BLOCK)&&!s.isIn(BlockTags.BASE_STONE_OVERWORLD)&&!s.isOf(Blocks.DIRT_PATH)&&!s.isOf(Blocks.GRAVEL))return -1;
            var head=w.getBlockState(new BlockPos(gx,g+1,gz));if(!head.isAir()&&!plant(head))return -1;
            lo=Math.min(lo,g);hi=Math.max(hi,g);
        }
        return hi-lo>2?-1:hi-lo;
    }
    /**
     * A wayside camp on the levellest ground within three blocks of its spot: a campfire, a log to sit on either side,
     * a barrel and a small A-frame tent of white wool behind. Ground up to two blocks low is filled, up to two high cut.
     */
    /** Returns where it was laid (packed), or Long.MIN_VALUE when there was nowhere. */
    private static long camp(ServerWorld w,int x0,int z0){
        int bx=0,bz=0,best=-1;
        for(int dx=-3;dx<=3;dx+=3)for(int dz=-3;dz<=3;dz+=3){int u=unevenness(w,x0+dx,z0+dz);if(u>=0&&(best<0||u<best)){best=u;bx=dx;bz=dz;}}
        if(best<0){Aetheria.LOGGER.info("[Roads] no camp at {} {}: no level ground",x0,z0);return Long.MIN_VALUE;}
        int x=x0+bx,z=z0+bz,y=w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,x,z)-1;
        for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=4;dz++){
            int gx=x+dx,gz=z+dz,g=w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,gx,gz)-1;
            for(int h=g+1;h<=y;h++)w.setBlockState(new BlockPos(gx,h,gz),Blocks.COARSE_DIRT.getDefaultState(),FLAGS);
            for(int h=y+1;h<=g;h++)w.setBlockState(new BlockPos(gx,h,gz),Blocks.AIR.getDefaultState(),FLAGS);
            for(int h=1;h<=3;h++){var p=new BlockPos(gx,y+h,gz);if(plant(w.getBlockState(p)))w.setBlockState(p,Blocks.AIR.getDefaultState(),FLAGS);}
        }
        var log=Blocks.STRIPPED_SPRUCE_LOG.getDefaultState().with(net.minecraft.block.PillarBlock.AXIS,net.minecraft.util.math.Direction.Axis.Z);
        w.setBlockState(new BlockPos(x,y+1,z),Blocks.CAMPFIRE.getDefaultState(),Block.NOTIFY_ALL);
        w.setBlockState(new BlockPos(x-2,y+1,z),log,FLAGS);w.setBlockState(new BlockPos(x+2,y+1,z),log,FLAGS);
        w.setBlockState(new BlockPos(x+2,y+1,z+2),Blocks.BARREL.getDefaultState().with(net.minecraft.block.BarrelBlock.FACING,net.minecraft.util.math.Direction.UP),FLAGS);
        var wool=Blocks.WHITE_WOOL.getDefaultState();
        for(int dz=3;dz<=4;dz++){w.setBlockState(new BlockPos(x-1,y+1,z+dz),wool,FLAGS);w.setBlockState(new BlockPos(x+1,y+1,z+dz),wool,FLAGS);w.setBlockState(new BlockPos(x,y+2,z+dz),wool,FLAGS);}
        camps++;Aetheria.LOGGER.info("[Roads] camp at {} {} {}",x,y+1,z);
        return RoadRules.pack(x,z);
    }
    /** A spruce post with a lantern, two blocks high: the road can be followed by night and under the trees. */
    private static void post(ServerWorld w,BlockPos ground){
        for(int dy=1;dy<=3;dy++)if(!w.getBlockState(ground.up(dy)).isAir())return;
        w.setBlockState(ground.up(),Blocks.SPRUCE_FENCE.getDefaultState(),FLAGS);
        w.setBlockState(ground.up(2),Blocks.SPRUCE_FENCE.getDefaultState(),FLAGS);
        w.setBlockState(ground.up(3),Blocks.LANTERN.getDefaultState(),Block.NOTIFY_ALL);posts++;
    }
    /**
     * A milestone by the gate: a carved stone with a waxed spruce sign on it, facing the road, naming the city at the
     * other end and how far along the road it is (F9 leftover). The words are translation keys, read in each player's
     * language.
     */
    private static void milestone(ServerWorld w,BlockPos ground,Milestone m){
        if(m==null){post(w,ground);return;}
        for(int dy=1;dy<=2;dy++)if(!w.getBlockState(ground.up(dy)).isAir())return;
        w.setBlockState(ground.up(),Blocks.CHISELED_STONE_BRICKS.getDefaultState(),FLAGS);
        var at=ground.up(2);
        w.setBlockState(at,Blocks.SPRUCE_SIGN.getDefaultState().with(net.minecraft.block.SignBlock.ROTATION,m.rotation()),Block.NOTIFY_ALL);
        if(w.getBlockEntity(at) instanceof net.minecraft.block.entity.SignBlockEntity sign){
            var text=new net.minecraft.block.entity.SignText()
                .withMessage(1,net.minecraft.text.Text.translatable("sign.aetheria.road.to"))
                .withMessage(2,net.minecraft.text.Text.translatableWithFallback("city.aetheria."+m.to().id()+".name",m.to().name()))
                .withMessage(3,net.minecraft.text.Text.translatable("sign.aetheria.road.metres",m.metres()));
            sign.setText(text,true);
            // The back: a rumor of the road, which a touch writes into the diary (the F9 leftover).
            String rumor=RoadRules.signRumor(at.getX(),at.getZ());
            sign.setText(new net.minecraft.block.entity.SignText()
                .withMessage(0,net.minecraft.text.Text.translatable("sign.aetheria.road.word"))
                .withMessage(1,net.minecraft.text.Text.translatable("sign.aetheria.rumor."+rumor+".1"))
                .withMessage(2,net.minecraft.text.Text.translatable("sign.aetheria.rumor."+rumor+".2"))
                .withMessage(3,net.minecraft.text.Text.translatable("sign.aetheria.road.touch")),false);
            sign.setWaxed(true);sign.markDirty();
            w.updateListeners(at,w.getBlockState(at),w.getBlockState(at),Block.NOTIFY_ALL);
        }
        marks++;Aetheria.LOGGER.info("[Roads] milestone at {} {} {} to {} {} m rotation={}",at.getX(),at.getY(),at.getZ(),m.to().id(),m.metres(),m.rotation());
    }
    /** Grass, flowers and snow over the road go; anything else there (a rock, a log, a wall) keeps the column as it is. */
    private static boolean clearAbove(ServerWorld w,BlockPos at){
        var head=w.getBlockState(at.up());
        if(!head.isAir()&&!plant(head))return false;
        for(int dy=1;dy<=2;dy++){var p=at.up(dy);if(plant(w.getBlockState(p)))w.setBlockState(p,Blocks.AIR.getDefaultState(),FLAGS);}
        return true; // above that a branch may hang over the road
    }
    private static boolean plant(BlockState s){
        return !s.isAir()&&s.getFluidState().isEmpty()&&(s.isReplaceable()||s.isIn(BlockTags.SMALL_FLOWERS)||s.isIn(BlockTags.TALL_FLOWERS)||s.isOf(Blocks.SWEET_BERRY_BUSH));
    }

    /** The chunks whose stretch of road is finished, kept with the world. */
    static final class RoadState extends PersistentState {
        private static final Type<RoadState> TYPE=new Type<>(RoadState::new,RoadState::read,null);
        final LongOpenHashSet done=new LongOpenHashSet();
        /** The wayside camps that were laid (packed centres): where travellers sit out the night. */
        final LongOpenHashSet camps=new LongOpenHashSet();
        static RoadState get(ServerWorld w){return w.getPersistentStateManager().getOrCreate(TYPE,"aetheria_roads");}
        @Override public NbtCompound writeNbt(NbtCompound n,RegistryWrapper.WrapperLookup lookup){n.put("done",new NbtLongArray(done.toLongArray()));n.put("camps",new NbtLongArray(camps.toLongArray()));return n;}
        static RoadState read(NbtCompound n,RegistryWrapper.WrapperLookup lookup){var s=new RoadState();for(long c:n.getLongArray("done"))s.done.add(c);for(long c:n.getLongArray("camps"))s.camps.add(c);return s;}
    }
    private CityRoads(){}
}
