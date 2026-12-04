package com.aetheria.city;

import com.aetheria.Aetheria;
import com.aetheria.entity.CitizenEntity;
import com.aetheria.entity.ModEntities;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.*;
import net.minecraft.block.enums.BlockHalf;
import net.minecraft.block.enums.DoorHinge;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import java.util.*;
import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/**
 * As torres de vigia das cidades e os arqueiros nelas. Toda torre de muralha, de portão e de canto termina numa plataforma
 * de combate aberta: piso de tábuas, parapeito ameado (merlões com capa, uma laje de pedra em cada ameia), quatro postes sustentando
 * o telhado cônico sobre o adarve, uma lanterna numa corrente embaixo dele, e uma escada de mão e um alçapão subindo por dentro (uma porta
 * na base onde o chão ao lado da torre é aberto). Torres construídas antes das plataformas as recebem uma vez, uma torre
 * por tick, quando um jogador passa por perto pela primeira vez. As torres de portão e de canto mais externas são guarnecidas por arqueiros sentinelas
 * (CitizenEntity.station, entity/SentinelWatch) que ficam na sua plataforma, olham em volta e atiram nos monstros a até
 * {@link #REACH} blocos das muralhas; uma sentinela caída é substituída na próxima passada da vida nas ruas, uma ou duas por vez.
 */
public final class CityDefense {
    /** Incrementado quando a plataforma muda: torres mais antigas são reconstruídas com ela uma vez. */
    public static final int VERSION=1;
    static final int FLAGS=Block.NOTIFY_LISTENERS|Block.SKIP_DROPS|Block.FORCE_STATE;
    /** Até onde, além das muralhas, as sentinelas atiram. */
    public static final double REACH=32;
    public static final String SENTINEL_TAG="aetheria_sentinel",ARROW_TAG="aetheria_watch_arrow";
    /** Uma torre: deslocamento do centro em relação ao centro da cidade, raio, altura do piso da plataforma sobre o piso da cidade e se um arqueiro a ocupa. */
    public record Tower(int x,int z,int rad,int height,boolean manned){}
    /** Do que a plataforma é feita: pedra do merlão e sua capa, a laje da ameia, as escadas e a ponta do telhado, os postes, um remate dourado. */
    record Look(BlockState shell,BlockState cap,BlockState slab,Block stairs,BlockState tip,BlockState post,boolean crown){}
    static final Look CITY=new Look(Blocks.DEEPSLATE_BRICKS.getDefaultState(),Blocks.DEEPSLATE_BRICK_WALL.getDefaultState(),Blocks.DEEPSLATE_BRICK_SLAB.getDefaultState(),null,null,Blocks.SPRUCE_FENCE.getDefaultState(),false);
    static final Look CAPITAL=new Look(Blocks.STONE_BRICKS.getDefaultState(),Blocks.STONE_BRICK_WALL.getDefaultState(),Blocks.STONE_BRICK_SLAB.getDefaultState(),Blocks.DARK_PRISMARINE_STAIRS,Blocks.DARK_PRISMARINE.getDefaultState(),Blocks.DARK_OAK_FENCE.getDefaultState(),true);
    static Look city(Block[] roof){return new Look(CITY.shell(),CITY.cap(),CITY.slab(),roof[0],roof[2].getDefaultState(),CITY.post(),false);}

