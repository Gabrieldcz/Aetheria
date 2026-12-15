package com.aetheria.city;

import com.aetheria.Aetheria;
import net.minecraft.block.*;
import net.minecraft.block.entity.HangingSignBlockEntity;
import net.minecraft.block.enums.BlockHalf;
import net.minecraft.block.enums.DoorHinge;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.DyeColor;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.Heightmap;
import java.util.*;

/**
 * As cidades ultrapassam a primeira muralha: cada uma das quatro ganha um anel de distritos externos (arrabaldes) e uma segunda
 * muralha, octogonal, a 104 blocos, com quatro portões, torres de portão e de canto e calçadas elevadas descendo até o terreno. Um anel viário
 * contorna a muralha antiga, um segundo corre por dentro da nova, e ruas radiais os ligam, todas calçadas com a pedra da cidade e com
 * postes de luz. Cada distrito tem um marco - templo, largo do mercado, estalagem com seu jardim de cerveja e a obra própria da cidade
 * (a torre de vigília de Limiar, a vidraria de Vidral, a fundição de Forjaluto, o farol e a peixaria de Maré-Vela) - um parque em
 * um deles, e sobrados estreitos (CityQuarters) em toda frente de rua; o que sobra vira hortas, pomares, poços e
 * prados. Bancos, barris, bebedouros e estandartes enfeitam as margens, também dentro da muralha antiga, e a cidade velha ganha
 * mais uma leva de casas nos seus últimos gramados livres.
 *
 * <p>Construído uma vez por cidade (também em mundos construídos antes), como um job de muitos ticks pequenos - colunas de terreno, fileiras de
 * paving, one building a tick - only after all five cities stand, the ones far from every player first. The
 * cemitério (CityCatacombs) e qualquer outro local por perto ficam intocados.
 */
public final class CityOutskirts {
    public static final int VERSION=1;
    /** A muralha nova: |x|,|z| <= E e |x|+|z| <= E+CUT (um octógono); a antiga fica em 64. */
    static final int E=104,CUT=52,G=2*E+1;
    /** The slope blended into the land reaches this far past the districts; things someone built are looked for 12 blocks beyond it. */
    private static final int APRON=52,SCAN=E+APRON+12;
    /** Farther than this from every player, the outskirts may be built: the new wall (104) plus 32 chunks of view. */
    static final int UNSEEN=E+512;
    private static final int FLAGS=Block.NOTIFY_LISTENERS|Block.SKIP_DROPS;
    private static final List<String> IDS=List.of("limiar","vidral","forjaluto","mare_vela");
    private static Job job;
    /** The streets and town houses of a town from before them (F11 item 6), a slice a tick. */
    private static Refurbish refurbish;
    private static final Set<String> failed=new HashSet<>();
    /** A map for each world opened: a drawing that ends after its world was left goes into the old one. */
    private static Map<String,Plan> plans=new java.util.concurrent.ConcurrentHashMap<>();
    /** Whether the plans of the towns already grown were asked for since the server started. */
    private static boolean warmed;

    public static boolean busy(){return job!=null||refurbish!=null;}
    static boolean expanded(CityRegion r){return r.radius()>=E;}

    // ---------------------------------------------------------------- agendamento

