package com.aetheria.city;

import com.aetheria.Aetheria;
import com.aetheria.entity.CitizenEntity;
import com.aetheria.entity.ModEntities;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.*;
import net.minecraft.entity.SpawnReason;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.*;
import net.minecraft.world.Heightmap;
import java.util.*;
import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/**
 * Valcoroa, the capital: a walled city three times the size of Limiar, laid out on a fixed plan. Two royal avenues
 * cross at a great plaza with a fountain; streets and a ring road divide the rest into blocks, and every street front is
 * built up wall to wall with houses of every size and height, their backs on gardens and kitchen plots. The palace, the
 * temple, the market and the park take one block each; the seven great shops face the plaza with their keepers inside.
 * Entering it shows its name like the other cities (it is a CityRegion). Built in stages once the four cities stand.
 */
public final class CapitalCity {
    public static final String ID="valcoroa",NAME="Valcoroa",SUBTITLE="A capital das mil janelas";
    public static final int R=112;
    static final int FLAGS=CapitalBuildings.FLAGS;
    // Cell types of the plan.
    static final byte FREE=0,STREET=1,PLAZA=2,OUTER=3,LANDMARK=4,LOT=5,YARD=6,GREEN=7;
    private static final int[][] OFFSETS={{-480,0},{-480,176},{-480,-176},{-656,176},{-656,-176},{-656,0}};

    // ---------------------------------------------------------------- the plan

    /** A lot: world-relative corner and size, the street side, its zone (0 plaza, 1 avenue, 2 street, 3 ring), the shop it holds (or null). */
    record Lot(int x,int z,int sx,int sz,net.minecraft.util.math.Direction front,int zone,Shops.Kind shop,long seed){}
    static final class Plan {
        final byte[][] grid=new byte[2*R+1][2*R+1];final List<Lot> lots=new ArrayList<>();
        byte at(int x,int z){return Math.abs(x)>R||Math.abs(z)>R?OUTER:grid[x+R][z+R];}
        void put(int x,int z,byte t){if(Math.abs(x)<=R&&Math.abs(z)<=R)grid[x+R][z+R]=t;}
    }
    private static Plan plan;
    static synchronized Plan plan(){if(plan==null)plan=layout();return plan;}

    static boolean avenue(int x,int z){return (Math.abs(x)<=4||Math.abs(z)<=4)&&Math.max(Math.abs(x),Math.abs(z))<101;}
    private static boolean street(int v){int a=Math.abs(v);return Math.abs(a-40)<=2||Math.abs(a-78)<=2;}
    /** Palace (north-west), temple (north-east), market (south-east) and park (south-west) blocks. */
    static int[] landmark(int x,int z){
        for(int[] b:LANDMARKS)if(x>=b[0]&&x<=b[2]&&z>=b[1]&&z<=b[3])return b;
        return null;
    }
    static final int[][] LANDMARKS={{-75,-75,-43,-43,0},{43,-75,75,-43,1},{43,43,75,75,2},{-75,43,-43,75,3}};

