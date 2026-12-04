package com.aetheria.lair;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.block.Blocks;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.PoolStructurePiece;
import net.minecraft.structure.StructurePiece;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import java.util.ArrayList;
import java.util.List;
import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/**
 * QA da Cripta Esquecida (tools/generate_crypts.py): `/aetheria crypt report` lista as peças da cripta mais próxima,
 * `/aetheria crypt tp <stairs|ante|hall|room N>` põe a câmera dentro dela.
 */
public final class CryptQa {
    private static final Identifier CRYPT=Identifier.of("aetheria","cripta_esquecida");
    public static volatile int lastPieces=-1,lastRooms=-1;public static volatile boolean lastHall,lastDescent;
    private static final java.util.Set<String> PASSAGES=java.util.Set.of("corridor","corner","rubble","niche","niche_barrel","entrance","city_entrance","descent","bell_hall");

    /** Um levantamento em andamento: candidatas ainda por examinar, uma por segundo, para que o servidor nunca trave por muito tempo. */
    private static java.util.ArrayDeque<ChunkPos> queue;private static ServerPlayerEntity surveyor;private static int wanted,surveyed,flooded,tried;
    static void init(){
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(s->{if(queue!=null&&s.getTicks()%20==0)surveyStep(s.getOverworld());});
        CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(literal("aetheria").requires(s->s.hasPermissionLevel(2)).then(literal("crypt")
            .then(literal("report").executes(c->report(c.getSource().getWorld(),c.getSource().getPlayerOrThrow())))
            .then(literal("survey").then(argument("n",com.mojang.brigadier.arguments.IntegerArgumentType.integer(1,12)).executes(c->survey(c.getSource().getWorld(),c.getSource().getPlayerOrThrow(),
                com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"n")))))
            .then(literal("tp").then(argument("where",com.mojang.brigadier.arguments.StringArgumentType.word()).executes(c->tp(c.getSource().getWorld(),c.getSource().getPlayerOrThrow(),com.mojang.brigadier.arguments.StringArgumentType.getString(c,"where"),0))
                .then(argument("n",com.mojang.brigadier.arguments.IntegerArgumentType.integer(0)).executes(c->tp(c.getSource().getWorld(),c.getSource().getPlayerOrThrow(),
                    com.mojang.brigadier.arguments.StringArgumentType.getString(c,"where"),com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"n")))))))));
    }

    private static StructureStart nearest(ServerWorld w,ServerPlayerEntity p){
        // Parado na entrada das catacumbas de uma cidade (onde /aetheria city catacombs coloca você), essas catacumbas vencem uma cripta
        // natural cujo centro da caixa calhe de estar mais perto: o mundo de Maré-Vela tinha uma sobrepondo o lado leste da cidade.
        StructureStart city=null;double cityD=48*48;
        for(var st:com.aetheria.city.CityCatacombs.PLACED.values()){var c=st.getChildren().get(0).getBoundingBox().getCenter();
            double dd=Math.pow(c.getX()-p.getX(),2)+Math.pow(c.getZ()-p.getZ(),2);if(dd<cityD){cityD=dd;city=st;}}
        if(city!=null)return city;
        var structure=w.getRegistryManager().get(RegistryKeys.STRUCTURE).get(CRYPT);if(structure==null)return null;
        StructureStart best=null;double bestD=Double.MAX_VALUE;
        for(int dx=-8;dx<=8;dx++)for(int dz=-8;dz<=8;dz++){var cp=new ChunkPos(p.getChunkPos().x+dx,p.getChunkPos().z+dz);
            if(!w.isChunkLoaded(cp.x,cp.z))continue;
            var st=w.getChunk(cp.x,cp.z).getStructureStart(structure);
            if(st==null||!st.hasChildren())continue;
            double dd=st.getBoundingBox().getCenter().getSquaredDistance(p.getPos());if(dd<bestD){bestD=dd;best=st;}}
        // As catacumbas das cidades são feitas por CityCatacombs, não pela geração do mundo, então não são inícios de estrutura de chunk.
        for(var st:com.aetheria.city.CityCatacombs.PLACED.values()){double dd=st.getBoundingBox().getCenter().getSquaredDistance(p.getPos());if(dd<bestD&&dd<200*200){bestD=dd;best=st;}}
        return best;
    }
    static String template(StructurePiece piece){
        if(!(piece instanceof PoolStructurePiece pool))return "?";
        String s=pool.getPoolElement().toString();int i=s.indexOf("aetheria:crypt/");if(i<0)return s;
        String loc=s.substring(i+"aetheria:crypt/".length());int end=0;while(end<loc.length()&&(Character.isLetterOrDigit(loc.charAt(end))||loc.charAt(end)=='_'||loc.charAt(end)=='/'))end++;
        return loc.substring(0,end);
    }
    private static String kind(StructurePiece piece){String t=template(piece);return t.substring(t.lastIndexOf('/')+1);}
    private static List<StructurePiece> rooms(StructureStart st){var out=new ArrayList<StructurePiece>();for(var pc:st.getChildren())if(!PASSAGES.contains(kind(pc)))out.add(pc);return out;}

    private static int report(ServerWorld w,ServerPlayerEntity p){
        var st=nearest(w,p);
        if(st==null){lastPieces=0;com.aetheria.Aetheria.LOGGER.info("[Crypt] none near {}",p.getBlockPos());return 0;}
        var names=new ArrayList<String>();for(var pc:st.getChildren())names.add(template(pc));
        lastPieces=names.size();lastRooms=rooms(st).size();
        lastHall=names.contains("bell_hall")||names.contains("founders");lastDescent=names.contains("descent")||names.contains("city_entrance");
        p.addExperienceLevels(lastPieces+(lastHall&&lastDescent?1000:0)-p.experienceLevel); // o cliente de QA roda separado deste servidor e lê isto de volta
        long deep=names.stream().filter(n->n.startsWith("deep/")).count();
        com.aetheria.Aetheria.LOGGER.info("[Crypt] box={} pieces={} rooms={} deep={} hall={} descent={} list={}",st.getBoundingBox(),lastPieces,lastRooms,deep,lastHall,lastDescent,names);
        // Onde há água parada dentro das peças, e quais peças abrem para o terreno bruto (uma passagem que não achou vizinha).
        for(var pc:st.getChildren()){var b=pc.getBoundingBox();int water=0,open=0;
            for(var at:BlockPos.iterate(b.getMinX(),b.getMinY(),b.getMinZ(),b.getMaxX(),b.getMaxY(),b.getMaxZ())){
                if(!w.isChunkLoaded(at))continue;
                if(!w.getFluidState(at).isEmpty())water++;
                boolean edge=at.getX()==b.getMinX()||at.getX()==b.getMaxX()||at.getZ()==b.getMinZ()||at.getZ()==b.getMaxZ()||at.getY()==b.getMaxY();
                if(edge&&w.getBlockState(at).isAir())for(var dir:net.minecraft.util.math.Direction.values()){var out=at.offset(dir);
                    if(b.contains(out)||st.getChildren().stream().anyMatch(o->o!=pc&&o.getBoundingBox().contains(out)))continue;
                    if(!w.getBlockState(out).isOpaqueFullCube(w,out)){open++;break;}}}
            if(water>0||open>0)com.aetheria.Aetheria.LOGGER.info("[Crypt] piece {} box={} water={} open={}",template(pc),b,water,open);}
        var sb=st.getChildren().get(0).getBoundingBox();int walls=0,tuff=0,andesite=0;
        for(var at:BlockPos.iterate(sb.getMinX(),sb.getMaxY()-9,sb.getMinZ(),sb.getMaxX(),sb.getMaxY(),sb.getMaxZ())){var s=w.getBlockState(at);
            if(s.isOf(Blocks.STONE_BRICK_WALL))walls++;else if(s.isOf(Blocks.POLISHED_TUFF))tuff++;else if(s.isOf(Blocks.POLISHED_ANDESITE))andesite++;}
        com.aetheria.Aetheria.LOGGER.info("[Crypt] entrance box={} top: walls={} tuff={} andesite={} surface={}",sb,walls,tuff,andesite,
            w.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,(sb.getMinX()+sb.getMaxX())/2,(sb.getMinZ()+sb.getMaxZ())/2));
        return lastPieces;
    }

    /**
     * Gera as `n` criptas naturais mais próximas (percorrendo a grade do conjunto de estruturas para fora), uma por segundo, e conta
     * a água dentro de cada peça. Informa no fim, como nível do jogador, criptas levantadas + 100 x criptas com água.
     */
    private static int survey(ServerWorld w,ServerPlayerEntity p,int n){
        var structure=w.getRegistryManager().get(RegistryKeys.STRUCTURE).get(CRYPT);
        var set=w.getRegistryManager().get(RegistryKeys.STRUCTURE_SET).stream().filter(x->x.structures().stream().anyMatch(se->se.structure().value()==structure)).findFirst().orElse(null);
        if(structure==null||set==null||!(set.placement() instanceof net.minecraft.world.gen.chunk.placement.RandomSpreadStructurePlacement spread))return 0;
        long seed=w.getChunkManager().getStructurePlacementCalculator().getStructureSeed();int sp=spread.getSpacing();
        var candidates=new ArrayList<ChunkPos>();int ox=Math.floorDiv(p.getChunkPos().x,sp),oz=Math.floorDiv(p.getChunkPos().z,sp);
        for(int rx=-6;rx<=6;rx++)for(int rz=-6;rz<=6;rz++)candidates.add(spread.getStartChunk(seed,(ox+rx)*sp,(oz+rz)*sp));
        candidates.sort(java.util.Comparator.comparingDouble(cp->cp.getStartPos().getSquaredDistance(p.getBlockPos())));
        queue=new java.util.ArrayDeque<>(candidates);surveyor=p;wanted=n;surveyed=flooded=tried=0;p.addExperienceLevels(-p.experienceLevel);
        return candidates.size();
    }
    private static void surveyStep(ServerWorld w){
        var structure=w.getRegistryManager().get(RegistryKeys.STRUCTURE).get(CRYPT);
        if(surveyed>=wanted||tried>=40||queue.isEmpty()){
            surveyor.addExperienceLevels(surveyed+100*flooded-surveyor.experienceLevel);
            com.aetheria.Aetheria.LOGGER.info("[Crypt] survey done: {} crypts, {} with water",surveyed,flooded);queue=null;return;}
        {var cp=queue.poll();tried++;
            var start=w.getChunk(cp.x,cp.z,net.minecraft.world.chunk.ChunkStatus.STRUCTURE_STARTS).getStructureStart(structure);
            if(start==null||!start.hasChildren())return;
            var box=start.getBoundingBox();
            for(int x=box.getMinX()>>4;x<=box.getMaxX()>>4;x++)for(int z=box.getMinZ()>>4;z<=box.getMaxZ()>>4;z++)w.getChunk(x,z);
            int water=0;var wet=new ArrayList<String>();
            for(var pc:start.getChildren()){var b=pc.getBoundingBox();int k=0,above=0;boolean entrance=pc==start.getChildren().get(0);
                for(var at:BlockPos.iterate(b.getMinX(),b.getMinY(),b.getMinZ(),b.getMaxX(),b.getMaxY(),b.getMaxZ()))if(!w.getFluidState(at).isEmpty()){
                    // A caixa da entrada também inclui o terreno aberto em volta do mausoléu: água lá em cima é um lago, não um vazamento.
                    if(entrance&&at.getY()>=b.getMinY()+12)above++;else k++;}
                if(above>0)wet.add(template(pc)+" outside="+above);
                if(k>0){water+=k;wet.add(template(pc)+"="+k);}}
            surveyed++;if(water>0)flooded++;
            com.aetheria.Aetheria.LOGGER.info("[Crypt] survey {} start={} pieces={} water={} {}",surveyed,cp,start.getChildren().size(),water,wet);
        }
    }

    /** Centro dos blocos de um tipo dentro de uma caixa, ou null. */
    private static BlockPos centroid(ServerWorld w,BlockBox b,int maxY,net.minecraft.block.Block block){
        long x=0,y=0,z=0,n=0;
        for(var at:BlockPos.iterate(b.getMinX(),b.getMinY(),b.getMinZ(),b.getMaxX(),Math.min(maxY,b.getMaxY()),b.getMaxZ()))
            if(w.getBlockState(at).isOf(block)){x+=at.getX();y+=at.getY();z+=at.getZ();n++;}
        return n==0?null:new BlockPos((int)(x/n),(int)(y/n),(int)(z/n));
    }
    private static int tp(ServerWorld w,ServerPlayerEntity p,String where,int n){
        var st=nearest(w,p);if(st==null)return 0;
        StructurePiece start=st.getChildren().get(0);var sb=start.getBoundingBox();
        switch(where){
            case "outside"->p.teleport(w,(sb.getMinX()+sb.getMaxX()+1)/2.0,sb.getMaxY()+10,(sb.getMinZ()+sb.getMaxZ()+1)/2.0-12,java.util.Set.of(),0,45);
            case "stairs"->{var c=centroid(w,sb,sb.getMaxY(),Blocks.STONE_BRICK_WALL);if(c==null)return 0;
                p.teleport(w,c.getX()+.5,c.getY()+2,c.getZ()+.5,java.util.Set.of(),p.getYaw(),60);}
            case "ante"->{var c=centroid(w,sb,sb.getMinY()+6,Blocks.CHAIN);if(c==null)return 0;
                p.teleport(w,c.getX()+.5,sb.getMinY()+1,c.getZ()+.5,java.util.Set.of(),p.getYaw(),10);}
            case "hall"->{var hall=st.getChildren().stream().filter(pc->kind(pc).equals("bell_hall")||kind(pc).equals("founders")).findFirst().orElse(null);if(hall==null)return 0;look(w,p,hall.getBoundingBox());}
            default->{var rooms=rooms(st);if(rooms.isEmpty())return 0;var pc=rooms.get(n%rooms.size());look(w,p,pc.getBoundingBox());
                com.aetheria.Aetheria.LOGGER.info("[Crypt] room {} = {} box={}",n,template(pc),pc.getBoundingBox());}
        }
        return 1;
    }
    /** Fica logo para dentro de uma das pontas de uma peça e olha ao longo dela. */
    private static void look(ServerWorld w,ServerPlayerEntity p,BlockBox b){
        double cx=(b.getMinX()+b.getMaxX()+1)/2.0,cz=(b.getMinZ()+b.getMaxZ()+1)/2.0;
        if(b.getBlockCountX()>=b.getBlockCountZ())p.teleport(w,b.getMinX()+1.6,b.getMinY()+1.2,cz,java.util.Set.of(),-90,12);
        else p.teleport(w,cx,b.getMinY()+1.2,b.getMinZ()+1.6,java.util.Set.of(),0,12);
    }
    private CryptQa(){}
}