    public static void init(){
        ServerTickEvents.END_SERVER_TICK.register(CityDefense::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(s->{PENDING.clear();ARROWS.clear();});
        // As flechas da guarda só ferem monstros: nunca um jogador, um cidadão, um personagem da história ou os animais.
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e,source,amount)->!(source.getSource() instanceof PersistentProjectileEntity a&&a.getCommandTags().contains(ARROW_TAG))||e instanceof Monster||CityStreetLife.threat(e));
        CommandRegistrationCallback.EVENT.register((d,reg,env)->d.register(literal("aetheria").requires(s->s.hasPermissionLevel(2)).then(literal("defense")
            .then(literal("report").then(argument("city",com.mojang.brigadier.arguments.StringArgumentType.word()).executes(c->report(c.getSource().getPlayerOrThrow(),com.mojang.brigadier.arguments.StringArgumentType.getString(c,"city")))))
            .then(literal("rebuild").then(argument("city",com.mojang.brigadier.arguments.StringArgumentType.word()).executes(c->{var w=c.getSource().getServer().getOverworld();var id=com.mojang.brigadier.arguments.StringArgumentType.getString(c,"city");
                if(!CityWorldState.get(w).cities.containsKey(id))return 0;CityWorldState.get(w).defense.remove(id);PENDING.put(id,0);return 1;})))
            .then(literal("tp").then(argument("city",com.mojang.brigadier.arguments.StringArgumentType.word()).then(argument("n",com.mojang.brigadier.arguments.IntegerArgumentType.integer(0))
                .executes(c->tp(c.getSource().getPlayerOrThrow(),com.mojang.brigadier.arguments.StringArgumentType.getString(c,"city"),com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"n")))))))));
    }

    // ---------------------------------------------------------------- as torres de cada cidade

    /** As torres da primeira muralha (CityQuarters): quatro torres de canto redondas e um par ao lado de cada portão. */
    static List<int[]> innerTowers(int wallRadius){
        var l=new ArrayList<int[]>();int corner=(int)Math.round((wallRadius-8)+8/Math.sqrt(2));
        for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1})l.add(new int[]{sx*corner,sz*corner,3,12});
        for(int[] g:new int[][]{{0,-wallRadius},{wallRadius,0},{0,wallRadius},{-wallRadius,0}})for(int side:new int[]{-1,1})
            l.add(new int[]{g[0]==0?side*8:g[0],g[1]==0?side*8:g[1],2,9});
        return l;
    }
    /** As torres da muralha externa (CityOutskirts): um par ao lado de cada portão, depois os oito cantos do octógono. */
    static List<int[]> outerTowers(){
        int E=CityOutskirts.E,C=CityOutskirts.CUT;var l=new ArrayList<int[]>();
        for(int[] c:new int[][]{{8,-E},{-8,-E},{8,E},{-8,E},{E,8},{E,-8},{-E,8},{-E,-8}})l.add(new int[]{c[0],c[1],2,10});
        for(int[] c:new int[][]{{E,C},{E,-C},{-E,C},{-E,-C},{C,E},{-C,E},{C,-E},{-C,-E}})l.add(new int[]{c[0],c[1],3,12});
        return l;
    }
    /**
     * Todas as torres que uma cidade pode ter, as guarnecidas primeiro: numa cidade ainda dentro da primeira muralha, os quatro cantos e uma
     * torre em cada portão; numa cidade crescida, as torres dos portões externos e quatro dos cantos do octógono; em Valcoroa, as
     * torres dos portões e os quatro grandes cantos.
     */
    public static List<Tower> towers(ServerWorld w,CityRegion r){
        var out=new ArrayList<Tower>();
        if(r.id().equals(CapitalCity.ID)){
            for(var t:CapitalLandmarks.towers())out.add(new Tower(t[0],t[1],t[2],t[3],t[3]!=12));
        }else{
            var inner=innerTowers(CityBlueprint.load(w,r.id()).wall().radius());boolean grown=CityOutskirts.expanded(r);
            for(int i=0;i<inner.size();i++){var t=inner.get(i);out.add(new Tower(t[0],t[1],t[2],t[3],!grown&&(i<4||i%2==0)));}
            if(grown){var outer=outerTowers();for(int i=0;i<outer.size();i++){var t=outer.get(i);out.add(new Tower(t[0],t[1],t[2],t[3],i<12));}}
        }
        out.sort(Comparator.comparing(t->!t.manned()));
        return out;
    }
    /** Uma torre que foi de fato erguida (a lanterna na base e o piso da plataforma estão lá); false enquanto o chunk dela não estiver carregado. */
    static boolean standing(ServerWorld w,CityRegion r,Tower t){
        int x=r.x()+t.x(),z=r.z()+t.z();if(!w.isChunkLoaded(x>>4,z>>4))return false;
        return w.getBlockState(new BlockPos(x,r.y()+1,z)).isOf(Blocks.LANTERN)&&w.getBlockState(new BlockPos(x,r.y()+t.height(),z)).isOf(Blocks.SPRUCE_PLANKS);
    }
    /** Em direção ao centro da cidade a partir de uma torre neste deslocamento (o maior dos dois eixos). */
    public static Direction inward(int cx,int cz){return Math.abs(cx)>=Math.abs(cz)?(cx>0?Direction.WEST:Direction.EAST):(cz>0?Direction.NORTH:Direction.SOUTH);}
    /** Onde a sentinela da torre fica em repouso: na plataforma, do lado que olha para o terreno lá fora. */
    public static BlockPos post(CityRegion r,Tower t){return new BlockPos(r.x()+t.x(),r.y()+t.height()+1,r.z()+t.z()).offset(inward(t.x(),t.z()).getOpposite(),t.rad()-1);}
    /** O lado da torre por onde sobe a escada de mão (e, portanto, sem janela ali). */
    static Direction ladderSide(Direction in){return in.rotateYClockwise();}

    // ---------------------------------------------------------------- a plataforma

    private static void put(ServerWorld w,BlockPos p,BlockState s){if(!w.getBlockState(p).equals(s))w.setBlockState(p,s,FLAGS);}
    /**
     * O topo de uma torre cujo piso da plataforma fica `height` acima de `base` (com o centro no piso da cidade): parapeito,
     * postes, o telhado erguido sobre eles, a lanterna embaixo. O corpo da torre (casca, pisos) fica por conta de quem chama.
     */
    static void watchTop(ServerWorld w,BlockPos base,int rad,int height,Look look,Direction in){
        int top=base.getY()+height;
        var posts=posts(rad);var air=Blocks.AIR.getDefaultState();
        for(int dx=-rad-2;dx<=rad+2;dx++)for(int dz=-rad-2;dz<=rad+2;dz++){
            double d=Math.hypot(dx,dz);if(d>rad+1.5)continue;
            var col=base.add(dx,0,dz);
            // O que estiver sobre a plataforma antiga (o telhado que ficava direto sobre o parapeito) sai primeiro.
            for(int y=top+1;y<=top+rad+9;y++)put(w,col.withY(y),air);
            if(d>rad+.5)continue;
            boolean shell=d>rad-.5;
            if(!shell)continue;
            boolean post=posts.contains(dx*1000+dz),merlon=post||Math.floorMod(dx+dz,2)==0;
            put(w,col.withY(top),look.shell());
            put(w,col.withY(top+1),merlon?look.shell():look.slab());
            if(merlon)put(w,col.withY(top+2),post?look.shell():look.cap());
            if(post)for(int y=top+3;y<=top+5;y++)put(w,col.withY(y),look.post());
        }
        // O telhado, erguido três blocos acima dos merlões: o beiral avança um bloco além do parapeito.
        int eave=top+5,tipY=eave+rad+1;
        for(int layer=0;layer<=rad+1;layer++){
            int rr=rad+1-layer,y=eave+layer;
            for(int dx=-rr;dx<=rr;dx++)for(int dz=-rr;dz<=rr;dz++){
                double d=Math.hypot(dx,dz);if(d>rr+.5||d<rr-.6&&rr>0)continue;
                var p=base.add(dx,0,dz).withY(y);
                if(rr==0){put(w,p,look.tip());continue;}
                var face=Math.abs(dx)>=Math.abs(dz)?(dx>0?Direction.WEST:Direction.EAST):(dz>0?Direction.NORTH:Direction.SOUTH);
                put(w,p,look.stairs().getDefaultState().with(StairsBlock.FACING,face));
            }
        }
        var tip=base.withY(tipY+1);
        if(look.crown()){put(w,tip,Blocks.GOLD_BLOCK.getDefaultState());tip=tip.up();}
        put(w,tip,Blocks.LIGHTNING_ROD.getDefaultState());
        // Uma lanterna numa corrente sob o telhado: o adarve fica iluminado e nada spawna nele.
        for(int y=eave;y<tipY;y++)put(w,base.withY(y),Blocks.CHAIN.getDefaultState());
        put(w,base.withY(eave-1),Blocks.LANTERN.getDefaultState().with(LanternBlock.HANGING,true));
    }
    /** As células do parapeito que levam os postes do telhado: os quatro merlões dos eixos numa torre pequena, as células mais próximas das diagonais numa grande. */
    private static Set<Integer> posts(int rad){
        var out=new HashSet<Integer>();
        if(rad<=2){for(int[] a:new int[][]{{rad,0},{-rad,0},{0,rad},{0,-rad}})out.add(a[0]*1000+a[1]);return out;}
        for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1}){
            int best=0,bx=0,bz=0;double bd=1e9;
            for(int dx=0;dx<=rad;dx++)for(int dz=0;dz<=rad;dz++){double d=Math.hypot(dx,dz);if(d<=rad-.5||d>rad+.5)continue;
                double score=Math.abs(dx-dz)*10-d;if(score<bd){bd=score;bx=dx;bz=dz;best=1;}}
            if(best>0)out.add(sx*bx*1000+sz*bz);
        }
        return out;
    }
    /** O caminho de subida por dentro: uma escada de mão contra a parede de um lado, um alçapão na plataforma, uma porta na base quando o chão ao lado da torre é aberto. */
    static void access(ServerWorld w,BlockPos base,int rad,int height,Direction in,BlockState door,BlockState trapdoor){
        var side=ladderSide(in);var cell=base.offset(side,rad-1);
        var ladder=Blocks.LADDER.getDefaultState().with(LadderBlock.FACING,side.getOpposite());
        for(int y=1;y<height;y++)put(w,cell.up(y),ladder);
        put(w,cell.up(height),trapdoor.with(TrapdoorBlock.HALF,BlockHalf.TOP).with(TrapdoorBlock.OPEN,false).with(TrapdoorBlock.FACING,side.getOpposite()));
        var at=base.offset(in,rad);var outside=at.offset(in);
        if(open(w,outside.up())&&open(w,outside.up(2))&&w.getBlockState(outside).isSolidBlock(w,outside)){
            put(w,at.up(),door.with(DoorBlock.FACING,in.getOpposite()).with(DoorBlock.HALF,DoubleBlockHalf.LOWER).with(DoorBlock.HINGE,DoorHinge.LEFT));
            put(w,at.up(2),door.with(DoorBlock.FACING,in.getOpposite()).with(DoorBlock.HALF,DoubleBlockHalf.UPPER).with(DoorBlock.HINGE,DoorHinge.LEFT));
        }
    }
    private static boolean open(ServerWorld w,BlockPos p){var s=w.getBlockState(p);return s.getCollisionShape(w,p).isEmpty()&&s.getFluidState().isEmpty()||s.getBlock() instanceof DoorBlock;}
    /** Reconstrói uma torre existente com a plataforma (o corpo é reconstruído igual ao de antes). */
    private static void rebuild(ServerWorld w,CityRegion r,Tower t){
        if(r.id().equals(CapitalCity.ID))CapitalLandmarks.tower(w,r,t.x(),t.z(),t.rad(),t.height());
        else CityQuarters.tower(w,r,CityQuarters.style(r.id()),t.x(),t.z(),t.rad(),t.height());
    }

    // ---------------------------------------------------------------- torres antigas ganham suas plataformas

    /** Id da cidade -> a próxima torre a reconstruir; qualquer torre não carregada quando chegou sua vez mantém a cidade pendente. */
    private static final Map<String,Integer> PENDING=new LinkedHashMap<>();
    private static final Set<String> SKIPPED=new HashSet<>();
    /** Chamado pela passada da vida nas ruas (e pela da capital): enfileira as plataformas de uma cidade cujas torres são anteriores a elas. */
    public static void prepare(ServerWorld w,CityRegion r){
        if(CityWorldState.get(w).defense.getOrDefault(r.id(),0)>=VERSION||PENDING.containsKey(r.id())||CityGenerator.busy(w)||CapitalCity.busy())return;
        PENDING.put(r.id(),0);Aetheria.LOGGER.info("[Defense] {}: raising the watch platforms on its towers",r.id());
    }
    /** Marca uma cidade cujas torres acabaram de ser construídas já com as plataformas (uma cidade nova, uma capital nova). */
    static void done(ServerWorld w,String id){CityWorldState.get(w).defense.put(id,VERSION);CityWorldState.get(w).markDirty();}
    private static void tick(MinecraftServer s){
        if(s.getTicks()%20==3)arrows();
        if(PENDING.isEmpty())return;
        var w=s.getOverworld();var it=PENDING.entrySet().iterator();var e=it.next();
        var r=CityWorldState.get(w).cities.get(e.getKey());
        if(r==null||!r.built()||CityGenerator.busy(w)||CapitalCity.busy()){it.remove();SKIPPED.remove(e.getKey());return;}
        var list=towers(w,r);int i=e.getValue();
        if(i>=list.size()){
            it.remove();
            if(SKIPPED.remove(r.id()))Aetheria.LOGGER.info("[Defense] {}: some towers were not loaded, trying again later",r.id());
            else{done(w,r.id());Aetheria.LOGGER.info("[Defense] {}: watch platforms raised",r.id());}
            return;
        }
        e.setValue(i+1);var t=list.get(i);
        int x=r.x()+t.x(),z=r.z()+t.z(),reach=t.rad()+2;
        if(!w.isChunkLoaded(x-reach>>4,z-reach>>4)||!w.isChunkLoaded(x+reach>>4,z+reach>>4)||!w.isChunkLoaded(x-reach>>4,z+reach>>4)||!w.isChunkLoaded(x+reach>>4,z-reach>>4)){SKIPPED.add(r.id());return;}
        if(!standing(w,r,t))return; // nunca erguida aqui (um cemitério ou outro marco no caminho)
        long t0=System.nanoTime();
        try{rebuild(w,r,t);}catch(RuntimeException ex){Aetheria.LOGGER.error("[Defense] tower {} of {} failed",t,r.id(),ex);}
        CityTerrain.slow("defense tower "+r.id(),t0);
    }
    // ---------------------------------------------------------------- as sentinelas

    /** As torres guarnecidas que estão de pé, por índice em {@link #towers}. */
    static List<Integer> manned(ServerWorld w,CityRegion r,List<Tower> list){
        var out=new ArrayList<Integer>();
        for(int i=0;i<list.size();i++)if(list.get(i).manned()&&standing(w,r,list.get(i)))out.add(i);
        return out;
    }
    /** A cada passada da vida nas ruas: um arqueiro em cada torre guarnecida; os caídos são substituídos um ou dois por vez. */
    public static void staff(ServerWorld w,CityRegion r,Box area){
        if(CityWorldState.get(w).defense.getOrDefault(r.id(),0)<VERSION)return; // plataformas primeiro
        var list=towers(w,r);var posts=manned(w,r,list);if(posts.isEmpty())return;
        var held=new HashMap<Integer,CitizenEntity>();
        for(var c:w.getEntitiesByClass(CitizenEntity.class,area,c->c.isAlive()&&c.sentinel()&&c.city().equals(r.id()))){
            // Dois na mesma torre (uma recarga, uma corrida) ou uma torre que não existe mais: o excedente some.
            // A lista muda quando a cidade cresce: uma sentinela cujo posto não é mais o da sua torre também sai.
            boolean placed=posts.contains(c.towerIndex())&&post(r,list.get(c.towerIndex())).equals(c.post());
            if(!placed||held.putIfAbsent(c.towerIndex(),c)!=null){Aetheria.LOGGER.info("[Defense] {} sentinel at {} stood down (tower {} {})",r.id(),c.post(),c.towerIndex(),placed?"held twice":"moved");c.discard();}
        }
        int budget=CityRaids.active(r.id())?1:2;
        for(int i:posts){
            if(budget<=0)break;if(held.containsKey(i))continue;
            var t=list.get(i);var at=post(r,t);
            if(!w.shouldTickEntity(at))continue;
            spawn(w,r,t,i,at);budget--;
        }
    }
    private static void spawn(ServerWorld w,CityRegion r,Tower t,int index,BlockPos at){
        var c=ModEntities.CITIZEN.create(w);if(c==null)return;
        var out=inward(t.x(),t.z()).getOpposite();
        c.refreshPositionAndAngles(at.getX()+.5,at.getY(),at.getZ()+.5,out.asRotation(),0);
        c.initialize(w,w.getLocalDifficulty(at),SpawnReason.EVENT,null);
        c.setup(0,r.id(),at);c.setSlot(3);
        c.station(at,index,new BlockPos(r.x()+t.x(),at.getY(),r.z()+t.z()),t.rad());
        w.spawnEntity(c);
        Aetheria.LOGGER.info("[Defense] {} sentinel on tower {} at {}",r.id(),index,at);
    }
    /** True quando um ponto fica a até {@link #REACH} das muralhas da cidade (ou dentro delas). */
    public static boolean covered(CityRegion r,double x,double z){return Math.max(Math.abs(x-r.x()-.5),Math.abs(z-r.z()-.5))-r.radius()<=REACH;}

    // ---------------------------------------------------------------- as flechas

    /** As flechas da guarda em voo: somem alguns segundos depois de cair, para um cerco longo não deixar um tapete delas. */
    private static final List<PersistentProjectileEntity> ARROWS=new ArrayList<>();
    public static void fired(PersistentProjectileEntity a){a.addCommandTag(ARROW_TAG);ARROWS.add(a);}
    private static void arrows(){ARROWS.removeIf(a->{if(a.isRemoved())return true;if(a.age>80){a.discard();return true;}return false;});}

    // ---------------------------------------------------------------- gratidão

    /** Soma à gratidão de uma cidade por um jogador; devolve o novo total. */
    public static int thank(ServerWorld w,String city,ServerPlayerEntity p,int points){
        var s=CityWorldState.get(w);int total=s.gratitude.merge(city+"/"+p.getUuid(),points,Integer::sum);s.markDirty();return total;
    }
    public static int gratitude(ServerWorld w,String city,java.util.UUID player){return CityWorldState.get(w).gratitude.getOrDefault(city+"/"+player,0);}

    // ---------------------------------------------------------------- QA

    /** Nível lido de volta pelo QA: plataformas prontas (+1000), torres de pé, sentinelas nos postos * 100. */
    private static int report(ServerPlayerEntity p,String id){
        var w=p.getServerWorld();var r=CityWorldState.get(w).cities.get(id);if(r==null){p.addExperienceLevels(-p.experienceLevel);return 0;}
        var list=towers(w,r);int standing=0,platforms=0;
        for(var t:list){if(!standing(w,r,t))continue;standing++;
            int x=r.x()+t.x(),z=r.z()+t.z(),top=r.y()+t.height();
            if(w.getBlockState(new BlockPos(x,top+4,z)).isOf(Blocks.LANTERN)&&w.getBlockState(new BlockPos(x,top+1,z)).isAir())platforms++;}
        var posts=manned(w,r,list);int on=0;
        var area=new Box(r.x()-r.radius()-20,r.y()-20,r.z()-r.radius()-20,r.x()+r.radius()+21,r.y()+50,r.z()+r.radius()+21);
        for(var c:w.getEntitiesByClass(CitizenEntity.class,area,c->c.isAlive()&&c.sentinel()&&c.city().equals(id)))if(c.post()!=null&&c.getBlockPos().getSquaredDistance(c.post())<=(c.towerRadius()+1)*(c.towerRadius()+1))on++;
        boolean done=CityWorldState.get(w).defense.getOrDefault(id,0)>=VERSION;
        p.addExperienceLevels((done?1000:0)+on*100+Math.min(99,platforms)-p.experienceLevel);
        Aetheria.LOGGER.info("[Defense] report {} done={} towers={} standing={} platforms={} manned={} sentinelsOnPost={}",id,done,list.size(),standing,platforms,posts.size(),on);
        return on;
    }
    /** QA: fica do lado de fora da n-ésima torre guarnecida, olhando para a plataforma. */
    private static int tp(ServerPlayerEntity p,String id,int n){
        var w=p.getServerWorld();var r=CityWorldState.get(w).cities.get(id);if(r==null)return 0;
        var list=towers(w,r);var posts=manned(w,r,list);if(posts.isEmpty())return 0;
        var t=list.get(posts.get(n%posts.size()));var out=inward(t.x(),t.z()).getOpposite();var side=out.rotateYClockwise();
        double cx=r.x()+t.x()+.5,cz=r.z()+t.z()+.5,top=r.y()+t.height()+2;
        double x=cx+out.getOffsetX()*12+side.getOffsetX()*7,z=cz+out.getOffsetZ()*12+side.getOffsetZ()*7,y=top+1;
        float yaw=(float)(Math.atan2(cz-z,cx-x)*180/Math.PI)-90;
        p.teleport(w,x,y,z,Set.of(),yaw,8);
        p.sendMessage(Text.translatable("message.aetheria.city.tower",posts.get(n%posts.size()),CityStreetLife.cityName(id)),true);
        return 1;
    }
    private CityDefense(){}
}