    private static Plan layout(){
        var p=new Plan();
        for(int x=-R;x<=R;x++)for(int z=-R;z<=R;z++){
            int m=Math.max(Math.abs(x),Math.abs(z));byte t;
            if(m>=106)t=OUTER;
            else if(m>=101)t=STREET;
            else if(Math.abs(x)<=22&&Math.abs(z)<=22)t=Math.abs(x)+Math.abs(z)<=36?PLAZA:GREEN;
            else if(avenue(x,z)||street(x)||street(z))t=STREET;
            else if(landmark(x,z)!=null)t=LANDMARK;
            else t=FREE;
            p.put(x,z,t);
        }
        // Frontage runs: free cells beside a street or the plaza, grouped by the side they face and their line.
        record Run(net.minecraft.util.math.Direction face,int zone,List<int[]> cells){}
        var runs=new ArrayList<Run>();
        for(var face:new net.minecraft.util.math.Direction[]{net.minecraft.util.math.Direction.NORTH,net.minecraft.util.math.Direction.SOUTH,net.minecraft.util.math.Direction.WEST,net.minecraft.util.math.Direction.EAST}){
            boolean alongX=face.getAxis()==net.minecraft.util.math.Direction.Axis.Z;
            for(int line=-R;line<=R;line++){
                List<int[]> cur=null;int curZone=-1;
                for(int a=-R;a<=R+1;a++){
                    int x=alongX?a:line,z=alongX?line:a;
                    boolean front=a<=R&&p.at(x,z)==FREE;int zone=-1;
                    if(front){byte n=p.at(x+face.getOffsetX(),z+face.getOffsetZ());front=n==STREET||n==PLAZA;
                        if(front)zone=n==PLAZA?0:Math.max(Math.abs(x),Math.abs(z))>=99?3:avenue(x+face.getOffsetX(),z+face.getOffsetZ())?1:2;}
                    if(front&&cur!=null&&zone==curZone){cur.add(new int[]{x,z});continue;}
                    if(cur!=null&&cur.size()>=5)runs.add(new Run(face,curZone,cur));
                    cur=front?new ArrayList<>(List.of(new int[]{x,z})):null;curZone=zone;
                }
            }
        }
        runs.sort(Comparator.comparingInt((Run r)->r.zone()).thenComparingDouble(r->{var c=r.cells().get(r.cells().size()/2);return Math.hypot(c[0],c[1]);}));
        var rnd=new Random(0x5A1C0A0AL);var shops=new ArrayDeque<>(List.of(Shops.Kind.values()));
        for(var run:runs){
            var face=run.face();var cells=run.cells();
            for(int i=0;i<cells.size();){
                var c=cells.get(i);if(p.at(c[0],c[1])!=FREE){i++;continue;}
                int left=0;while(i+left<cells.size()&&p.at(cells.get(i+left)[0],cells.get(i+left)[1])==FREE)left++;
                if(left<5){i+=left;continue;}
                int extent=0;while(extent<40&&p.at(c[0]-face.getOffsetX()*extent,c[1]-face.getOffsetZ()*extent)==FREE)extent++;
                boolean shop=!shops.isEmpty()&&run.zone()<=1&&extent>=11&&left>=11;
                int w=shop?Math.min(13,left):switch(run.zone()){case 0,1->5+rnd.nextInt(4);case 2->rnd.nextInt(12)==0?10+rnd.nextInt(3):5+rnd.nextInt(4);default->5+rnd.nextInt(3);};
                w=Math.min(w,left);if(left-w>0&&left-w<5)w=left;          // no slivers left over at the end of a row
                if(w>13){w=Math.min(9,left-5);}
                int d=shop?Math.min(13,extent):extent>=12?Math.max(6,Math.min(12,extent/2+rnd.nextInt(2))):Math.min(extent,10);
                if(d<5){i++;continue;}
                int[] box=rect(c,face,w,d);
                if(!free(p,box)){i++;continue;}
                for(int x=box[0];x<=box[2];x++)for(int z=box[1];z<=box[3];z++)p.put(x,z,LOT);
                p.lots.add(new Lot(box[0],box[1],box[2]-box[0]+1,box[3]-box[1]+1,face,run.zone(),shop?shops.poll():null,rnd.nextLong()));
                i+=w;
            }
        }
        for(int x=-R;x<=R;x++)for(int z=-R;z<=R;z++)if(p.at(x,z)==FREE)p.put(x,z,YARD);
        return p;
    }
    /** min x, min z, max x, max z of a lot `w` wide and `d` deep whose front cell is `c`, facing `face`. */
    private static int[] rect(int[] c,net.minecraft.util.math.Direction face,int w,int d){
        return switch(face){
            case NORTH->new int[]{c[0],c[1],c[0]+w-1,c[1]+d-1};
            case SOUTH->new int[]{c[0],c[1]-d+1,c[0]+w-1,c[1]};
            case WEST->new int[]{c[0],c[1],c[0]+d-1,c[1]+w-1};
            default->new int[]{c[0]-d+1,c[1],c[0],c[1]+w-1};
        };
    }
    private static boolean free(Plan p,int[] b){for(int x=b[0];x<=b[2];x++)for(int z=b[1];z<=b[3];z++)if(p.at(x,z)!=FREE)return false;return true;}

    // ---------------------------------------------------------------- building, in stages

    private static final class Job {
        final ServerWorld w;final CityRegion r;int stage,step;CityTerrain.Site site;CityTerrain.Cleanup cleanup;
        Job(ServerWorld w,CityRegion r){this.w=w;this.r=r;}
    }
    private static Job job;private static boolean failed;

