package com.aetheria.ocean;

import com.aetheria.Aetheria;
import com.mojang.brigadier.arguments.*;
import com.mojang.brigadier.builder.*;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.registry.*;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.command.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.*;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructurePresence;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.gen.chunk.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.gen.structure.Structure;
import java.util.*;

/**
 * Comandos de QA e depuração do mar vivo (/oceanqa ...). Todo comando aceita um token opcional: a resposta é gravada no
 * nível de XP do jogador como token+resultado, para que o tour do cliente distinga uma resposta nova de uma antiga e nunca espere às cegas.
 * A busca por naufrágios percorre algumas regiões candidatas por tick do servidor dentro de um orçamento de tempo, em vez de um locate bloqueante.
 */
public final class SeaQaCommands {
    private static final int MAX_RING=40;private static final long GIVE_UP_MS=45_000L;private static final long BUDGET_NANOS=15_000_000L;
    private static final List<Search> SEARCHES=new ArrayList<>();
    private static final class Search{
        final UUID player;final String kind;final RegistryEntry<Structure> structure;final RandomSpreadStructurePlacement placement;final int token,originX,originZ;
        int ring,index;final long started=System.currentTimeMillis();int checked,loaded;
        java.util.concurrent.CompletableFuture<net.minecraft.server.world.OptionalChunk<net.minecraft.world.chunk.Chunk>> pending;
        Search(UUID p,String k,RegistryEntry<Structure> s,RandomSpreadStructurePlacement pl,int token,int x,int z){player=p;kind=k;structure=s;placement=pl;this.token=token;
            originX=Math.floorDiv(x>>4,pl.getSpacing());originZ=Math.floorDiv(z>>4,pl.getSpacing());}
    }
    static void reply(ServerPlayerEntity p,int token,int value){if(token>0)p.setExperienceLevel(token+value);}
    private static int token(CommandContext<ServerCommandSource> c){try{return IntegerArgumentType.getInteger(c,"token");}catch(IllegalArgumentException e){return 0;}}
    /** Adiciona o comando com e sem um argumento de token no final. */
    private static LiteralArgumentBuilder<ServerCommandSource> withToken(LiteralArgumentBuilder<ServerCommandSource> lit,com.mojang.brigadier.Command<ServerCommandSource> run){
        return lit.executes(run).then(CommandManager.argument("token",IntegerArgumentType.integer(0)).executes(run));
    }
    private static RequiredArgumentBuilder<ServerCommandSource,String> wordWithToken(String name,com.mojang.brigadier.Command<ServerCommandSource> run){
        return CommandManager.argument(name,StringArgumentType.word()).executes(run).then(CommandManager.argument("token",IntegerArgumentType.integer(0)).executes(run));
    }
    public static void init(){ServerTickEvents.END_SERVER_TICK.register(s->{if(!SEARCHES.isEmpty())step(s.getOverworld());});}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> root){
        root.then(CommandManager.literal("wreck").then(wordWithToken("kind",c->{
            var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();String kind=StringArgumentType.getString(c,"kind");int token=token(c);
            var entry=w.getRegistryManager().get(RegistryKeys.STRUCTURE).getEntry(RegistryKey.of(RegistryKeys.STRUCTURE,OceanContent.id("wreck_"+kind)));
            RandomSpreadStructurePlacement placement=null;
            if(entry.isPresent())for(var set:w.getRegistryManager().get(RegistryKeys.STRUCTURE_SET))
                if(set.placement() instanceof RandomSpreadStructurePlacement rs&&set.structures().stream().anyMatch(e->e.structure().value()==entry.get().value()))placement=rs;
            if(placement==null){Aetheria.LOGGER.warn("[OceanQA] wreck kind={} unknown",kind);reply(p,token,2);return 0;}
            SEARCHES.removeIf(s->s.player.equals(p.getUuid()));
            SEARCHES.add(new Search(p.getUuid(),kind,entry.get(),placement,token,p.getBlockX(),p.getBlockZ()));
            Aetheria.LOGGER.info("[OceanQA] wreck kind={} search started",kind);return 1;
        })));
        root.then(withToken(CommandManager.literal("wreckscan"),c->{
            // Conta o que o naufrágio próximo guarda: baús de loot, guardas e vida do naufrágio (só nos chunks em volta do jogador).
            var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();int chests=0,life=0,guards;
            var box=new BlockBox(p.getBlockX()-40,w.getSeaLevel()-70,p.getBlockZ()-40,p.getBlockX()+40,w.getSeaLevel()+20,p.getBlockZ()+40);
            for(int cx=box.getMinX()>>4;cx<=box.getMaxX()>>4;cx++)for(int cz=box.getMinZ()>>4;cz<=box.getMaxZ()>>4;cz++){
                var ch=w.getChunkManager().getWorldChunk(cx,cz);if(ch==null)continue;
                for(var be:ch.getBlockEntities().values())if(be instanceof net.minecraft.block.entity.ChestBlockEntity chest&&box.contains(be.getPos())&&(chest.getLootTable()!=null&&chest.getLootTable().getValue().getPath().startsWith("chests/wreck")||!chest.isEmpty()))chests++;
            }
            for(var at:BlockPos.iterate(p.getBlockX()-24,w.getSeaLevel()-60,p.getBlockZ()-24,p.getBlockX()+24,w.getSeaLevel(),p.getBlockZ()+24)){
                if(!w.isChunkLoaded(at))continue;var s=w.getBlockState(at);
                if(s.isOf(OceanLife.GLOW_ALGAE)||s.isOf(OceanLife.SEA_ANEMONE)||s.isOf(net.minecraft.block.Blocks.SEA_PICKLE)||s.isOf(net.minecraft.block.Blocks.GLOW_LICHEN)||s.isIn(BlockTags.CORALS))life++;
            }
            guards=w.getEntitiesByClass(net.minecraft.entity.mob.MobEntity.class,Box.from(box),m->m.isPersistent()&&(m.hasCustomName()||m instanceof SeaCreatureEntity)).size();
            Aetheria.LOGGER.info("[OceanQA] wreckscan chests={} wreckLife={} guards={}",chests,life,guards);
            int token=token(c);if(token>0)reply(p,token,1+Math.min(9,chests)*10+Math.min(9,guards));else p.setExperienceLevel(chests*100+Math.min(99,guards));
            return chests;
        }));
        root.then(CommandManager.literal("sea").then(wordWithToken("biome",c->{
            var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();String b=StringArgumentType.getString(c,"biome");int token=token(c);
            // Limitado como /locate biome, mas com um passo mais grosso; isto é um comando de depuração, não um caminho de jogo.
            var found=w.locateBiome(e->e.getKey().map(k->k.getValue().getPath().equals(b)).orElse(false),p.getBlockPos(),3200,48,64);
            if(found==null){Aetheria.LOGGER.warn("[OceanQA] sea biome={} notFound",b);reply(p,token,2);return 0;}
            var at=found.getFirst();w.getChunk(at.getX()>>4,at.getZ()>>4);int floor=w.getTopY(Heightmap.Type.OCEAN_FLOOR,at.getX(),at.getZ());
            p.teleport(w,at.getX()+.5,Math.max(floor+4,w.getSeaLevel()-6),at.getZ()+.5,p.getYaw(),10);
            Aetheria.LOGGER.info("[OceanQA] sea biome={} at={} depth={}",b,at.toShortString(),w.getSeaLevel()-floor);reply(p,token,1);return 1;
        })));
        root.then(CommandManager.literal("seafloor").then(wordWithToken("variant",c->{
            // Monta uma vinheta em fundo do mar limpo 30 blocos ao longo de +X a partir da última e depois a enquadra.
            var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();int token=token(c);
            SeafloorDetailFeature.Variant v;
            try{v=SeafloorDetailFeature.Variant.valueOf(StringArgumentType.getString(c,"variant").toUpperCase(Locale.ROOT));}catch(IllegalArgumentException e){reply(p,token,2);return 0;}
            int x=p.getBlockX()+30,z=p.getBlockZ();w.getChunk(x>>4,z>>4);int floor=w.getTopY(Heightmap.Type.OCEAN_FLOOR,x,z);var o=new BlockPos(x,floor,z);
            String path=w.getBiome(o).getKey().map(k->k.getValue().getPath()).orElse("");
            boolean ok;try{ok=SeafloorDetailFeature.place(w,o,v,w.random,path.contains("warm"),path.contains("cold")||path.contains("frozen"));}catch(RuntimeException e){Aetheria.LOGGER.error("[OceanQA] seafloor {} threw",v,e);ok=false;}
            p.teleport(w,x+.5,Math.min(w.getSeaLevel()-2,floor+6),z-9.5,0,30);
            Aetheria.LOGGER.info("[OceanQA] seafloor variant={} placed={} at={} depth={}",v,ok,o.toShortString(),w.getSeaLevel()-floor);reply(p,token,ok?1:2);return ok?1:0;
        })));
        root.then(withToken(CommandManager.literal("sealife"),c->{
            // Uma de cada criatura enfileirada à frente do jogador, a baleia mais longe; todas com nome para ficarem para a foto.
            var p=c.getSource().getPlayerOrThrow();var w=p.getServerWorld();var look=Vec3d.fromPolar(0,p.getYaw());var side=Vec3d.fromPolar(0,p.getYaw()+90);int n=0;
            for(var k:SeaCreatureEntity.Kind.values()){
                var mob=OceanLife.TYPES.get(k).create(w);if(mob==null)continue;
                double ahead=k==SeaCreatureEntity.Kind.WHALE?16:7,lateral=(k.ordinal()-1.5)*2.4;
                var at=p.getPos().add(look.multiply(ahead)).add(side.multiply(k==SeaCreatureEntity.Kind.WHALE?0:lateral));
                double y=k==SeaCreatureEntity.Kind.CRAB?w.getTopY(Heightmap.Type.OCEAN_FLOOR,(int)Math.floor(at.x),(int)Math.floor(at.z)):at.y;
                mob.refreshPositionAndAngles(at.x,y,at.z,p.getYaw()+90,0);mob.setCustomName(net.minecraft.text.Text.translatable("entity.aetheria."+k.id));mob.setCustomNameVisible(false);
                if(w.spawnEntity(mob))n++;
            }
            Aetheria.LOGGER.info("[OceanQA] sealife spawned={} kinds={}",n,SeaCreatureEntity.Kind.values().length);reply(p,token(c),1+n);return n;
        }));
        root.then(withToken(CommandManager.literal("sealifestats"),c->{
            var w=c.getSource().getWorld();var counts=new EnumMap<SeaCreatureEntity.Kind,Integer>(SeaCreatureEntity.Kind.class);int breaches=0;
            for(var ent:w.iterateEntities())if(ent instanceof SeaCreatureEntity s){counts.merge(s.kind,1,Integer::sum);breaches+=s.breaches();}
            Aetheria.LOGGER.info("[OceanQA] sealifestats loaded={} breaches={} director={} mspt={}",counts,breaches,SeaLifeDirector.diagnostics(),String.format(Locale.ROOT,"%.2f",w.getServer().getAverageTickTime()));
            if(c.getSource().getPlayer()!=null)reply(c.getSource().getPlayer(),token(c),1);return counts.size();
        }));
    }

    /** Avança as buscas por naufrágios anel a anel, regiões mais próximas primeiro, dentro de um orçamento de tempo por tick. */
    private static void step(ServerWorld w){
        long deadline=System.nanoTime()+BUDGET_NANOS;var calc=w.getChunkManager().getStructurePlacementCalculator();long seed=calc.getStructureSeed();
        for(var it=SEARCHES.iterator();it.hasNext();){
            var s=it.next();var p=w.getServer().getPlayerManager().getPlayer(s.player);
            if(p==null){it.remove();continue;}
            // Uma candidata cujo início ainda não está em cache é gerada até STRUCTURE_STARTS de forma assíncrona, uma de cada vez;
            // o início gerado (não a previsão) decide, já que o conjunto pode ter escolhido outro naufrágio ali.
            if(s.pending!=null){
                if(!s.pending.isDone())continue;
                var chunk=s.pending.join().orElse(null);s.pending=null;s.loaded++;
                var structStart=chunk==null?null:chunk.getStructureStart(s.structure.value());
                if(structStart!=null&&structStart.hasChildren()&&structStart.getChildren().getFirst() instanceof ShipwreckPiece piece){view(p,w,s.kind,piece,structStart,s.token);it.remove();continue;}
            }
            while(System.nanoTime()<deadline){
                if(s.ring>MAX_RING||System.currentTimeMillis()-s.started>GIVE_UP_MS){Aetheria.LOGGER.warn("[OceanQA] wreck kind={} notFound rings={} checked={} loaded={} ms={}",s.kind,s.ring,s.checked,s.loaded,System.currentTimeMillis()-s.started);reply(p,s.token,2);it.remove();break;}
                int side=s.ring*2+1;
                if(s.index>=side*side){s.ring++;s.index=0;continue;}
                int i=s.index++,rx=i%side-s.ring,rz=i/side-s.ring;
                if(Math.max(Math.abs(rx),Math.abs(rz))!=s.ring)continue;
                int sp=s.placement.getSpacing();
                var start=s.placement.getStartChunk(seed,(s.originX+rx)*sp,(s.originZ+rz)*sp);
                s.checked++;
                if(!s.placement.shouldGenerate(calc,start.x,start.z))continue;
                var presence=w.getStructureAccessor().getStructurePresence(start,s.structure.value(),s.placement,false);
                if(presence==StructurePresence.START_NOT_PRESENT)continue;
                s.pending=w.getChunkManager().getChunkFutureSyncOnMainThread(start.x,start.z,ChunkStatus.STRUCTURE_STARTS,true);break;
            }
            if(System.nanoTime()>=deadline)break;
        }
    }
    private static void view(ServerPlayerEntity p,ServerWorld w,String kind,ShipwreckPiece piece,net.minecraft.structure.StructureStart start,int token){
        var hull=piece.hulls().getFirst();var part=hull.parts.getFirst();
        var mid=part.world(hull.spec.len()/2.0,hull.spec.depth()/2.0,0);int sea=w.getSeaLevel();
        // Vista a partir do través, um pouco acima, perto o bastante para ler o casco através da névoa subaquática.
        double side=Math.toRadians(hull.spec.yaw()+180),dist=hull.spec.len()*.55+7;
        double vx=mid.x+Math.cos(side)*dist,vz=mid.z+Math.sin(side)*dist,vy=piece.kind()==ShipwreckLayout.Kind.BEACHED?mid.y+7:Math.min(sea-2,mid.y+6);
        float yaw=(float)(Math.toDegrees(Math.atan2(mid.z-vz,mid.x-vx))-90),pitch=(float)Math.toDegrees(Math.atan2(vy-mid.y,Math.hypot(mid.x-vx,mid.z-vz)));
        int distance=(int)Math.sqrt(p.getBlockPos().getSquaredDistance(BlockPos.ofFloored(mid)));
        p.teleport(w,vx,vy,vz,yaw,pitch);
        Aetheria.LOGGER.info("[OceanQA] wreck kind={} at={} distance={} hulls={} broken={} roll={} depth={} bounds={}",kind,BlockPos.ofFloored(mid).toShortString(),distance,piece.hulls().size(),hull.spec.broken()>0,(int)hull.spec.roll(),sea-(int)part.oy,start.getBoundingBox());
        reply(p,token,1);
    }
    private SeaQaCommands(){}
}