    static void init(){
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s->{job=null;refurbish=null;warmed=false;failed.clear();plans=new java.util.concurrent.ConcurrentHashMap<>();});
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(CityOutskirts::tick);
    }
    private static void tick(MinecraftServer s){
        var w=s.getOverworld();
        if(!warmed){warmed=true;var here=plans;for(var r:CityWorldState.get(w).cities.values())if(IDS.contains(r.id())&&expanded(r)){var land=land(w,r);
            java.util.concurrent.CompletableFuture.runAsync(()->here.computeIfAbsent(land.r().id(),id->layout(land)),net.minecraft.util.Util.getMainWorkerExecutor());}}
        // First of all: a player may be standing in the town that is being refurbished (CityStreetLife asks for it).
        if(refurbish!=null){var q=refurbish;long t0=System.nanoTime();String stage=q.stage();
            try{if(q.step())refurbish=null;q.worst=Math.max(q.worst,System.nanoTime()-t0);CityTerrain.slow("refurbish "+q.r.id()+" "+stage,t0);
                if(refurbish==null)Aetheria.LOGGER.info("[City] refurbished id={} ticks={} longestSliceMs={}",q.r.id(),q.ticks,q.worst/100_000/10.0);}
            catch(Exception e){refurbish=null;failed.add(q.r.id());Aetheria.LOGGER.error("[City] refurbish failed {}",q.r.id(),e);}
            return;}
        if(job!=null){var j=job;long t0=System.nanoTime();try{int stage=j.stage;advance(j);CityTerrain.slow("outskirts "+j.r.id()+" stage="+stage+(stage==5?" infill="+(j.infill==null?"none":j.step+"/"+j.infill.size()):"")+(j.cleanup!=null?" cleanupPhase="+j.cleanup.phase():""),t0);}catch(Exception e){job=null;failed.add(j.r.id());Aetheria.LOGGER.error("[City] outskirts failed {}",j.r.id(),e);}return;}
        if(s.getTicks()%100!=50||CityGenerator.jobRunning(w)||CapitalCity.busy())return;
        var state=CityWorldState.get(w);
        // Depois da primeira geração das cinco cidades (a capital primeiro: o QA e os mundos novos esperam por ela), nunca antes.
        if(!IDS.stream().allMatch(id->state.cities.containsKey(id)&&state.cities.get(id).built()))return;
        var cap=state.cities.get(CapitalCity.ID);if((cap==null||!cap.built())&&!CapitalCity.gaveUp())return;
        // F11 item 6: built where nobody is looking. A city no player is within UNSEEN blocks of goes first, in order.
        // One in sight waits until the player goes away - or, as before, comes within 224 blocks (it is then built
        // anyway, so it is never left out). Before, every one waited for a player to come close and rose in front of them.
        CityRegion unseen=null,best=null;double bestD=Double.MAX_VALUE;
        for(var id:IDS){var r=state.cities.get(id);
            if(failed.contains(id)||state.outskirts.getOrDefault(id,0)>=VERSION||!CityGenerator.catacombsSettled(w,id))continue;
            double near=Double.MAX_VALUE;
            for(var p:w.getPlayers())near=Math.min(near,p.squaredDistanceTo(r.x(),p.getY(),r.z()));
            boolean paved=state.streets.getOrDefault(id,0)>=CityStreets.VERSION,housed=state.quarters.getOrDefault(id,0)>=CityQuarters.VERSION;
            if(!paved||!housed){
                // The streets and town houses came when a player first walked in (CityStreetLife), so they rose in front
                // of them; out of sight they are laid now.
                if(near<=(double)UNSEEN*UNSEEN)continue;
                refurbish(w,r);return;
            }
            if(near>(double)UNSEEN*UNSEEN){if(unseen==null)unseen=r;}
            else if(near<bestD){bestD=near;best=r;}
        }
        if(unseen!=null)start(w,unseen.id(),false);
        else if(best!=null&&bestD<224*224)start(w,best.id(),false);
    }
    /**
     * Gives a standing town the streets and town houses it lacks, a slice a tick; false when there is nothing to do (or it
     * failed before). Paved in one tick, a town nobody was near held the server for 4.4 s while its chunks came off the
     * disk (QA streets-world-semruas-20261215-a1).
     */
    static boolean refurbish(ServerWorld w,CityRegion r){
        var state=CityWorldState.get(w);
        boolean paved=state.streets.getOrDefault(r.id(),0)>=CityStreets.VERSION,housed=state.quarters.getOrDefault(r.id(),0)>=CityQuarters.VERSION;
        if(paved&&housed||failed.contains(r.id()))return false;
        if(refurbish!=null||job!=null&&job.r.id().equals(r.id()))return true; // its turn comes
        refurbish=new Refurbish(w,r,CityBlueprint.load(w,r.id()),paved,housed);
        Aetheria.LOGGER.info("[City] refurbish start id={} paved={} housed={}",r.id(),paved,housed);
        return true;
    }
    /** The paving, then the houses, towers and banners (CityQuarters.Build). */
    private static final class Refurbish {
        private static final int ROWS=4;
        final ServerWorld w;final CityRegion r;final CityBlueprint b;final boolean housed;
        boolean paved,loaded,cleared;int x=-CityStreets.REACH,laid,waited,ticks;long worst;CityQuarters.Build quarters;
        Refurbish(ServerWorld w,CityRegion r,CityBlueprint b,boolean paved,boolean housed){this.w=w;this.r=r;this.b=b;this.paved=paved;this.housed=housed;}
        boolean step(){
            ticks++;
            if(!paved){
                CityGenerator.holdSite(w,r.x(),r.z(),72);
                if(!loaded){loaded=CityGenerator.whole(w,r,64)||++waited>=400;return false;} // up to 20 s; then on regardless
                if(!cleared){CityStreets.clearOldLamps(w,r,b);cleared=true;return false;}
                if(x<=CityStreets.REACH){int to=Math.min(CityStreets.REACH,x+ROWS-1);laid+=CityStreets.paveRows(w,r,b,true,x,to);x=to+1;return false;}
                CityStreets.finish(w,r,b,laid);paved=true;return housed;
            }
            if(housed)return true;
            if(quarters==null){quarters=new CityQuarters.Build(w,r,b);return false;}
            return quarters.step();
        }
        String stage(){return !paved?(!loaded?"loading":!cleared?"old lamps":x<=CityStreets.REACH?"streets x="+x:"lamps"):quarters==null?"quarters":quarters.stage();}
    }
    /** `/aetheria city outskirts <id>`: começa na hora (reconstruindo quando `force`). */
    static boolean start(ServerWorld w,String id,boolean force){
        // Not while a town's houses and towers are going up either: the outskirts' last pass clears what those cut
        // (leaves of the trees by the wall), so started first it left them hanging (QA f11-lift6: 69 leaves in Limiar).
        if(job!=null||refurbish!=null||CityGenerator.jobRunning(w)||CapitalCity.busy())return false;
        var state=CityWorldState.get(w);var r=state.cities.get(id);
        if(r==null||!r.built()||!IDS.contains(id))return false;
        if(!force&&state.outskirts.getOrDefault(id,0)>=VERSION)return false;
        failed.remove(id);plans.remove(id);
        job=new Job(w,r,CityBlueprint.load(w,id));
        return true;
    }

    // ---------------------------------------------------------------- a planta

    record Site(String kind,CityQuarters.Lot lot){}
    static final class Plan {
        /** 0 fora, 1 os distritos novos, 2 a cidade velha (e suas torres), 3 reservado (cemitério, outro local). */
        final byte[][] zone=new byte[G][G];
        /** Distância de Chebyshev até o eixo de rua mais próximo, limitada a 9. */
        final byte[][] dist=new byte[G][G];
        final boolean[][] used=new boolean[G][G];
        final List<CityQuarters.Lot> houses=new ArrayList<>();
        final List<Site> sites=new ArrayList<>();
        /** Deslocamentos a partir do centro: barracas dos mercadores, lugares que os moradores frequentam e cruzamentos para passeios e rondas. */
        final List<int[]> stalls=new ArrayList<>(),spots=new ArrayList<>(),waypoints=new ArrayList<>();
        /** Block entities encontradas lá fora antes da construção: a rampa também as deixa em paz. */
        final List<BlockPos> kept=new ArrayList<>();
        int zone(int x,int z){return Math.abs(x)>E||Math.abs(z)>E?0:zone[x+E][z+E];}
        int dist(int x,int z){return Math.abs(x)>E||Math.abs(z)>E?9:dist[x+E][z+E];}
        boolean used(int x,int z){return Math.abs(x)>E||Math.abs(z)>E||used[x+E][z+E];}
        void use(int x,int z){if(Math.abs(x)<=E&&Math.abs(z)<=E)used[x+E][z+E]=true;}
        /** Uma célula que um prédio ou jardim pode ocupar. */
        boolean free(int x,int z){return zone(x,z)==1&&dist(x,z)>=4&&!used(x,z)&&oct(x,z,E-3);}
    }
    /** A que distância fora do piso da cidade da muralha nova (dois blocos além da muralha) fica uma coluna; zero ou menos dentro. */
    static double outside(int x,int z){int ax=Math.abs(x),az=Math.abs(z);return Math.max(Math.max(ax-E,az-E),(ax+az-E-CUT)/Math.sqrt(2))-2;}
    static boolean oct(int x,int z,int R){int ax=Math.abs(x),az=Math.abs(z);return ax<=R&&az<=R&&ax+az<=R+CUT;}
    private static final int[][] OLD_TOWERS=oldTowers();
    private static int[][] oldTowers(){
        int c=(int)Math.round(56+8/Math.sqrt(2));var l=new ArrayList<int[]>();
        for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1})l.add(new int[]{sx*c,sz*c,5});
        for(int[] g:new int[][]{{0,-64},{64,0},{0,64},{-64,0}})for(int side:new int[]{-1,1})l.add(new int[]{g[0]==0?side*8:g[0],g[1]==0?side*8:g[1],4});
        return l.toArray(new int[0][]);
    }
    /** A cidade velha: dentro da sua muralha (e um passo além), e as torres que o CityQuarters pôs nela. */
    private static boolean old(int x,int z){
        if(Math.hypot(Math.max(0,Math.abs(x)-56),Math.max(0,Math.abs(z)-56))<=9)return true;
        for(var t:OLD_TOWERS)if(Math.hypot(x-t[0],z-t[1])<=t[2])return true;
        return false;
    }
    private static boolean centre(int x,int z){
        int ax=Math.abs(x),az=Math.abs(z);
        if(Math.max(ax,az)==70)return true;                                           // anel viário ao longo da muralha antiga
        if(ringB(x,z)&&(!ringB(x+1,z)||!ringB(x-1,z)||!ringB(x,z+1)||!ringB(x,z-1)))return true;   // anel viário por dentro da muralha nova
        if(x==0&&az>=64||z==0&&ax>=64)return true;                                     // as ruas dos portões
        return ax==40&&az>=70&&az<=100||az==40&&ax>=70&&ax<=100;                       // ruas laterais
    }
    /** O octógono do anel viário interno: os lados diagonais cortam mais fundo que os da muralha, para um meio-fio nunca bater na muralha. */
    private static boolean ringB(int x,int z){int ax=Math.abs(x),az=Math.abs(z);return ax<=100&&az<=100&&ax+az<=148;}
    /**
     * The plan street life reads (stalls, places, crossings): the same the job builds. Drawing the first one takes up to
     * 112 ms (QA tick7), so the job draws its own off the server thread and those of grown towns are drawn as the server starts.
     */
    static Plan plan(ServerWorld w,CityRegion r){var p=plans.get(r.id());if(p!=null)return p;var land=land(w,r);return plans.computeIfAbsent(r.id(),id->layout(land));}
    /** All a plan is drawn from, read on the server thread: the drawing itself touches no world. */
    private record Land(CityRegion r,BlockPos cat,List<CityRegion> others,List<BlockPos> kept,long salt){}
    private static Land land(ServerWorld w,CityRegion r){
        var state=CityWorldState.get(w);var others=new ArrayList<CityRegion>();
        for(var o:state.cities.values())if(!o.id().equals(r.id()))others.add(o);
        others.addAll(state.seals.values());
        // What players had built out there when the districts were begun, with ten blocks around it: they grow round it.
        var keep=new ArrayList<BlockPos>();for(long at:state.outskirtsKept.getOrDefault(r.id(),new long[0]))keep.add(BlockPos.fromLong(at));
        return new Land(r,CityCatacombs.entrance(w,r.id()),others,keep,CitySiting.salt());
    }
    /**
     * Whatever someone built around the town: a chest, a bed, a furnace, a sign, any block entity that is somebody's.
     * Looked for once, before the first block is laid, over land that is wholly loaded (the job sees to that).
     */
    private static void findBuilds(ServerWorld w,CityRegion r){
        var state=CityWorldState.get(w);if(state.outskirtsKept.containsKey(r.id()))return; // begun before a restart
        long t0=System.nanoTime();var keep=new ArrayList<Long>();var kinds=new TreeMap<String,Integer>();
        for(int cx=(r.x()-SCAN)>>4;cx<=(r.x()+SCAN)>>4;cx++)for(int cz=(r.z()-SCAN)>>4;cz<=(r.z()+SCAN)>>4;cz++){
            var chunk=w.getChunkManager().getWorldChunk(cx,cz);if(chunk==null)continue;
            for(var at:List.copyOf(chunk.getBlockEntityPositions())){int x=at.getX()-r.x(),z=at.getZ()-r.z();
                if(old(x,z)||Math.abs(x)>SCAN||Math.abs(z)>SCAN||wild(chunk,at))continue;
                if(!CityGroundRules.reached(at.getY(),ground(w,at),r.y()))continue;
                keep.add(at.asLong());kinds.merge(net.minecraft.registry.Registries.BLOCK.getId(chunk.getBlockState(at).getBlock()).getPath()+(Boolean.getBoolean("aetheria.isolatedQa")?"@"+at.toShortString():""),1,Integer::sum);}
        }
        state.outskirtsKept.put(r.id(),keep.stream().mapToLong(Long::longValue).toArray());long t1=System.nanoTime();CityWorldState.saveNow(w);
        Aetheria.LOGGER.info("[City] outskirts id={} keeps {} lookMs={} saveMs={}",r.id(),kinds,(t1-t0)/100_000/10.0,(System.nanoTime()-t1)/100_000/10.0);
    }
    /** The natural ground over a place, or the place itself when only a roof (or the sky) is over it. */
    private static int ground(ServerWorld w,BlockPos at){
        var m=at.mutableCopy();
        for(int y=w.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,at.getX(),at.getZ())-1;y>at.getY();y--)if(CityTerrain.natural(w.getBlockState(m.setY(y))))return y;
        return at.getY();
    }
    /** Nobody's: a wild bee nest, a spawner, a chest whose loot was never drawn (no one has opened it). */
    private static boolean wild(net.minecraft.world.chunk.WorldChunk chunk,BlockPos at){
        var block=chunk.getBlockState(at).getBlock();
        return block instanceof net.minecraft.block.BeehiveBlock||block instanceof net.minecraft.block.SpawnerBlock
            ||chunk.getBlockEntity(at) instanceof net.minecraft.inventory.LootableInventory chest&&chest.getLootTable()!=null;
    }
    private static Plan layout(Land land){
        var p=new Plan();var r=land.r();var cat=land.cat();var others=land.others();var keep=land.kept();
        p.kept.addAll(keep);
        for(int x=-E;x<=E;x++)for(int z=-E;z<=E;z++){
            byte t;
            if(!oct(x,z,E))t=0;
            else if(old(x,z))t=2;
            else{
                boolean kept=cat!=null&&Math.hypot(r.x()+x-cat.getX(),r.z()+z-cat.getZ())<=26;
                for(var o:others)if(Math.abs(r.x()+x-o.x())<=o.radius()+24&&Math.abs(r.z()+z-o.z())<=o.radius()+24)kept=true;
                t=kept?(byte)3:1;
            }
            p.zone[x+E][z+E]=t;p.dist[x+E][z+E]=9;
        }
        for(var k:keep)for(int x=Math.max(-E,k.getX()-r.x()-10);x<=Math.min(E,k.getX()-r.x()+10);x++)for(int z=Math.max(-E,k.getZ()-r.z()-10);z<=Math.min(E,k.getZ()-r.z()+10);z++)
            if(p.zone(x,z)==1)p.zone[x+E][z+E]=3;
        // Distância até as ruas: uma varredura em largura a partir dos eixos, oito vizinhos, quatro passos.
        var queue=new ArrayDeque<int[]>();
        for(int x=-E;x<=E;x++)for(int z=-E;z<=E;z++)if(p.zone(x,z)==1&&centre(x,z)){p.dist[x+E][z+E]=0;queue.add(new int[]{x,z});}
        while(!queue.isEmpty()){var c=queue.poll();int d=p.dist(c[0],c[1]);if(d>=4)continue;
            for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){int x=c[0]+dx,z=c[1]+dz;
                if(Math.abs(x)>E||Math.abs(z)>E||p.dist[x+E][z+E]<=d+1)continue;p.dist[x+E][z+E]=(byte)(d+1);queue.add(new int[]{x,z});}}
        // Um marco por distrito (a ordem gira de cidade para cidade), um parque ao lado do mercado.
        int shift=Math.max(0,IDS.indexOf(r.id()));String[] kinds={"temple","market","special","tavern"};
        for(int k=0;k<4;k++){String kind=kinds[(k+shift)%4];
            for(int s:new int[]{1,-1}){var lot=block(k,s,r.id().hashCode()*31L+k+land.salt());if(!take(p,lot))continue;
                p.sites.add(new Site(kind,lot));
                if(kind.equals("market")){var park=block(k,-s,r.id().hashCode()*37L+k+land.salt());if(take(p,park))p.sites.add(new Site("park",park));}
                break;}
        }
        houses(p,new Random(r.id().hashCode()*53L+11+land.salt()));
        // Aonde as pessoas vão: em frente a cada marco, suas barracas; cruzamentos nas ruas novas.
        var origin=new CityRegion(r.id(),"","",0,0,0,64,true);
        for(var s:p.sites){var lot=s.lot();boolean z=lot.front().getAxis()==Direction.Axis.Z;int W=z?lot.w():lot.d(),D=z?lot.d():lot.w();
            var f=new CityQuarters.Frame(null,origin,lot,W,D);
            var at=switch(s.kind()){case "market","park"->f.at(W/2,1,D/2+2);case "tavern"->f.at(W-8,1,D/2);default->f.at(W/2,1,-1);};
            p.spots.add(new int[]{at.getX(),at.getZ()});
            if(s.kind().equals("market"))for(var st:stallSpots(W,D)){var q=f.at(st[0],1,st[1]);p.stalls.add(new int[]{q.getX(),q.getZ()});}
            if(s.kind().equals("special")&&r.id().equals("mare_vela"))for(int i=0;i<3;i++){var q=f.at(W-6-i*5,1,D-3);p.stalls.add(new int[]{q.getX(),q.getZ()});}
        }
        int[][] ways={{70,0},{70,40},{70,-40},{-70,0},{-70,40},{-70,-40},{0,70},{40,70},{-40,70},{0,-70},{40,-70},{-40,-70},{70,70},{70,-70},{-70,70},{-70,-70},
            {100,0},{100,40},{100,-40},{-100,0},{-100,40},{-100,-40},{0,100},{40,100},{-40,100},{0,-100},{40,-100},{-40,-100},{74,74},{74,-74},{-74,74},{-74,-74}};
        for(var wpt:ways)if(p.zone(wpt[0],wpt[1])==1&&p.dist(wpt[0],wpt[1])==0)p.waypoints.add(wpt);
        return p;
    }
    /** O quarteirão central do distrito k (0 norte, 1 leste, 2 sul, 3 oeste) no lado s da sua rua de portão, voltado para a cidade velha. */
    private static CityQuarters.Lot block(int k,int s,long seed){
        int t0=s>0?4:-36,t1=s>0?36:-4;
        return switch(k){
            case 0->new CityQuarters.Lot(t0,-96,t1-t0+1,23,Direction.SOUTH,0,seed);
            case 1->new CityQuarters.Lot(74,t0,23,t1-t0+1,Direction.WEST,0,seed);
            case 2->new CityQuarters.Lot(t0,74,t1-t0+1,23,Direction.NORTH,0,seed);
            default->new CityQuarters.Lot(-96,t0,23,t1-t0+1,Direction.EAST,0,seed);
        };
    }
    private static boolean take(Plan p,CityQuarters.Lot l){
        for(int x=l.x();x<l.x()+l.w();x++)for(int z=l.z();z<l.z()+l.d();z++)if(!p.free(x,z))return false;
        for(int x=l.x()-1;x<=l.x()+l.w();x++)for(int z=l.z()-1;z<=l.z()+l.d();z++)p.use(x,z);
        return true;
    }
    /** Sobrados em toda frente de rua que sobrou, com a fachada na margem (ou alguns passos para trás, com um caminho). */
    private static void houses(Plan p,Random rnd){
        int[][] sizes={{10,11},{9,11},{9,10},{8,10},{9,9},{8,9},{7,9},{8,8},{7,8},{7,7},{6,7}};
        for(int[] size:sizes)for(int z=-E;z<=E;z++)for(int x=-E;x<=E;x++){
            if(p.houses.size()>=96)return;
            if(!p.free(x,z))continue;
            for(var f:new Direction[]{Direction.NORTH,Direction.SOUTH,Direction.WEST,Direction.EAST}){
                boolean alongX=f.getAxis()==Direction.Axis.Z;int lw=alongX?size[0]:size[1],ld=alongX?size[1]:size[0];
                int gap=-1;
                for(int g=0;g<=2&&gap<0;g++){
                    boolean verge=true;
                    for(int k=0;k<(alongX?lw:ld)&&verge;k++){int px=switch(f){case WEST->x-1-g;case EAST->x+lw+g;default->x+k;},pz=switch(f){case NORTH->z-1-g;case SOUTH->z+ld+g;default->z+k;};
                        verge=p.zone(px,pz)==1&&p.dist(px,pz)==3;}
                    if(!verge)continue;
                    boolean clear=true;int mid=alongX?x+lw/2:z+ld/2;
                    for(int k=0;k<g&&clear;k++){int px=switch(f){case WEST->x-1-k;case EAST->x+lw+k;default->mid;},pz=switch(f){case NORTH->z-1-k;case SOUTH->z+ld+k;default->mid;};clear=p.free(px,pz);}
                    if(clear)gap=g;
                }
                if(gap<0)continue;
                // Só as fachadas numa margem chegam até aqui, então o teste completo da área continua raro.
                boolean fits=true;for(int a=x;a<x+lw&&fits;a++)for(int c=z;c<z+ld&&fits;c++)fits=p.free(a,c);
                if(!fits)continue;
                p.houses.add(new CityQuarters.Lot(x,z,lw,ld,f,gap,rnd.nextLong()));
                for(int a=x-1;a<=x+lw;a++)for(int c=z-1;c<=z+ld;c++)p.use(a,c);
                int mid=alongX?x+lw/2:z+ld/2;
                for(int k=0;k<gap+2;k++){int px=switch(f){case WEST->x-1-k;case EAST->x+lw+k;default->mid;},pz=switch(f){case NORTH->z-1-k;case SOUTH->z+ld+k;default->mid;};
                    for(int s=-1;s<=1;s++)p.use(alongX?px+s:px,alongX?pz:pz+s);}
                break;
            }
        }
    }

    // ---------------------------------------------------------------- construção, em passos pequenos

    private static final class Job {
        final ServerWorld w;final CityRegion r;final CityBlueprint b;final CityQuarters.Style st;final CityStreets.Palette pal;
        /** Laid once the land is loaded (see advance); null until then. */
        Plan p;int waited;java.util.concurrent.CompletableFuture<Plan> drawing;
        int stage,step;List<CityQuarters.Lot> infill;CityQuarters.InfillSurvey survey;final List<int[]> lamps=new ArrayList<>();int built,laid;
        CityTerrain.Site site;CityTerrain.Cleanup cleanup;
        Job(ServerWorld w,CityRegion r,CityBlueprint b){this.w=w;this.r=r;this.b=b;st=CityQuarters.style(r.id());pal=CityStreets.palette(r.id());}
    }
    private static void next(Job j){Aetheria.LOGGER.info("[City] outskirts id={} stage {} done",j.r.id(),j.stage);j.stage++;j.step=0;}
    private static void advance(Job j){
        int edge=E+APRON,size=2*edge+1; // F11: the apron reaches 52 out (it was 28)
        CityGenerator.holdSite(j.w,j.r.x(),j.r.z(),edge+8);
        if(j.p==null){
            // The plan looks for what players built out there, so it is laid only when all of that land is really loaded.
            // Laid at once, with nobody near, it saw no chunk at all and levelled a base, chest included (QA f11-bau-antes).
            // It never goes ahead blind: land that does not come in five minutes leaves the town as it is until a restart.
            if(!CityGenerator.whole(j.w,j.r,SCAN)){if(++j.waited>6000)throw new IllegalStateException("the land around the town did not load");return;}
            if(j.drawing==null){findBuilds(j.w,j.r);var land=land(j.w,j.r);j.drawing=java.util.concurrent.CompletableFuture.supplyAsync(()->layout(land),net.minecraft.util.Util.getMainWorkerExecutor());return;}
            if(!j.drawing.isDone())return;
            j.p=j.drawing.join();plans.put(j.r.id(),j.p);
            Aetheria.LOGGER.info("[City] outskirts start id={} center={} {} {} houses={} sites={} kept={} waited={}",j.r.id(),j.r.x(),j.r.y(),j.r.z(),j.p.houses.size(),j.p.sites.size(),j.p.kept.size(),j.waited);
            return;
        }
        switch(j.stage){
            case 0->{ // terreno: 64 colunas por tick (colunas puladas são baratas e contadas à parte)
                if(j.site==null)j.site=new CityTerrain.Site(j.r.id()+"_outskirts",j.r.x(),j.r.y(),j.r.z(),edge,8,52,CityOutskirts::outside);
                if(!j.site.sampleRim(j.w,8))return;
                long t0=System.nanoTime();
                for(int n=0,seen=0;n<64&&seen<1500&&j.step<size*size&&System.nanoTime()-t0<25_000_000L;j.step++,seen++){
                    int x=j.step%size-edge,z=j.step/size-edge;
                    if(outside(x,z)>52)continue; // past the apron: never shaped, so never read (a read can load a chunk in the tick)
                    if(!j.site.ready(j.w,x,z))break;if(terrain(j,x,z))n++;}
                if(j.step>=size*size)next(j);
            }
            case 1->{for(int n=0;n<6&&j.step<G;n++,j.step++)wallRow(j,j.step-E);if(j.step>=G)next(j);}
            case 2->{for(int n=0;n<6&&j.step<G;n++,j.step++)paveRow(j,j.step-E);if(j.step>=G)next(j);}
            case 3->{ // marcos, um por tick
                if(j.step<j.p.sites.size()){var s=j.p.sites.get(j.step++);try{site(j,s);}catch(RuntimeException e){Aetheria.LOGGER.error("[City] outskirts site {} failed",s,e);}}
                else next(j);
            }
            case 4->{ // as casas novas, uma por tick
                if(j.step<j.p.houses.size()){var l=j.p.houses.get(j.step++);try{if(CityQuarters.house(j.w,j.r,j.st,l))j.built++;}catch(RuntimeException e){Aetheria.LOGGER.error("[City] outskirts house {} failed",l,e);}}
                else next(j);
            }
            case 5->{ // os últimos gramados da cidade velha
                // F11: the survey of the lawns (113x113 columns, 15 high) takes its own tick; the first house waits for the next.
                if(j.infill==null){if(j.survey==null)j.survey=new CityQuarters.InfillSurvey(j.w,j.r,j.b);
                    // The rows a few at a time; the choice of lots on a tick of its own, timed for the record.
                    if(!j.survey.done()){j.survey.step(16);return;}
                    long tl=System.nanoTime();j.infill=j.survey.lots(24);j.survey=null;
                    Aetheria.LOGGER.info("[City] outskirts id={} infill lots={} in {} ms",j.r.id(),j.infill.size(),(System.nanoTime()-tl)/1_000_000);return;}
                if(j.step<j.infill.size()){var l=j.infill.get(j.step++);try{if(CityQuarters.house(j.w,j.r,j.st,l,null,CityQuarters.lift(j.w,j.r,l)))j.built++;}catch(RuntimeException e){Aetheria.LOGGER.error("[City] infill house {} failed",l,e);}}
                else next(j);
            }
            case 6->{ // torres na muralha nova: ao lado de cada portão e nos oito cantos do octógono
                var t=CityDefense.outerTowers(); // com as plataformas de vigia (CityDefense)
                if(j.step<t.size()){var c=t.get(j.step++);
                    if(j.p.zone(c[0],c[1])!=3&&j.p.zone(c[0]+3,c[1])!=3&&j.p.zone(c[0]-3,c[1])!=3&&j.p.zone(c[0],c[1]+3)!=3&&j.p.zone(c[0],c[1]-3)!=3)
                        CityQuarters.tower(j.w,j.r,j.st,c[0],c[1],c[2],c[3]);}
                else next(j);
            }
            case 7->{for(int n=0;n<8&&j.step<G;n++,j.step++)detailRow(j,j.step-E);if(j.step>=G)next(j);}
            case 8->{for(int n=0;n<10&&j.step<123;n++,j.step++)innerRow(j,j.step-61);if(j.step>=123)next(j);}
            case 9->{approaches(j);next(j);}
            case 10->{for(int n=0;n<12&&j.step<j.site.n;n++,j.step++)CityTerrain.regrow(j.w,j.site,j.step-j.site.half);if(j.step>=j.site.n)next(j);}
            case 11->{ // por último: o que o corte deixou pendurado
                if(j.cleanup==null)j.cleanup=CityTerrain.cleanupOf(j.w,j.site,(x,z)->j.p.zone(x-j.r.x(),z-j.r.z())==2,
                    new CityRegion(j.r.id(),j.r.name(),j.r.subtitle(),j.r.x(),j.r.y(),j.r.z(),E,true));
                if(j.cleanup.step())next(j);
            }
            default->{
                var state=CityWorldState.get(j.w);
                state.put(new CityRegion(j.r.id(),j.r.name(),j.r.subtitle(),j.r.x(),j.r.y(),j.r.z(),E,true));
                state.outskirts.put(j.r.id(),VERSION);state.markDirty();
                CityStreetLife.forget(j.r.id());
                Aetheria.LOGGER.info("[City] outskirts complete id={} radius={} houses={} sites={} stalls={} lamps={} details={}",j.r.id(),E,j.built,j.p.sites.stream().map(Site::kind).toList(),j.p.stalls.size(),j.lamps.size(),j.laid);
                job=null;
            }
        }
    }
    private static BlockPos at(Job j,int x,int y,int z){return new BlockPos(j.r.x()+x,j.r.y()+y,j.r.z()+z);}
    private static void set(Job j,int x,int y,int z,BlockState s){var p=at(j,x,y,z);if(!j.w.getBlockState(p).equals(s))j.w.setBlockState(p,s,FLAGS);}
    private static void set(Job j,int x,int y,int z,Block b){set(j,x,y,z,b.getDefaultState());}

    /** Nivela uma coluna dos distritos novos até o piso da cidade, ou molda a rampa além da muralha de volta ao terreno (CityTerrain). */
    private static boolean terrain(Job j,int x,int z){
        int zone=j.p.zone(x,z);if(zone==2||zone==3)return false;
        if(zone==1){CityTerrain.town(j.w,j.site,x,z);return true;}
        // A rampa também não pode cortar o cemitério nem um vizinho.
        if(kept(j,x,z))return false;
        double d=outside(x,z);
        if(d<=0){CityTerrain.town(j.w,j.site,x,z);return true;}
        return CityTerrain.apron(j.w,j.site,x,z,d,true);
    }
    /** Terreno que a rampa deixa em paz: em volta do cemitério, coisas que alguém construiu lá fora e a rampa da própria cidade velha. */
    private static boolean kept(Job j,int x,int z){
        if(j.p.zone(x,z)>=2)return true;
        var cat=CityCatacombs.entrance(j.w,j.r.id());if(cat!=null&&Math.hypot(j.r.x()+x-cat.getX(),j.r.z()+z-cat.getZ())<=30)return true;
        for(var k:j.p.kept)if(Math.abs(j.r.x()+x-k.getX())<=12&&Math.abs(j.r.z()+z-k.getZ())<=12)return true;
        return Math.hypot(Math.max(0,Math.abs(x)-56),Math.max(0,Math.abs(z)-56))<=20&&j.p.zone(x,z)==0;
    }

    /** A pedra da muralha externa de cada cidade. */
    private static Block wallStone(String city){return switch(city){case "vidral"->Blocks.TUFF_BRICKS;case "forjaluto"->Blocks.POLISHED_BLACKSTONE_BRICKS;case "mare_vela"->Blocks.STONE_BRICKS;default->Blocks.STONE_BRICKS;};}
    private static Block wallCap(String city){return switch(city){case "vidral"->Blocks.TUFF_BRICK_WALL;case "forjaluto"->Blocks.POLISHED_BLACKSTONE_BRICK_WALL;case "mare_vela"->Blocks.SANDSTONE_WALL;default->Blocks.STONE_BRICK_WALL;};}
    private static void wallRow(Job j,int x){
        var stone=wallStone(j.r.id()).getDefaultState();var cap=wallCap(j.r.id()).getDefaultState();
        for(int z=-E;z<=E;z++){
            if(!oct(x,z,E)||oct(x+1,z,E)&&oct(x-1,z,E)&&oct(x,z+1,E)&&oct(x,z-1,E))continue;
            if(j.p.zone(x,z)!=1)continue; // uma abertura onde fica o cemitério ou um vizinho
            boolean gate=Math.min(Math.abs(x),Math.abs(z))<=3;
            for(int y=1;y<=5;y++)if(!gate||y>3)set(j,x,y,z,(y==1&&(x+z)%3==0)?Blocks.MOSSY_STONE_BRICKS.getDefaultState():stone);
            if(gate){for(int y=1;y<=3;y++)set(j,x,y,z,Blocks.AIR);set(j,x,0,z,Blocks.CHISELED_STONE_BRICKS);}
            if(Math.floorMod(x+z,2)==0)set(j,x,6,z,cap);
            if(Math.floorMod(x+z,10)==0)set(j,x,7,z,Blocks.LANTERN);
        }
    }

    /** Paralelepípedos nas ruas, um meio-fio de cada lado com um ralo de ferro de vez em quando; as margens esperam pelos detalhes. */
    private static void paveRow(Job j,int x){
        for(int z=-E;z<=E;z++){
            if(j.p.zone(x,z)!=1)continue;int d=j.p.dist(x,z);if(d>2)continue;
            var ground=j.w.getBlockState(at(j,x,0,z)).getBlock();
            if(!CityStreets.OPEN_GROUND.contains(ground)&&!CityStreets.ours(j.pal,ground))continue; // o piso de um prédio fica
            if(d<=1)set(j,x,0,z,Math.min(Math.abs(x),Math.abs(z))<=1&&Math.max(Math.abs(x),Math.abs(z))>=E-2?j.pal.mosaic():CityStreets.sett(j.pal,j.r.x()+x,j.r.z()+z));
            else if(CityStreets.hash(x,z,7)%23==0){set(j,x,0,z,Blocks.IRON_TRAPDOOR.getDefaultState().with(TrapdoorBlock.HALF,BlockHalf.TOP));set(j,x,-1,z,Blocks.MUD);}
            else set(j,x,0,z,CityStreets.hash(x,z,3)%7==0?j.pal.kerbAlt():j.pal.kerb());
            var up=j.w.getBlockState(at(j,x,1,z));if(up.getBlock() instanceof PlantBlock||up.isOf(Blocks.SHORT_GRASS))set(j,x,1,z,Blocks.AIR);
        }
    }

    // ---------------------------------------------------------------- detalhes: postes, margens, jardins

    private static void detailRow(Job j,int x){
        for(int z=-E;z<=E;z++){
            if(j.p.zone(x,z)!=1)continue;int d=j.p.dist(x,z);
            if(d==2&&CityStreets.hash(x,z,5)%5==0&&farFromLamps(j,x,z)){ // postes de luz no meio-fio, o braço sobre a rua
                for(var dir:Direction.Type.HORIZONTAL)if(j.p.dist(x+dir.getOffsetX(),z+dir.getOffsetZ())==1){
                    if(CityStreets.lamp(j.w,j.r,j.pal,x,z,dir)){j.lamps.add(new int[]{x,z});}break;}
            }else if(d==3){if(!furniture(j,x,z,j.p.dist(x,z)))CityStreets.verge(j.w,at(j,x,0,z),j.r.x()+x,j.r.z()+z);}
            else if(j.p.free(x,z)&&oct(x,z,E-2))garden(j,x,z);
        }
    }
    private static boolean farFromLamps(Job j,int x,int z){for(var l:j.lamps)if(Math.abs(l[0]-x)+Math.abs(l[1]-z)<11)return false;return true;}

    /** Algo numa margem vazia de vez em quando: um banco virado para a rua, barris, um bebedouro, um arbusto florido, o estandarte da cidade. */
    private static boolean furniture(Job j,int x,int z,int unused){
        var ground=at(j,x,0,z);var top=ground.up();
        if(!j.w.getBlockState(ground).isOf(Blocks.GRASS_BLOCK)||!j.w.getBlockState(top).isAir())return false;
        int h=CityStreets.hash(j.r.x()+x,j.r.z()+z,41)%36;if(h>6)return false;
        for(var near:BlockPos.iterate(top.add(-2,-1,-2),top.add(2,1,2))){var s=j.w.getBlockState(near);
            if(s.getBlock() instanceof DoorBlock||s.isOf(Blocks.DIRT_PATH)||s.isOf(Blocks.POLISHED_ANDESITE)||s.getBlock() instanceof FenceBlock||s.getBlock() instanceof StairsBlock||s.getBlock() instanceof BannerBlock)return false;}
        Direction road=null;
        for(var dir:Direction.Type.HORIZONTAL)if(isRoadSide(j,x+dir.getOffsetX(),z+dir.getOffsetZ())){road=dir;break;}
        if(road==null)return false;
        switch(h){
            case 0,1->set(j,x,1,z,benchOf(j).getDefaultState().with(StairsBlock.FACING,road.getOpposite()));
            case 2->{set(j,x,1,z,Blocks.BARREL.getDefaultState().with(BarrelBlock.FACING,Direction.UP));if(CityStreets.hash(x,z,43)%2==0)set(j,x,2,z,Blocks.BARREL.getDefaultState().with(BarrelBlock.FACING,road));}
            case 3->set(j,x,1,z,Blocks.WATER_CAULDRON.getDefaultState().with(LeveledCauldronBlock.LEVEL,3));
            case 4->set(j,x,1,z,Blocks.FLOWERING_AZALEA);
            case 5->{set(j,x,1,z,j.st.fence());var p=at(j,x,2,z);j.w.setBlockState(p,CityQuarters.standing(j.st).with(BannerBlock.ROTATION,rotation(road)),FLAGS);CityQuarters.arms(j.w,p,j.st);}
            default->{set(j,x,1,z,Blocks.HAY_BLOCK);set(j,x,2,z,Blocks.COMPOSTER);}
        }
        j.laid++;return true;
    }
    private static boolean isRoadSide(Job j,int x,int z){return j.p.zone(x,z)==1&&j.p.dist(x,z)==2;}
    private static Block benchOf(Job j){return j.r.id().equals("forjaluto")||j.r.id().equals("vidral")?Blocks.DARK_OAK_STAIRS:Blocks.SPRUCE_STAIRS;}
    private static int rotation(Direction toward){return switch(toward){case SOUTH->0;case WEST->4;case NORTH->8;default->12;};}

    /** As células que nenhuma casa ocupou: hortas com sua água, árvores de pomar, pilhas de lenha e feno, poços e prados - em lotes de 7x7. */
    private static void garden(Job j,int x,int z){
        var ground=at(j,x,0,z);
        if(!j.w.getBlockState(ground).isOf(Blocks.GRASS_BLOCK)||!j.w.getBlockState(ground.up()).isAir())return;
        int gx=Math.floorDiv(x+3,7),gz=Math.floorDiv(z+3,7),cx=gx*7,cz=gz*7,kind=CityStreets.hash(gx,gz,57+j.r.id().hashCode())%9;
        boolean plot=true;for(int dx=-3;dx<=3&&plot;dx++)for(int dz=-3;dz<=3&&plot;dz++)plot=j.p.free(cx+dx,cz+dz);
        int h=CityStreets.hash(x,z,61)%100;
        if(plot)switch(kind){
            case 0,1,2->{ // horta: fileiras de plantações, um canal de água no meio
                if(Math.abs(x-cx)==3||Math.abs(z-cz)==3){if(h<30)set(j,x,1,z,Blocks.OAK_FENCE);return;}
                if(z==cz){set(j,x,0,z,Blocks.WATER);return;}
                set(j,x,0,z,Blocks.FARMLAND.getDefaultState().with(FarmlandBlock.MOISTURE,7));
                Block crop=switch(Math.floorMod(gx*3+gz,4)){case 0->Blocks.WHEAT;case 1->Blocks.CARROTS;case 2->Blocks.POTATOES;default->Blocks.BEETROOTS;};
                var cs=crop.getDefaultState();if(crop instanceof CropBlock cb)cs=cb.withAge(Math.min(cb.getMaxAge(),2+h%6));
                set(j,x,1,z,cs);return;}
            case 3,4->{ // uma árvore de pomar no meio
                if(x==cx&&z==cz){for(int y=1;y<=4;y++)set(j,x,y,z,kind==3?Blocks.OAK_LOG:Blocks.BIRCH_LOG);
                    var leaves=(kind==3?Blocks.OAK_LEAVES:Blocks.BIRCH_LEAVES).getDefaultState().with(LeavesBlock.PERSISTENT,true);
                    for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++)for(int y=3;y<=6;y++)if(Math.abs(dx)+Math.abs(dz)+Math.abs(y-5)<=3&&!(dx==0&&dz==0&&y<=4))set(j,x+dx,y,z+dz,leaves);}
                else if(h<8)set(j,x,1,z,List.of(Blocks.POPPY,Blocks.DANDELION,Blocks.OXEYE_DAISY).get(h%3));
                return;}
            case 5->{ // um poço
                int dx=x-cx,dz=z-cz;
                if(dx==0&&dz==0){set(j,x,-1,z,Blocks.STONE_BRICKS);set(j,x,0,z,Blocks.WATER);return;}
                if(Math.abs(dx)<=1&&Math.abs(dz)<=1){set(j,x,0,z,Blocks.STONE_BRICKS);set(j,x,1,z,Blocks.STONE_BRICK_WALL);
                    if(Math.abs(dx)==1&&Math.abs(dz)==1){set(j,x,2,z,j.st.fence());set(j,x,3,z,j.st.fence());}}
                if(dx==0&&dz==0)return;
                if(Math.abs(dx)<=1&&Math.abs(dz)<=1){for(int ax=-1;ax<=1;ax++)for(int az=-1;az<=1;az++)set(j,cx+ax,4,cz+az,j.st.roofs()[0][1]);}
                else if(h<12)set(j,x,1,z,Blocks.SHORT_GRASS);
                return;}
            case 6->{ // pilhas de lenha e feno
                int dx=x-cx,dz=z-cz;
                if(dz==0&&Math.abs(dx)<=2){set(j,x,1,z,Blocks.STRIPPED_OAK_LOG.getDefaultState().with(PillarBlock.AXIS,Direction.Axis.X));if(Math.abs(dx)<=1)set(j,x,2,z,Blocks.OAK_LOG.getDefaultState().with(PillarBlock.AXIS,Direction.Axis.X));}
                else if(dz==2&&Math.abs(dx)<=1)set(j,x,1,z,Blocks.HAY_BLOCK);
                return;}
            default->{}
        }
        // Um prado.
        if(h<10)set(j,x,1,z,List.of(Blocks.POPPY,Blocks.CORNFLOWER,Blocks.AZURE_BLUET,Blocks.OXEYE_DAISY,Blocks.ALLIUM).get(h%5));
        else if(h<26)set(j,x,1,z,Blocks.SHORT_GRASS);
    }

    /** As margens da cidade velha ganham os mesmos bancos, barris e estandartes (só na grama nua). */
    private static void innerRow(Job j,int x){
        var L=CityLayout.of(j.w,j.r.id(),j.b);
        for(int z=-61;z<=61;z++){
            if(Math.abs(x)<=18&&Math.abs(z)<=18)continue;
            int dx=L.dx(x,z),dz=L.dz(x,z);
            if(dx<=2||dz<=2||(dx!=3&&dz!=3))continue;
            var ground=at(j,x,0,z);var top=ground.up();
            if(!j.w.getBlockState(ground).isOf(Blocks.GRASS_BLOCK)||!j.w.getBlockState(top).isAir())continue;
            int h=CityStreets.hash(j.r.x()+x,j.r.z()+z,47)%30;if(h>5)continue;
            boolean clear=true;for(var n:BlockPos.iterate(top.add(-2,-1,-2),top.add(2,1,2))){var s=j.w.getBlockState(n);
                if(s.getBlock() instanceof DoorBlock||s.isOf(Blocks.DIRT_PATH)||s.getBlock() instanceof FenceBlock||s.getBlock() instanceof StairsBlock||s.getBlock() instanceof BannerBlock||s.isOf(Blocks.BARREL)){clear=false;break;}}
            if(!clear)continue;
            Direction road=dx==3?(L.nsCentre(x,z)>x?Direction.EAST:Direction.WEST):(L.ewCentre(x,z)>z?Direction.SOUTH:Direction.NORTH);
            switch(h){
                case 0,1->set(j,x,1,z,benchOf(j).getDefaultState().with(StairsBlock.FACING,road.getOpposite()));
                case 2->set(j,x,1,z,Blocks.BARREL.getDefaultState().with(BarrelBlock.FACING,Direction.UP));
                case 3->set(j,x,1,z,Blocks.WATER_CAULDRON.getDefaultState().with(LeveledCauldronBlock.LEVEL,3));
                case 4->{set(j,x,1,z,j.st.fence());var p=at(j,x,2,z);j.w.setBlockState(p,CityQuarters.standing(j.st).with(BannerBlock.ROTATION,rotation(road)),FLAGS);CityQuarters.arms(j.w,p,j.st);}
                default->set(j,x,1,z,Blocks.FLOWERING_AZALEA);
            }
            j.laid++;
        }
    }

    /** Calçadas descendo dos quatro portões novos, como as antigas (CityGenerator.approaches), até encontrarem o chão. */
    private static void approaches(Job j){
        for(int[] direction:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
            if(j.p.zone(direction[0]*(E-1),direction[1]*(E-1))!=1)continue;
            var facing=direction[0]>0?Direction.WEST:direction[0]<0?Direction.EAST:direction[1]>0?Direction.NORTH:Direction.SOUTH;
            for(int n=1;n<=24;n++){
                int d=E+n,dy=-n;var center=at(j,direction[0]*d,dy,direction[1]*d);
                if(CityGenerator.meetsRoad(j.w,center.up()))break; // aqui a rampa já sobe até a estrada
                boolean grounded=j.w.getBlockState(center).isFullCube(j.w,center);
                for(int side=-2;side<=2;side++){
                    int x=direction[0]*d+direction[1]*side,z=direction[1]*d+direction[0]*side;
                    for(int h=dy+1;h<=dy+4;h++)set(j,x,h,z,Blocks.AIR);
                    set(j,x,dy,z,Blocks.STONE_BRICK_STAIRS.getDefaultState().with(StairsBlock.FACING,facing));
                    for(int h=dy-1;j.r.y()+h>=j.w.getBottomY();h--){var q=at(j,x,h,z);if(j.w.getBlockState(q).isFullCube(j.w,q))break;set(j,x,h,z,Blocks.STONE_BRICKS);}
                }
                if(grounded)break;
            }
        }
    }

    // ---------------------------------------------------------------- os marcos

    private static void site(Job j,Site s){
        var lot=s.lot();boolean alongX=lot.front().getAxis()==Direction.Axis.Z;int W=alongX?lot.w():lot.d(),D=alongX?lot.d():lot.w();
        var f=new CityQuarters.Frame(j.w,j.r,lot,W,D);var rnd=new Random(lot.seed());
        // Limpa o quarteirão e lhe dá o chão.
        for(int x=0;x<W;x++)for(int z=0;z<D;z++){for(int y=1;y<=26;y++)if(!f.get(x,y,z).isAir())f.set(x,y,z,Blocks.AIR);f.set(x,0,z,Blocks.GRASS_BLOCK);}
        switch(s.kind()){
            case "temple"->temple(j,f,W,D);
            case "market"->market(j,f,W,D,rnd);
            case "tavern"->tavern(j,f,lot,W,D);
            case "park"->park(j,f,W,D,rnd);
            default->{switch(j.r.id()){case "vidral"->glassworks(j,f,W,D,rnd);case "forjaluto"->foundry(j,f,W,D,rnd);case "mare_vela"->harbour(j,f,W,D,rnd);default->vigil(j,f,W,D);}}
        }
        Aetheria.LOGGER.info("[City] outskirts site id={} kind={} at={} {} {}x{}",j.r.id(),s.kind(),j.r.x()+lot.x(),j.r.z()+lot.z(),W,D);
    }
    private static void fill(CityQuarters.Frame f,int x0,int y0,int z0,int x1,int y1,int z1,BlockState s){for(int x=x0;x<=x1;x++)for(int y=y0;y<=y1;y++)for(int z=z0;z<=z1;z++)f.set(x,y,z,s);}
    private static void fill(CityQuarters.Frame f,int x0,int y0,int z0,int x1,int y1,int z1,Block b){fill(f,x0,y0,z0,x1,y1,z1,b.getDefaultState());}
    private static BlockState stained(DyeColor c){Block b=switch(c){case RED->Blocks.RED_STAINED_GLASS_PANE;case PURPLE->Blocks.PURPLE_STAINED_GLASS_PANE;case ORANGE->Blocks.ORANGE_STAINED_GLASS_PANE;case CYAN->Blocks.CYAN_STAINED_GLASS_PANE;
        case YELLOW->Blocks.YELLOW_STAINED_GLASS_PANE;case MAGENTA->Blocks.MAGENTA_STAINED_GLASS_PANE;case LIGHT_BLUE->Blocks.LIGHT_BLUE_STAINED_GLASS_PANE;case BLACK->Blocks.BLACK_STAINED_GLASS_PANE;default->Blocks.WHITE_STAINED_GLASS_PANE;};return b.getDefaultState();}
    private static BlockState paneX(BlockState pane,boolean alongX){return pane.with(PaneBlock.EAST,alongX).with(PaneBlock.WEST,alongX).with(PaneBlock.NORTH,!alongX).with(PaneBlock.SOUTH,!alongX);}
    private static BlockState stairs(Block b,Direction facing){return b.getDefaultState().with(StairsBlock.FACING,facing);}
    private static BlockState hanging(){return Blocks.LANTERN.getDefaultState().with(LanternBlock.HANGING,true);}
    /** Uma placa pendurada na fachada, com as duas linhas na língua da cidade. */
    private static void sign(CityQuarters.Frame f,int x,int y,int z,String a,String b){
        f.set(x,y,z,Blocks.SPRUCE_WALL_HANGING_SIGN.getDefaultState().with(WallHangingSignBlock.FACING,Direction.EAST));
        if(f.w.getBlockEntity(f.at(x,y,z)) instanceof HangingSignBlockEntity be){
            var text=be.getFrontText().withMessage(1,Text.literal(a));if(b!=null)text=text.withMessage(2,Text.literal(b));
            be.setText(text,true);be.setText(text,false);be.setWaxed(true);be.markDirty();}
    }
    /** Uma empena sobre x0..x1, com a cumeeira indo da frente (z0) até os fundos (z1) e as pontas fechadas com `end`. */
    private static void gable(CityQuarters.Frame f,Block[] roof,BlockState end,int x0,int x1,int z0,int z1,int y0){
        int half=(x1-x0+2)/2;
        for(int i=0;i<=half;i++){int y=y0+i,l=x0-1+i,r=x1+1-i;
            for(int z=z0-1;z<=z1+1;z++){
                if(l<r){f.set(l,y,z,stairs(roof[0],Direction.EAST));f.set(r,y,z,stairs(roof[0],Direction.WEST));}
                else if(l==r){f.set(l,y,z,roof[2].getDefaultState());f.set(l,y+1,z,roof[1].getDefaultState());}
                if(z==z0||z==z1)for(int x=l+1;x<r;x++)f.set(x,y,z,end);
            }
        }
    }
    private static void tree(CityQuarters.Frame f,int x,int z,Block log,Block leaves,int h){
        for(int y=1;y<=h;y++)f.set(x,y,z,log);var l=leaves.getDefaultState().with(LeavesBlock.PERSISTENT,true);
        for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++)for(int y=h-1;y<=h+2;y++)if(Math.abs(dx)+Math.abs(dz)+Math.abs(y-h)<=3&&!(dx==0&&dz==0&&y<=h)&&f.get(x+dx,y,z+dz).isAir())f.set(x+dx,y,z+dz,l);
    }
    private static void lampPost(CityQuarters.Frame f,Block fence,int x,int z){for(int y=1;y<=3;y++)f.set(x,y,z,fence);f.set(x,4,z,Blocks.LANTERN);}

    /** O templo: uma nave de pedra com vitrais na cor da cidade, bancos, um altar com velas e um campanário sobre a porta. */
    private static void temple(Job j,CityQuarters.Frame f,int W,int D){
        var st=j.st;int ox=(W-17)/2,x1=ox+16,z1=D-1,door=ox+8;
        var wall=st.base().getDefaultState();var pilaster=st.baseAlt().getDefaultState();var glass=stained(st.color());
        for(int x=ox;x<=x1;x++)for(int z=0;z<=z1;z++){
            boolean edge=x==ox||x==x1||z==0||z==z1;
            f.set(x,0,z,(x+z)%2==0?Blocks.POLISHED_ANDESITE:st.baseAlt());
            if(!edge)continue;
            boolean post=(x==ox||x==x1)&&z%4==0||(z==0||z==z1)&&(x-ox)%4==0;
            for(int y=1;y<=7;y++){
                boolean side=(x==ox||x==x1)&&z%4==2&&y>=2&&y<=5,back=z==z1&&(x-ox)%4==2&&y>=2&&y<=5;
                f.set(x,y,z,side?paneX(glass,false):back?paneX(glass,true):post?pilaster:wall);
            }
        }
        fill(f,ox+1,8,1,x1-1,8,z1-1,st.floor());                 // o teto
        gable(f,st.roofs()[0],wall,ox,x1,0,z1,8);
        // A porta, com uma rosácea acima.
        fill(f,door-1,1,0,door+1,3,0,Blocks.AIR);
        f.set(door-1,1,0,st.door().getDefaultState().with(DoorBlock.FACING,Direction.NORTH).with(DoorBlock.HALF,DoubleBlockHalf.LOWER).with(DoorBlock.HINGE,DoorHinge.LEFT));
        f.set(door-1,2,0,st.door().getDefaultState().with(DoorBlock.FACING,Direction.NORTH).with(DoorBlock.HALF,DoubleBlockHalf.UPPER).with(DoorBlock.HINGE,DoorHinge.LEFT));
        f.set(door+1,1,0,st.door().getDefaultState().with(DoorBlock.FACING,Direction.NORTH).with(DoorBlock.HALF,DoubleBlockHalf.LOWER).with(DoorBlock.HINGE,DoorHinge.RIGHT));
        f.set(door+1,2,0,st.door().getDefaultState().with(DoorBlock.FACING,Direction.NORTH).with(DoorBlock.HALF,DoubleBlockHalf.UPPER).with(DoorBlock.HINGE,DoorHinge.RIGHT));
        for(int x=door-1;x<=door+1;x++)for(int y=5;y<=7;y++)f.set(x,y,0,Math.abs(x-door)+Math.abs(y-6)<=1?paneX(glass,true):wall);
        // Bancos voltados para o altar, um tapete no corredor, o altar, estandartes e lâmpadas.
        for(int z=3;z<=z1-5;z+=2)for(int x=ox+2;x<=x1-2;x++)if(Math.abs(x-door)>1)f.set(x,1,z,stairs(benchOf(j),Direction.NORTH));
        for(int z=1;z<=z1-3;z++)f.set(door,1,z,st.carpet());
        fill(f,door-2,1,z1-2,door+2,1,z1-2,pilaster);
        f.set(door-2,2,z1-2,Blocks.CANDLE.getDefaultState().with(CandleBlock.CANDLES,3).with(CandleBlock.LIT,true));
        f.set(door+2,2,z1-2,Blocks.CANDLE.getDefaultState().with(CandleBlock.CANDLES,3).with(CandleBlock.LIT,true));
        f.set(door,2,z1-2,Blocks.AMETHYST_CLUSTER);
        f.set(door,1,z1-4,Blocks.LECTERN.getDefaultState().with(LecternBlock.FACING,Direction.NORTH));
        for(int x:new int[]{door-5,door+5}){var p=f.at(x,5,z1-1);CityQuarters.banner(j.w,p,st,f.dir(Direction.NORTH));}
        for(int z=4;z<z1;z+=5)f.set(door,7,z,hanging());
        // O campanário sobre a porta: uma torre de pedra acima do telhado, arcos abertos e um sino, uma cobertura íngreme.
        int bx0=door-2,bx1=door+2,bz0=0,bz1=4;
        for(int x=bx0;x<=bx1;x++)for(int z=bz0;z<=bz1;z++)for(int y=8;y<=22;y++){
            boolean edge=x==bx0||x==bx1||z==bz0||z==bz1;
            if(!edge){f.set(x,y,z,y==17?st.floor().getDefaultState():Blocks.AIR.getDefaultState());continue;}
            boolean arch=y>=18&&y<=20&&(x==door||z==2);
            f.set(x,y,z,arch?Blocks.AIR.getDefaultState():(x==bx0||x==bx1)&&(z==bz0||z==bz1)?pilaster:wall);
        }
        f.set(door,18,2,Blocks.BELL);
        for(int i=0;i<=3;i++){int y=23+i,l=bx0-1+i,r=bx1+1-i;
            for(int x=l;x<=r;x++)for(int z=bz0-1+i;z<=bz1+1-i;z++){
                if(x!=l&&x!=r&&z!=bz0-1+i&&z!=bz1+1-i)continue;
                var face=x==l?Direction.EAST:x==r?Direction.WEST:z==bz0-1+i?Direction.SOUTH:Direction.NORTH;
                f.set(x,y,z,l==r?st.roofs()[0][2].getDefaultState():stairs(st.roofs()[0][0],face));}}
        f.set(door,27,2,Blocks.LIGHTNING_ROD);
        // O adro: teixos e bancos dos dois lados, um caminho de pedra até a porta.
        for(int x:new int[]{ox/2,W-1-ox/2})for(int z:new int[]{4,12}){if(x>=1&&x<=W-2)tree(f,x,z,Blocks.SPRUCE_LOG,Blocks.SPRUCE_LEAVES,5);}
        for(int z=2;z<=D-3;z+=4){if(ox>=4){f.set(ox-2,1,z,stairs(benchOf(j),Direction.WEST));f.set(x1+2,1,z,stairs(benchOf(j),Direction.EAST));}}
        f.set(door,0,-1,Blocks.POLISHED_ANDESITE);
        sign(f,door-3,4,-1,"Templo",CityStreetLife.cityName(j.r.id()));
    }

    /** Onde ficam os vendedores de um mercado: atrás do balcão de cada banca (referencial local de um mercado W x D). */
    static List<int[]> stallSpots(int W,int D){
        var out=new ArrayList<int[]>();
        for(int x=2;x+2<W-2;x+=6)out.add(new int[]{x+1,D-2});
        for(int z=4;z+2<D-4;z+=5){out.add(new int[]{1,z+1});out.add(new int[]{W-2,z+1});}
        return out;
    }
    /** A praça do mercado: calçada, um poço coberto no meio, bancas sob toldos listrados em três lados, bancos e lâmpadas. */
    private static void market(Job j,CityQuarters.Frame f,int W,int D,Random rnd){
        var st=j.st;
        for(int x=0;x<W;x++)for(int z=0;z<D;z++)f.set(x,0,z,CityStreets.sett(j.pal,x*3+7,z*3+11).getDefaultState());
        int cx=W/2,cz=D/2;
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
            if(dx==0&&dz==0){f.set(cx,-1,cz,Blocks.STONE_BRICKS);f.set(cx,0,cz,Blocks.WATER);continue;}
            f.set(cx+dx,0,cz+dz,Blocks.STONE_BRICKS);f.set(cx+dx,1,cz+dz,Blocks.STONE_BRICK_WALL);
            if(dx!=0&&dz!=0){f.set(cx+dx,2,cz+dz,st.fence());f.set(cx+dx,3,cz+dz,st.fence());}
            f.set(cx+dx,4,cz+dz,st.roofs()[0][1]);}
        f.set(cx,4,cz,st.roofs()[0][2]);f.set(cx,3,cz,hanging());
        for(var d:Direction.Type.HORIZONTAL){int bx=cx+d.getOffsetX()*3,bz=cz+d.getOffsetZ()*3;f.set(bx,1,bz,stairs(benchOf(j),d));}
        // Bancas: um balcão de mercadorias, postes, um toldo listrado; o vendedor fica atrás (stallSpots).
        Block[] goods={Blocks.HAY_BLOCK,Blocks.MELON,Blocks.PUMPKIN,Blocks.BARREL,Blocks.COMPOSTER,Blocks.DECORATED_POT,Blocks.BEE_NEST,Blocks.CAULDRON,Blocks.DRIED_KELP_BLOCK,Blocks.CARVED_PUMPKIN};
        var awnA=CityQuarters.wool(st.color()).getBlock();var awnB=Blocks.WHITE_WOOL;
        for(var spot:stallSpots(W,D)){
            int kx=spot[0],kz=spot[1];
            // As células do balcão ficam um passo à frente do vendedor, na direção da praça.
            int ix=kx==1?1:kx==W-2?-1:0,iz=ix==0?-1:0;
            for(int a=-1;a<=1;a++){int ax=ix==0?kx+a:kx+ix,az=ix==0?kz+iz:kz+a;
                f.set(ax,1,az,goods[rnd.nextInt(goods.length)]);
                for(int b=0;b<=1;b++){int wx=ax-ix*b,wz=az-iz*b;f.set(wx,3,wz,(a+b)%2==0?awnA:awnB);}}
            int px=ix==0?kx-1:kx,pz=ix==0?kz:kz-1,qx=ix==0?kx+1:kx,qz=ix==0?kz:kz+1;
            f.set(px,1,pz,st.fence());f.set(px,2,pz,st.fence());f.set(qx,1,qz,st.fence());f.set(qx,2,qz,st.fence());
        }
        lampPost(f,st.fence(),1,1);lampPost(f,st.fence(),W-2,1);lampPost(f,st.fence(),1,D-1);lampPost(f,st.fence(),W-2,D-1);
        // Uma carroça deixada na entrada e os estandartes da cidade de cada lado dela.
        f.set(4,1,2,Blocks.HAY_BLOCK);f.set(5,1,2,Blocks.BARREL.getDefaultState().with(BarrelBlock.FACING,Direction.UP));
        f.set(4,1,1,Blocks.DARK_OAK_TRAPDOOR.getDefaultState().with(TrapdoorBlock.FACING,Direction.NORTH).with(TrapdoorBlock.OPEN,true));
        f.set(5,1,1,Blocks.DARK_OAK_TRAPDOOR.getDefaultState().with(TrapdoorBlock.FACING,Direction.NORTH).with(TrapdoorBlock.OPEN,true));
        f.set(6,1,2,st.fence());
        for(int x:new int[]{cx-4,cx+4}){f.set(x,1,0,st.fence());var p=f.at(x,2,0);j.w.setBlockState(p,CityQuarters.standing(st).with(BannerBlock.ROTATION,rotation(f.dir(Direction.NORTH))),FLAGS);CityQuarters.arms(j.w,p,st);}
        f.set(cx-2,1,0,st.fence());sign(f,cx-2,3,-1,"Mercado",CityStreetLife.cityName(j.r.id()));
    }

    /** A estalagem (um sobrado grande com a taverna embaixo) e seu jardim de cerveja: mesas, lanternas em postes, barris, uma cerca viva. */
    private static void tavern(Job j,CityQuarters.Frame f,CityQuarters.Lot lot,int W,int D){
        // A estalagem ocupa os 13 x 11 da esquerda do quarteirão: seus cantos no mundo vêm do referencial.
        var a=f.at(0,0,0);var c=f.at(12,0,10);
        int minX=Math.min(a.getX(),c.getX())-j.r.x(),minZ=Math.min(a.getZ(),c.getZ())-j.r.z();
        var inn=new CityQuarters.Lot(minX,minZ,Math.abs(a.getX()-c.getX())+1,Math.abs(a.getZ()-c.getZ())+1,lot.front(),0,lot.seed()^0x7AB3L);
        CityQuarters.house(j.w,j.r,j.st,inn,CityQuarters.Trade.TAVERN);
        var hedge=Blocks.OAK_LEAVES.getDefaultState().with(LeavesBlock.PERSISTENT,true);
        for(int x=14;x<W;x++)for(int z=0;z<D;z++){
            boolean edge=x==W-1||z==D-1||x==14&&z>11;
            if(edge&&!(z==0))f.set(x,1,z,hedge);
            else f.set(x,0,z,(x+z)%5==0?Blocks.COARSE_DIRT:Blocks.GRASS_BLOCK);
        }
        for(int x=1;x<14;x++)for(int z=12;z<D;z++)if(z==D-1||x==1)f.set(x,1,z,hedge);
        for(int x=17;x<=W-4;x+=5)for(int z=3;z<=D-4;z+=5)CityQuarters.table(f,x,z,Blocks.CANDLE.getDefaultState().with(CandleBlock.CANDLES,2).with(CandleBlock.LIT,true));
        for(int x=4;x<=10;x+=6)CityQuarters.table(f,x,15,Blocks.FLOWER_POT.getDefaultState());
        for(int x=15;x<W-1;x+=6){lampPost(f,j.st.fence(),x,1);lampPost(f,j.st.fence(),x,D-2);}
        for(int z=2;z<D-2;z+=3)f.set(W-2,1,z,Blocks.BARREL.getDefaultState().with(BarrelBlock.FACING,Direction.WEST));
        f.set(W-2,1,D/2,Blocks.SMOKER.getDefaultState().with(AbstractFurnaceBlock.FACING,Direction.WEST));
        f.set(15,0,0,Blocks.COBBLESTONE);sign(f,15,3,-1,"Jardim da","Estalagem");f.set(15,1,0,j.st.fence());f.set(15,2,0,j.st.fence());
    }

    /** O parque: caminhos de cascalho que se cruzam numa fonte, árvores, canteiros de flores, bancos e lâmpadas. */
    private static void park(Job j,CityQuarters.Frame f,int W,int D,Random rnd){
        int cx=W/2,cz=D/2;
        for(int x=0;x<W;x++)for(int z=0;z<D;z++){
            boolean walk=Math.abs(x-cx)<=1||Math.abs(z-cz)<=1;
            f.set(x,0,z,walk?(rnd.nextInt(6)==0?Blocks.COARSE_DIRT:Blocks.GRAVEL):Blocks.GRASS_BLOCK);
            if(!walk&&rnd.nextInt(7)==0)f.set(x,1,z,List.of(Blocks.POPPY,Blocks.CORNFLOWER,Blocks.LILY_OF_THE_VALLEY,Blocks.AZURE_BLUET,Blocks.ALLIUM,Blocks.PINK_TULIP).get(rnd.nextInt(6)));
            else if(!walk&&rnd.nextInt(5)==0)f.set(x,1,z,Blocks.SHORT_GRASS);
        }
        for(int dx=-3;dx<=3;dx++)for(int dz=-3;dz<=3;dz++){
            boolean rim=Math.max(Math.abs(dx),Math.abs(dz))==3;
            f.set(cx+dx,1,cz+dz,Blocks.AIR);
            if(rim){f.set(cx+dx,0,cz+dz,Blocks.STONE_BRICKS);f.set(cx+dx,1,cz+dz,Blocks.STONE_BRICK_SLAB);}
            else{f.set(cx+dx,-1,cz+dz,Blocks.STONE_BRICKS);f.set(cx+dx,0,cz+dz,Blocks.WATER);}
        }
        f.set(cx,0,cz,j.st.baseAlt());f.set(cx,1,cz,j.st.baseAlt());f.set(cx,2,cz,Blocks.LANTERN);
        f.set(cx+1,1,cz+1,Blocks.LILY_PAD);f.set(cx-1,1,cz-2,Blocks.LILY_PAD);
        for(int[] t:new int[][]{{3,3},{W-4,3},{3,D-4},{W-4,D-4},{cx-8,3},{cx+8,D-4}}){if(t[0]>=2&&t[0]<=W-3)tree(f,t[0],t[1],j.r.id().equals("vidral")?Blocks.BIRCH_LOG:Blocks.OAK_LOG,j.r.id().equals("vidral")?Blocks.BIRCH_LEAVES:Blocks.OAK_LEAVES,4+rnd.nextInt(2));}
        for(int k:new int[]{-6,6}){f.set(cx+k,1,cz-2,stairs(benchOf(j),Direction.NORTH));f.set(cx+k,1,cz+2,stairs(benchOf(j),Direction.SOUTH));
            f.set(cx-2,1,cz+(k>0?5:-5),stairs(benchOf(j),Direction.WEST));f.set(cx+2,1,cz+(k>0?5:-5),stairs(benchOf(j),Direction.EAST));}
        lampPost(f,j.st.fence(),cx-2,cz-4);lampPost(f,j.st.fence(),cx+2,cz+4);lampPost(f,j.st.fence(),cx-6,cz+2);lampPost(f,j.st.fence(),cx+6,cz-2);
        f.set(cx-2,1,0,j.st.fence());f.set(cx-2,2,0,j.st.fence());sign(f,cx-2,3,-1,"Jardim",CityStreetLife.cityName(j.r.id()));
    }

    /** Limiar: a Torre da Vigília, com um fogo sempre aceso no alto para os viajantes, numa pracinha de estandartes. */
    private static void vigil(Job j,CityQuarters.Frame f,int W,int D){
        var st=j.st;int cx=W/2,cz=D/2+1,h=22;
        for(int x=0;x<W;x++)for(int z=0;z<D;z++)f.set(x,0,z,CityStreets.sett(j.pal,x*5+3,z*5+1).getDefaultState());
        for(int dx=-3;dx<=3;dx++)for(int dz=-3;dz<=3;dz++)for(int y=1;y<=h;y++){
            boolean edge=Math.abs(dx)==3||Math.abs(dz)==3,corner=Math.abs(dx)==3&&Math.abs(dz)==3;
            if(!edge){f.set(cx+dx,y,cz+dz,y%6==0?st.floor().getDefaultState():Blocks.AIR.getDefaultState());continue;}
            boolean window=y%6==3&&(dx==0||dz==0);
            f.set(cx+dx,y,cz+dz,window?paneX(Blocks.GLASS_PANE.getDefaultState(),Math.abs(dz)==3):corner?Blocks.STONE_BRICKS.getDefaultState():st.base().getDefaultState());
        }
        for(int y=1;y<h;y++)f.set(cx+2,y,cz+2,Blocks.LADDER.getDefaultState().with(LadderBlock.FACING,Direction.NORTH));
        for(int y=6;y<h;y+=6)f.set(cx+2,y,cz+2,Blocks.LADDER.getDefaultState().with(LadderBlock.FACING,Direction.NORTH));
        fill(f,cx,1,cz-3,cx,2,cz-3,Blocks.AIR);
        f.set(cx,1,cz-3,st.door().getDefaultState().with(DoorBlock.FACING,Direction.NORTH).with(DoorBlock.HALF,DoubleBlockHalf.LOWER));
        f.set(cx,2,cz-3,st.door().getDefaultState().with(DoorBlock.FACING,Direction.NORTH).with(DoorBlock.HALF,DoubleBlockHalf.UPPER));
        // O alto: piso de pedra, ameias, o fogo de vigia e quatro lanternas.
        for(int dx=-4;dx<=4;dx++)for(int dz=-4;dz<=4;dz++){f.set(cx+dx,h,cz+dz,Blocks.STONE_BRICKS);if(Math.max(Math.abs(dx),Math.abs(dz))==4&&(dx+dz)%2==0)f.set(cx+dx,h+1,cz+dz,Blocks.STONE_BRICK_WALL);}
        f.set(cx+2,h,cz+2,Blocks.LADDER.getDefaultState().with(LadderBlock.FACING,Direction.NORTH));
        f.set(cx,h+1,cz,Blocks.CAMPFIRE.getDefaultState().with(CampfireBlock.SIGNAL_FIRE,true));
        for(int[] c:new int[][]{{-3,-3},{3,-3},{-3,3},{3,3}}){f.set(cx+c[0],h+1,cz+c[1],Blocks.STONE_BRICK_WALL);f.set(cx+c[0],h+2,cz+c[1],Blocks.LANTERN);}
        CityQuarters.banner(j.w,f.at(cx,h-3,cz-4),st,f.dir(Direction.NORTH));
        for(int[] p:new int[][]{{2,2},{W-3,2},{2,D-2},{W-3,D-2}}){f.set(p[0],1,p[1],st.fence());var q=f.at(p[0],2,p[1]);j.w.setBlockState(q,CityQuarters.standing(st).with(BannerBlock.ROTATION,rotation(f.dir(Direction.NORTH))),FLAGS);CityQuarters.arms(j.w,q,st);}
        for(int x=cx-6;x<=cx+6;x+=12)for(int z=cz-2;z<=cz+2;z+=2)f.set(x,1,z,stairs(benchOf(j),x<cx?Direction.WEST:Direction.EAST));
        lampPost(f,st.fence(),cx-4,1);lampPost(f,st.fence(),cx+4,1);
        f.set(cx-2,1,0,st.fence());f.set(cx-2,2,0,st.fence());sign(f,cx-2,3,-1,"Torre da","Vigília");
    }

    /** Um galpão (paredes, teto e empena) compartilhado pelas oficinas. */
    private static void hall(CityQuarters.Frame f,CityQuarters.Style st,int x0,int x1,int z0,int z1,int h,BlockState wall,BlockState post,BlockState window){
        for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++){
            boolean edge=x==x0||x==x1||z==z0||z==z1;f.set(x,0,z,st.floor());
            if(!edge)continue;
            boolean corner=(x==x0||x==x1)&&(z==z0||z==z1),pier=corner||(x==x0||x==x1)&&(z-z0)%4==0||(z==z0||z==z1)&&(x-x0)%4==0;
            for(int y=1;y<=h;y++){boolean win=!pier&&y>=2&&y<=h-1;f.set(x,y,z,pier?post:win?paneX(window,z==z0||z==z1):wall);}
        }
        fill(f,x0+1,h+1,z0+1,x1-1,h+1,z1-1,st.floor());
        gable(f,st.roofs()[0],wall,x0,x1,z0,z1,h+1);
        int door=(x0+x1)/2;fill(f,door-1,1,z0,door+1,3,z0,Blocks.AIR);
        for(int z=z0+2;z<z1;z+=4)f.set(door,h,z,hanging());
    }

    /** Vidral: a vidraria, paredes de vitral de todas as cores, fornos com suas chaminés, vidro exposto para venda. */
    private static void glassworks(Job j,CityQuarters.Frame f,int W,int D,Random rnd){
        var st=j.st;int x0=(W-21)/2,x1=x0+20,z1=D-3;
        hall(f,st,x0,x1,0,z1,6,Blocks.TUFF_BRICKS.getDefaultState(),Blocks.POLISHED_TUFF.getDefaultState(),Blocks.PURPLE_STAINED_GLASS_PANE.getDefaultState());
        DyeColor[] colours={DyeColor.PURPLE,DyeColor.MAGENTA,DyeColor.LIGHT_BLUE,DyeColor.WHITE,DyeColor.CYAN};
        for(int x=x0+1;x<x1;x++)for(int y=2;y<=5;y++)if(f.get(x,y,0).getBlock() instanceof PaneBlock)f.set(x,y,0,paneX(stained(colours[Math.floorMod(x+y,colours.length)]),true));
        for(int k=0;k<3;k++){int kx=x0+4+k*6;
            f.set(kx,1,z1-1,Blocks.BLAST_FURNACE.getDefaultState().with(AbstractFurnaceBlock.FACING,Direction.NORTH).with(AbstractFurnaceBlock.LIT,true));
            for(int y=2;y<=19;y++)f.set(kx,y,z1-1,y<=6?Blocks.TUFF_BRICKS.getDefaultState():Blocks.POLISHED_TUFF.getDefaultState()); // longe da cumeeira
            f.set(kx,20,z1-1,Blocks.CAMPFIRE.getDefaultState().with(CampfireBlock.SIGNAL_FIRE,false));
            f.set(kx+1,1,z1-1,Blocks.CRAFTING_TABLE);f.set(kx-1,1,z1-1,Blocks.CAULDRON);
        }
        for(int x=x0+3;x<=x1-3;x+=4){f.set(x,1,z1/2,Blocks.TUFF_BRICK_SLAB);f.set(x,2,z1/2,rnd.nextBoolean()?Blocks.AMETHYST_CLUSTER:Blocks.TINTED_GLASS);}
        // Prateleiras de vidro colorido do lado de fora da porta, uma lâmpada de vidro de cada lado.
        for(int x=0;x<W;x++)for(int z=z1+1;z<D;z++)f.set(x,0,z,Blocks.GRASS_BLOCK);
        for(int x=x0-3;x<=x0-1;x++)for(int y=1;y<=2;y++)if(x>=0)f.set(x,y,2,List.of(Blocks.PURPLE_STAINED_GLASS,Blocks.MAGENTA_STAINED_GLASS,Blocks.LIGHT_BLUE_STAINED_GLASS).get(Math.floorMod(x+y,3)));
        for(int x=x1+1;x<=x1+3;x++)for(int y=1;y<=2;y++)if(x<W)f.set(x,y,2,List.of(Blocks.WHITE_STAINED_GLASS,Blocks.CYAN_STAINED_GLASS,Blocks.PURPLE_STAINED_GLASS).get(Math.floorMod(x+y,3)));
        lampPost(f,st.fence(),Math.max(0,x0-2),5);lampPost(f,st.fence(),Math.min(W-1,x1+2),5);
        sign(f,(x0+x1)/2-3,4,-1,"Vidraria",CityStreetLife.cityName(j.r.id()));
    }

    /** Forjaluto: a fundição, um galpão aberto de blackstone sobre altos-fornos e cadinhos de lava, duas chaminés altas fumegando. */
    private static void foundry(Job j,CityQuarters.Frame f,int W,int D,Random rnd){
        var st=j.st;int x0=(W-23)/2,x1=x0+22,z1=D-3;
        for(int x=x0;x<=x1;x++)for(int z=0;z<=z1;z++){
            f.set(x,0,z,(x+z)%3==0?Blocks.POLISHED_BLACKSTONE_BRICKS:Blocks.COBBLED_DEEPSLATE);
            boolean pier=(x==x0||x==x1||(x-x0)%4==0)&&(z==0||z==z1||z%4==0)&&(x==x0||x==x1||z==0||z==z1);
            if(pier)for(int y=1;y<=6;y++)f.set(x,y,z,Blocks.POLISHED_BLACKSTONE);
        }
        fill(f,x0,7,0,x1,7,z1,Blocks.DARK_OAK_PLANKS);
        gable(f,st.roofs()[0],Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState(),x0,x1,0,z1,8);
        for(int k=0;k<3;k++){int kx=x0+5+k*6;
            f.set(kx,1,z1-1,Blocks.BLAST_FURNACE.getDefaultState().with(AbstractFurnaceBlock.FACING,Direction.NORTH).with(AbstractFurnaceBlock.LIT,true));
            f.set(kx-1,1,z1-1,Blocks.LAVA_CAULDRON);f.set(kx+1,1,z1-1,Blocks.ANVIL);
            f.set(kx,1,z1-4,Blocks.GRINDSTONE);f.set(kx+1,1,z1-4,Blocks.SMITHING_TABLE);
            f.set(kx,6,z1/2,hanging());
        }
        for(int x=x0+2;x<=x1-2;x+=5){f.set(x,1,2,Blocks.COAL_BLOCK);f.set(x+1,1,2,Blocks.COAL_BLOCK);f.set(x,2,2,Blocks.COAL_BLOCK);f.set(x+2,1,2,Blocks.IRON_BLOCK);}
        for(int z=1;z<z1;z++)f.set(x0+1,1,z,Blocks.RAIL);
        for(int x:new int[]{x0+2,x1-2}){for(int y=1;y<=18;y++){f.set(x,y,z1+1,Blocks.BRICKS);f.set(x+1,y,z1+1,Blocks.BRICKS);}
            f.set(x,19,z1+1,Blocks.CAMPFIRE.getDefaultState().with(CampfireBlock.SIGNAL_FIRE,true));f.set(x+1,19,z1+1,Blocks.CAMPFIRE.getDefaultState().with(CampfireBlock.SIGNAL_FIRE,false));}
        lampPost(f,Blocks.DARK_OAK_FENCE,Math.max(0,x0-2),1);lampPost(f,Blocks.DARK_OAK_FENCE,Math.min(W-1,x1+2),1);
        sign(f,(x0+x1)/2-3,4,-1,"Fundição",CityStreetLife.cityName(j.r.id()));
    }

    /** Maré-Vela: o farol em branco e cores do mar, e ao lado o mercado de peixe sob toldos de lona de vela. */
    private static void harbour(Job j,CityQuarters.Frame f,int W,int D,Random rnd){
        var st=j.st;int cx=4,cz=D/2,h=24;
        for(int x=0;x<W;x++)for(int z=0;z<D;z++)f.set(x,0,z,(x+z)%4==0?Blocks.SPRUCE_PLANKS:CityStreets.sett(j.pal,x*7+1,z*7+5));
        for(int dx=-3;dx<=3;dx++)for(int dz=-3;dz<=3;dz++){
            double d=Math.hypot(dx,dz);if(d>3.5)continue;boolean shell=d>2.5;
            for(int y=1;y<=h;y++)f.set(cx+dx,y,cz+dz,shell?((y/3)%2==0?Blocks.WHITE_TERRACOTTA:Blocks.CYAN_TERRACOTTA).getDefaultState():Blocks.AIR.getDefaultState());
            f.set(cx+dx,h+1,cz+dz,Blocks.SMOOTH_STONE);}
        for(int y=1;y<=h;y++)f.set(cx,y,cz,Blocks.LADDER.getDefaultState().with(LadderBlock.FACING,Direction.NORTH));
        // A escada sobe por uma coluna branca no meio da torre; uma porta do lado da rua.
        for(int y=1;y<=h;y++)f.set(cx,y,cz+1,Blocks.WHITE_TERRACOTTA);
        f.set(cx,1,cz-3,Blocks.AIR);f.set(cx,2,cz-3,Blocks.AIR);f.set(cx,1,cz-2,Blocks.AIR);f.set(cx,2,cz-2,Blocks.AIR);
        for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){if(Math.hypot(dx,dz)>2.5)continue;boolean ring=Math.hypot(dx,dz)>1.5;
            f.set(cx+dx,h+2,cz+dz,ring?Blocks.GLASS.getDefaultState():Blocks.SEA_LANTERN.getDefaultState());f.set(cx+dx,h+3,cz+dz,ring?Blocks.GLASS.getDefaultState():Blocks.SEA_LANTERN.getDefaultState());
            f.set(cx+dx,h+4,cz+dz,Blocks.DARK_PRISMARINE_SLAB.getDefaultState());}
        f.set(cx,h+5,cz,Blocks.LIGHTNING_ROD);
        // O mercado de peixe: três bancas sob lona branca de vela, barris, tinas d'água, algas secando em varais.
        for(int i=0;i<3;i++){int kx=W-6-i*5,kz=D-3;
            for(int a=-1;a<=1;a++){f.set(kx+a,1,kz-1,i==1&&a==0?Blocks.WATER_CAULDRON.getDefaultState().with(LeveledCauldronBlock.LEVEL,3):Blocks.BARREL.getDefaultState().with(BarrelBlock.FACING,Direction.UP));
                for(int b=-1;b<=0;b++)f.set(kx+a,3,kz+b,(a+b)%2==0?Blocks.WHITE_WOOL:Blocks.CYAN_WOOL);}
            f.set(kx-1,1,kz,st.fence());f.set(kx-1,2,kz,st.fence());f.set(kx+1,1,kz,st.fence());f.set(kx+1,2,kz,st.fence());}
        for(int x=12;x<=W-4;x+=4){f.set(x,1,4,Blocks.SPRUCE_FENCE);f.set(x,2,4,Blocks.SPRUCE_FENCE);f.set(x,3,4,Blocks.DRIED_KELP_BLOCK);f.set(x+1,1,4,Blocks.DRIED_KELP_BLOCK);}
        f.set(10,1,2,Blocks.WATER_CAULDRON.getDefaultState().with(LeveledCauldronBlock.LEVEL,3));f.set(11,1,2,Blocks.BARREL.getDefaultState().with(BarrelBlock.FACING,Direction.UP));
        lampPost(f,st.fence(),9,1);lampPost(f,st.fence(),W-2,1);
        f.set(9,0,0,Blocks.SPRUCE_PLANKS);sign(f,10,3,-1,"Farol e","Peixaria");f.set(10,1,0,st.fence());f.set(10,2,0,st.fence());
    }

    /** Deslocamentos das bancas, locais e cruzamentos de uma cidade expandida (vazio para uma ainda não expandida). */
    static List<int[]> stalls(ServerWorld w,CityRegion r){return expanded(r)?plan(w,r).stalls:List.of();}
    static List<int[]> spots(ServerWorld w,CityRegion r){return expanded(r)?plan(w,r).spots:List.of();}
    static List<int[]> waypoints(ServerWorld w,CityRegion r){return expanded(r)?plan(w,r).waypoints:List.of();}
    private CityOutskirts(){}
}