    public static void init(){
        ServerLifecycleEvents.SERVER_STOPPED.register(s->{job=null;failed=false;});
        ServerTickEvents.END_SERVER_TICK.register(CapitalCity::tick);
        CommandRegistrationCallback.EVENT.register((d,reg,env)->d.register(literal("aetheria").requires(s->s.hasPermissionLevel(2)).then(literal("capital")
            .then(literal("build").executes(c->start(c.getSource().getServer().getOverworld(),true)?1:0))
            .then(literal("report").executes(c->report(c.getSource().getPlayerOrThrow())))
            .then(literal("homes").executes(c->homes(c.getSource().getPlayerOrThrow())))
            .then(literal("tp").then(argument("where",com.mojang.brigadier.arguments.StringArgumentType.word()).executes(c->tp(c.getSource().getPlayerOrThrow(),com.mojang.brigadier.arguments.StringArgumentType.getString(c,"where"),0))
                .then(argument("n",com.mojang.brigadier.arguments.IntegerArgumentType.integer(0)).executes(c->tp(c.getSource().getPlayerOrThrow(),com.mojang.brigadier.arguments.StringArgumentType.getString(c,"where"),com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"n")))))))));
    }
    static boolean busy(){return job!=null;}
    static boolean gaveUp(){return failed;}
    public static CityRegion region(ServerWorld w){return CityWorldState.get(w).cities.get(ID);}

    private static void tick(MinecraftServer s){
        var w=s.getOverworld();
        if(job!=null){long t0=System.nanoTime();try{int stage=job.stage;advance(job);CityTerrain.slow("capital stage="+stage,t0);}catch(Exception e){Aetheria.LOGGER.error("[Capital] generation failed",e);job=null;failed=true;}return;}
        if(s.getTicks()%100==0&&!failed&&!CityGenerator.busy(w)){
            var state=CityWorldState.get(w);var r=state.cities.get(ID);
            boolean cities=java.util.stream.Stream.of("limiar","vidral","forjaluto","mare_vela").allMatch(id->state.cities.containsKey(id)&&state.cities.get(id).built());
            if((r==null||!r.built())&&cities)start(w,false);
        }
        if(s.getTicks()%200==71)people(w);
    }
    static boolean start(ServerWorld w,boolean rebuild){
        if(job!=null)return false;
        var state=CityWorldState.get(w);var r=state.cities.get(ID);
        if(r!=null&&r.built()&&!rebuild)return false;
        // Automatic starts wait for every candidate's chunks off-thread: sampling them here froze the game for 16 s.
        if(r==null&&!rebuild&&!com.aetheria.util.ChunkPrefetch.ready(w,siteColumns(w)))return false;
        if(r==null)r=site(w);
        r=new CityRegion(ID,NAME,SUBTITLE,r.x(),r.y(),r.z(),R,false);state.put(r);w.getPersistentStateManager().save();
        job=new Job(w,r);
        Aetheria.LOGGER.info("[Capital] start center={} {} {} lots={} rebuild={}",r.x(),r.y(),r.z(),plan().lots.size(),rebuild);
        return true;
    }
    private static int[][] siteColumns(ServerWorld w){
        var spawn=w.getSpawnPos();var out=new java.util.ArrayList<int[]>();
        for(int[] o:OFFSETS)for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)out.add(new int[]{spawn.getX()+o[0]+dx*R,spawn.getZ()+o[1]+dz*R});
        return out.toArray(int[][]::new);
    }
    private static CityRegion site(ServerWorld w){
        var spawn=w.getSpawnPos();int x=0,z=0,y=w.getSeaLevel()+2;
        for(int i=0;i<OFFSETS.length;i++){
            x=spawn.getX()+OFFSETS[i][0];z=spawn.getZ()+OFFSETS[i][1];
            int min=w.getTopY(),wet=0;
            for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){int px=x+dx*R,pz=z+dz*R;w.getChunk(px>>4,pz>>4);
                int h=w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,px,pz);min=Math.min(min,h);if(!w.getFluidState(new BlockPos(px,h-1,pz)).isEmpty())wet++;}
            y=Math.min(w.getTopY()-60,Math.max(w.getSeaLevel()+2,min+1));
            Aetheria.LOGGER.info("[Capital] site candidate={} relative=({}, {}) wet={} floor={}",i,OFFSETS[i][0],OFFSETS[i][1],wet,y);
            if(wet<=1)break;
        }
        return new CityRegion(ID,NAME,SUBTITLE,x,y,z,R,false);
    }

    /** Stages: terrain, paving, wall, landmarks, lots one by one, yards, street furniture, done. */
    private static void advance(Job j){
        var p=plan();int edge=R+28,size=edge*2+1;
        CityGenerator.holdSite(j.w,j.r.x(),j.r.z(),edge);
        switch(j.stage){
            case 0->{ // terrain: level the town floor, blend an apron into the land around it
                if(j.site==null)j.site=new CityTerrain.Site(ID,j.r.x(),j.r.y(),j.r.z(),edge,8,26,CapitalCity::reach);
                if(!j.site.sampleRim(j.w,8))return;
                for(int n=0,seen=0;n<64&&seen<2000&&j.step<size*size;seen++,j.step++){
                    int x=j.step%size-edge,z=j.step/size-edge;double d=reach(x,z);
                    if(d<=26&&!j.site.ready(j.w,x,z))break;
                    if(d<=0){CityTerrain.town(j.w,j.site,x,z);n++;}
                    else if(CityTerrain.apron(j.w,j.site,x,z,d,true))n++;
                }
                if(j.step>=size*size)next(j);
            }
            case 1->{ // paving and greens, eight rows a tick
                for(int n=0;n<8&&j.step<=2*R;n++,j.step++){int x=j.step-R;for(int z=-R;z<=R;z++)CapitalLandmarks.ground(j.w,j.r,p,x,z);}
                if(j.step>2*R)next(j);
            }
            case 2->{if(CapitalLandmarks.wall(j.w,j.r,j.step++))next(j);}
            case 3->{boolean done;try{done=CapitalLandmarks.landmark(j.w,j.r,p,j.step);}catch(RuntimeException e){Aetheria.LOGGER.error("[Capital] landmark {} failed",j.step,e);done=j.step>=4;}j.step++;if(done)next(j);}
            case 4->{ // the lots, two a tick
                for(int n=0;n<2&&j.step<p.lots.size();n++){var l=p.lots.get(j.step++);
                    // One bad lot must not stop the city: log it and build on.
                    try{build(j.w,j.r,p,l);}catch(RuntimeException e){Aetheria.LOGGER.error("[Capital] lot {} failed",l,e);}}
                if(j.step>=p.lots.size())next(j);
            }
            case 5->{for(int n=0;n<6&&j.step<=2*R;n++,j.step++){int x=j.step-R;for(int z=-R;z<=R;z++)if(p.at(x,z)==YARD)CapitalLandmarks.yard(j.w,j.r,p,x,z);}if(j.step>2*R)next(j);}
            case 6->{CapitalLandmarks.furniture(j.w,j.r,p);CapitalLandmarks.approaches(j.w,j.r);next(j);}
            case 7->{for(int n=0;n<12&&j.step<j.site.n;n++,j.step++)CityTerrain.regrow(j.w,j.site,j.step-j.site.half);if(j.step>=j.site.n)next(j);}
            case 8->{if(j.cleanup==null)j.cleanup=CityTerrain.cleanupOf(j.w,j.site,(x,z)->false,j.r);if(j.cleanup.step())next(j);}
            default->{
                if(j.step++<40)return; // let light and items settle
                for(var e:j.w.getEntitiesByClass(net.minecraft.entity.ItemEntity.class,new Box(j.r.x()-R-20,j.r.y()-30,j.r.z()-R-20,j.r.x()+R+21,j.r.y()+60,j.r.z()+R+21),e->true))e.discard();
                CityWorldState.get(j.w).put(new CityRegion(ID,NAME,SUBTITLE,j.r.x(),j.r.y(),j.r.z(),R,true));CityDefense.done(j.w,ID);j.w.getPersistentStateManager().save();
                Aetheria.LOGGER.info("[Capital] complete center={} {} {} lots={} shops={}",j.r.x(),j.r.y(),j.r.z(),p.lots.size(),p.lots.stream().filter(l->l.shop()!=null).count());
                job=null;
            }
        }
    }
    private static void next(Job j){Aetheria.LOGGER.info("[Capital] stage {} done",j.stage);j.stage++;j.step=0;}
    /** How far outside the level town floor (four blocks past the wall) a column lies. */
    static double reach(int x,int z){return Math.hypot(Math.max(0,Math.abs(x)-R),Math.max(0,Math.abs(z)-R))-4;}

    static CapitalBuildings.Frame frame(ServerWorld w,CityRegion r,Lot l){return new CapitalBuildings.Frame(w,r.x()+l.x(),r.y(),r.z()+l.z(),l.sx(),l.sz(),l.front());}
    private static void build(ServerWorld w,CityRegion r,Plan p,Lot l){
        var f=frame(w,r,l);var rnd=new Random(l.seed());
        if(l.shop()!=null){CapitalBuildings.shop(f,l.shop(),rnd);return;}
        // A side wall gets windows only where it does not lean on a neighbour.
        boolean left=open(p,r,f.at(-1,1,f.D/2)),right=open(p,r,f.at(f.W,1,f.D/2));
        CapitalBuildings.house(f,CapitalBuildings.design(rnd,f.W,l.zone()),rnd,left,right);
    }
    private static boolean open(Plan p,CityRegion r,BlockPos at){return p.at(at.getX()-r.x(),at.getZ()-r.z())!=LOT;}

    /** Where a shop's keeper stands: just behind the middle of the counter. */
    static BlockPos keeperSpot(ServerWorld w,CityRegion r,Lot l){
        var f=frame(w,r,l);int body=f.D-1,counter=Math.max(4,body-4);return f.at(f.W/2,1,counter+1);
    }

    // ---------------------------------------------------------------- the people

    private static final int[] TARGET={14,10,44}; // guards, market traders, townsfolk
    private static Box box(CityRegion r){return new Box(r.x()-R-8,r.y()-10,r.z()-R-8,r.x()+R+9,r.y()+50,r.z()+R+9);}
    private static void people(ServerWorld w){
        var r=region(w);if(r==null||!r.built()||w.getClosestPlayer(r.x(),r.y(),r.z(),R+48,false)==null)return;
        var p=plan();
        // Each shop's keeper behind the counter.
        for(var l:p.lots){if(l.shop()==null)continue;
            var at=keeperSpot(w,r,l);if(!w.isChunkLoaded(ChunkPos.toLong(at.getX()>>4,at.getZ()>>4))||!w.shouldTickEntity(at))continue;
            var tag="aetheria_shop_"+l.shop().id;
            if(!w.getEntitiesByClass(CitizenEntity.class,new Box(at).expand(24),e->e.isAlive()&&e.getCommandTags().contains(tag)).isEmpty())continue;
            spawn(w,r,1,at,l.shop());
        }
        // The watch towers: platforms once (CityDefense), then an archer on each manned one.
        CityDefense.prepare(w,r);CityDefense.staff(w,r,box(r));
        CityEmbellishment.ensure(w,r);
        var all=w.getEntitiesByClass(CitizenEntity.class,box(r),e->e.isAlive()&&e.city().equals(ID)&&e.shop()==null&&!e.sentinel());
        int[] count=new int[3];for(var c:all)count[Math.min(c.kind(),2)]++;
        var spots=crossings();int budget=12; // at most a dozen new people a pass: a fresh capital fills up over a minute, not in one tick
        for(int role=0;role<3;role++)for(int n=count[role];n<TARGET[role]&&budget>0;n++,budget--){
            BlockPos at;
            if(role==1){var stall=CapitalLandmarks.STALLS[n%CapitalLandmarks.STALLS.length];at=ground(w,r,stall[0],stall[1]);}
            else{var s=spots.get(w.random.nextInt(spots.size()));at=ground(w,r,s[0]+w.random.nextInt(3)-1,s[1]+w.random.nextInt(3)-1);}
            if(!w.shouldTickEntity(at))continue;
            spawn(w,r,role,at,null);
        }
    }
    private static void spawn(ServerWorld w,CityRegion r,int role,BlockPos at,Shops.Kind shop){
        var c=ModEntities.CITIZEN.create(w);if(c==null)return;
        int kind=role<2?role:2+w.random.nextInt(4);
        c.refreshPositionAndAngles(at.getX()+.5,at.getY(),at.getZ()+.5,w.random.nextFloat()*360,0);
        c.initialize(w,w.getLocalDifficulty(at),SpawnReason.EVENT,null);
        c.setup(kind,ID,at);
        if(shop!=null)c.keepShop(shop.id);
        // Townsfolk get their house as they arrive (the chunks round them are loaded now), not at their first bedtime.
        if(shop==null&&role==2)c.setHomeDoor(findHome(w,r,c));
        w.spawnEntity(c);
        Aetheria.LOGGER.info("[Capital] {} {} at {}",shop!=null?"keeper "+shop.id:c.kindId(),c.getUuid(),at);
    }
    /** A walking target: the street level where the chunk is loaded, the town floor where it is not (never loads a chunk). */
    static BlockPos walk(ServerWorld w,CityRegion r,int dx,int dz){
        int x=r.x()+dx,z=r.z()+dz;
        return w.isChunkLoaded(x>>4,z>>4)?ground(w,r,dx,dz):new BlockPos(x,r.y()+1,z);
    }
    static BlockPos ground(ServerWorld w,CityRegion r,int dx,int dz){
        int x=r.x()+dx,z=r.z()+dz;
        // The street level, not a roof: look from the town floor up for the first two free blocks.
        for(int y=r.y()+1;y<r.y()+6;y++){var q=new BlockPos(x,y,z);if(w.getBlockState(q).getCollisionShape(w,q).isEmpty()&&w.getBlockState(q.up()).getCollisionShape(w,q.up()).isEmpty())return q;}
        return new BlockPos(x,r.y()+1,z);
    }
    /** The street crossings, ordered round the centre so a guard's rounds make a loop, and the plaza. */
    private static final List<int[]> CROSSINGS=buildCrossings();
    private static List<int[]> crossings(){return CROSSINGS;} // read-only: built once, read on every citizen leg
    private static List<int[]> buildCrossings(){
        var list=new ArrayList<int[]>();int[] lines={-78,-40,0,40,78};
        for(int x:lines)for(int z:lines)if(!(Math.abs(x)<40&&Math.abs(z)<40))list.add(new int[]{x,z});
        for(int a=0;a<8;a++)list.add(new int[]{(int)Math.round(Math.cos(a*Math.PI/4)*15),(int)Math.round(Math.sin(a*Math.PI/4)*15)});
        list.sort(Comparator.comparingDouble(p->Math.atan2(p[1],p[0])));
        return List.copyOf(list);
    }
    /** The next place a citizen of the capital walks to (CityStreetLife.next sends them here). */
    static BlockPos next(ServerWorld w,CityRegion r,CitizenEntity c,int leg){
        if(c.shop()!=null)return c.home();
        var spots=crossings();var rnd=w.random;int h=c.getUuid().hashCode();long t=w.getTimeOfDay();
        if(c.guard())return switch(CityStreetLife.duty(w,c)){
            // Pairs at the four gatehouses, one each side of the arch, just inside the wall.
            case GATE->{int g=CitizenSchedule.gate(c.slot(),t,4),side=(c.slot()&1)==0?-2:2;int[] o=GATES[g];
                yield walk(w,r,o[0]==0?side:o[0]-Integer.signum(o[0])*5,o[1]==0?side:o[1]-Integer.signum(o[1])*5);}
            case PATROL_INNER->{var p=INNER.get(Math.floorMod(leg*((h>>>4&1)==0?1:-1)+h,INNER.size()));yield walk(w,r,p[0],p[1]);}
            case PATROL_OUTER->{var p=spots.get(Math.floorMod(leg*((h>>>4&1)==0?1:-1)+h,spots.size()));yield walk(w,r,p[0],p[1]);}
            case PLAZA->ring(w,r,c,17,3);
            // Off watch: the barracks yard by the palace.
            case REST->walk(w,r,-59+rnd.nextInt(9)-4,-40+rnd.nextInt(3)-1);
            case TOWER->c.post();
        };
        var a=CityStreetLife.activity(w,c);
        return switch(a){
            case SLEEP,HOME->{var in=CityStreetLife.homeSpot(w,c,true);yield in!=null?in:ring(w,r,c,14,4);}
            case WAKE->{var out=CityStreetLife.homeSpot(w,c,false);yield out!=null?out.add(rnd.nextInt(3)-1,0,rnd.nextInt(3)-1):ring(w,r,c,15,4);}
            case WORK->c.merchant()?stall(w,r,c):place(w,r,c,CitizenSchedule.workplace(c.trade()),leg);
            case LUNCH->place(w,r,c,(leg+h)%3==0?"market":"tavern",leg);
            case ERRAND->{var s=spots.get(rnd.nextInt(spots.size()));yield walk(w,r,s[0]+rnd.nextInt(3)-1,s[1]+rnd.nextInt(3)-1);}
            case SOCIAL->place(w,r,c,new String[]{"plaza","market","park","streets"}[rnd.nextInt(4)],leg);
            case TEMPLE->place(w,r,c,"temple",leg);
            case EVENING->ring(w,r,c,14,5);
            case FESTA->ring(w,r,c,12,6);
        };
    }
    /** The four gatehouses (offsets from the centre). */
    private static final int[][] GATES={{0,R},{R,0},{0,-R},{-R,0}};
    /** The crossings within the avenues' square, round the centre: the inner rounds. */
    private static final List<int[]> INNER=CROSSINGS.stream().filter(p->Math.abs(p[0])<=40&&Math.abs(p[1])<=40).toList();
    private static BlockPos stall(ServerWorld w,CityRegion r,CitizenEntity c){
        var home=c.home()==null?walk(w,r,58,59):c.home();
        return walk(w,r,home.getX()-r.x()+w.random.nextInt(3)-1,home.getZ()-r.z()+w.random.nextInt(3)-1);
    }
    /** Valcoroa's landmarks: market (south-east), park (south-west), temple (north-east), palace (north-west), plaza. */
    private static BlockPos place(ServerWorld w,CityRegion r,CitizenEntity c,String kind,int leg){
        var rnd=w.random;
        return switch(kind){
            case "market","special"->walk(w,r,59+rnd.nextInt(13)-6,59+rnd.nextInt(13)-6);
            case "park"->walk(w,r,-59+rnd.nextInt(13)-6,59+rnd.nextInt(13)-6);
            case "temple"->walk(w,r,59+rnd.nextInt(9)-4,-40+rnd.nextInt(3)-1);
            // The inn's crowd gathers on the east avenue, by the plaza.
            case "tavern"->walk(w,r,22+rnd.nextInt(5),rnd.nextInt(7)-3);
            case "streets"->{var s=crossings().get(rnd.nextInt(crossings().size()));yield walk(w,r,s[0]+rnd.nextInt(3)-1,s[1]+rnd.nextInt(3)-1);}
            default->ring(w,r,c,15,4);
        };
    }
    /** Round the plaza, each citizen on their own side of it. */
    private static BlockPos ring(ServerWorld w,CityRegion r,CitizenEntity c,int radius,int spread){
        double a=Math.toRadians(Math.floorMod(c.getUuid().hashCode(),360)+w.random.nextInt(41)-20);double d=radius+w.random.nextInt(spread+1)-spread/2.0;
        return walk(w,r,(int)Math.round(Math.cos(a)*d),(int)Math.round(Math.sin(a)*d));
    }
    /** A town house of the capital for a citizen (by UUID): the lower half of its street door, or null where the lot has none. */
    static BlockPos findHome(ServerWorld w,CityRegion r,CitizenEntity c){
        var houses=plan().lots.stream().filter(l->l.shop()==null).toList();if(houses.isEmpty())return null;
        int h=Math.floorMod(c.getUuid().hashCode()>>>1,houses.size());
        // A few tries: some lots are yards or gardens without a door.
        for(int k=0;k<6;k++){var l=houses.get((h+k*37)%houses.size());var f=frame(w,r,l);
            var probe=f.at(f.W/2,1,0);if(!w.isChunkLoaded(probe))return null;
            for(int x=0;x<f.W;x++){var q=f.at(x,1,0);var st=w.getBlockState(q);
                if(st.getBlock() instanceof net.minecraft.block.DoorBlock&&st.get(net.minecraft.block.DoorBlock.HALF)==net.minecraft.block.enums.DoubleBlockHalf.LOWER)return q;}
        }
        return null;
    }

    // ---------------------------------------------------------------- QA

    /** Level read back by QA: lots, +1000 per shop built with its keeper present, +100000 once the city stands. */
    private static int report(ServerPlayerEntity p){
        var w=p.getServerWorld();var r=region(w);var plan=plan();
        if(r==null){p.addExperienceLevels(-p.experienceLevel);return 0;}
        int keepers=0,shops=0,floors[]=new int[7],sizes[]=new int[3];
        for(var l:plan.lots){
            if(l.shop()!=null){shops++;var at=keeperSpot(w,r,l);
                if(!w.getEntitiesByClass(CitizenEntity.class,new Box(at).expand(3),e->e.isAlive()&&l.shop().id.equals(e.shop())).isEmpty())keepers++;continue;}
            // QA only: never load (or generate) a chunk to measure it; that froze the server 11 s mid-build.
            var f=frame(w,r,l);if(!w.isChunkLoaded(f.at(f.W/2,1,f.D/2)))continue;int h=0;for(int y=1;y<40;y++)if(!w.getBlockState(f.at(f.W/2,y,f.D/2)).isAir())h=y;
            floors[Math.min(6,h/4)]++;int area=l.sx()*l.sz();sizes[area<50?0:area<100?1:2]++;
        }
        int people=w.getEntitiesByClass(CitizenEntity.class,box(r),e->e.isAlive()&&e.city().equals(ID)).size();
        p.addExperienceLevels(plan.lots.size()+keepers*1000+(r.built()?100000:0)-p.experienceLevel);
        Aetheria.LOGGER.info("[Capital] report built={} lots={} shops={} keepers={} people={} heights(by 4)={} sizes(small/mid/large)={}",r.built(),plan.lots.size(),shops,keepers,people,Arrays.toString(floors),Arrays.toString(sizes));
        return plan.lots.size();
    }
    /** QA: townsfolk with a house, and how many are at its door (level = with*100 + near); guards on watch. */
    private static int homes(ServerPlayerEntity p){
        var w=p.getServerWorld();var r=region(w);if(r==null)return 0;
        var all=w.getEntitiesByClass(CitizenEntity.class,box(r),e->e.isAlive()&&e.city().equals(ID)&&e.shop()==null);
        int folk=0,with=0,near=0,guards=0;var duties=new java.util.TreeMap<String,Integer>();
        for(var c:all){if(c.guard()){guards++;duties.merge(CityStreetLife.duty(w,c).name(),1,Integer::sum);continue;}
            folk++;var door=c.homeDoor();if(door==null)continue;with++;if(c.getPos().squaredDistanceTo(door.toCenterPos())<64)near++;}
        p.addExperienceLevels(with*100+near-p.experienceLevel);
        Aetheria.LOGGER.info("[Capital] homes folk={} withHome={} atHome={} guards={} duties={}",folk,with,near,guards,duties);
        return with;
    }
    private static int tp(ServerPlayerEntity p,String where,int n){
        var w=p.getServerWorld();var r=region(w);if(r==null)return 0;
        double x=r.x()+.5,y=r.y()+2,z=r.z()+.5;float yaw=0,pitch=10;
        switch(where){
            case "gate"->{z+=R+14;y+=4;yaw=180;pitch=5;}
            case "inside"->{z+=R-14;y+=2;yaw=180;pitch=0;}
            case "plaza"->{z+=20;y+=4;yaw=180;pitch=12;}
            case "overview"->{z+=R+40;y+=70;yaw=180;pitch=38;}
            case "high"->{x+=-R-30;z+=-R-30;y+=60;yaw=-45;pitch=32;}
            case "palace"->{x+=-59;z+=-40;y+=8;yaw=180;pitch=16;}
            case "temple"->{x+=59;z+=-40;y+=8;yaw=180;pitch=8;}
            case "market"->{x+=59;z+=38;y+=7;yaw=0;pitch=30;}
            case "park"->{x+=-59;z+=38;y+=7;yaw=0;pitch=30;}
            case "wall"->{x+=60;z+=-R+1;y+=8;yaw=90;pitch=10;}
            case "street"->{x+=40;z+=-60-n*7;y+=1;yaw=180;pitch=0;}
            case "shop"->{var shops=plan().lots.stream().filter(l->l.shop()!=null).toList();if(shops.isEmpty())return 0;var l=shops.get(n%shops.size());
                var f=frame(w,r,l);var door=f.at(f.W/2,1,1);var face=f.dir(net.minecraft.util.math.Direction.SOUTH);
                p.teleport(w,door.getX()+.5,door.getY(),door.getZ()+.5,Set.of(),face.asRotation(),12);
                Aetheria.LOGGER.info("[Capital] shop {} = {} at {}",n,l.shop().id,door);return 1;}
            case "lot"->{var l=plan().lots.get(n%plan().lots.size());var f=frame(w,r,l);var front=f.at(f.W/2,0,-1);var face=f.dir(net.minecraft.util.math.Direction.SOUTH);
                var back=front.offset(face.getOpposite(),3);
                p.teleport(w,back.getX()+.5,back.getY()+2,back.getZ()+.5,Set.of(),face.asRotation(),-35);return 1;}
            default->{return 0;}
        }
        p.teleport(w,x,y,z,Set.of(),yaw,pitch);return 1;
    }
    private CapitalCity(){}
}
