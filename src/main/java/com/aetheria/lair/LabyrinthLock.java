package com.aetheria.lair;

import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import java.util.*;

/**
 * O labirinto da Naja prende quem entra. Entrar a desperta no coração e raízes crescem sobre a entrada; um jogador
 * que sai do labirinto de qualquer jeito (por cima das paredes, através delas, com uma pérola do ender) é puxado de volta para onde estava por último,
 * até a Naja cair. Morrer, sair do mundo ou do servidor encerra a prisão; as raízes se abrem quando ninguém mais está preso.
 * O labirinto é encontrado pelo baú nomeado, cuja tampa fica voltada para o coração (tools/generate_lairs.py), então funciona girado.
 */
public final class LabyrinthLock {
    /** Geometria do labirinto de tools/generate_lairs.py: lado, espessura da parede, altura da parede, posição do baú no modelo. */
    static final int SIZE=80,WALL=2,HEIGHT=9,CHEST_X=39,CHEST_Z=33,HEART=6;
    static final String TREASURE="Tesouro da Naja";

    record Maze(long key,BlockBox box,BlockPos heart){
        boolean inside(BlockPos p){return p.getX()>=box.getMinX()+WALL&&p.getX()<=box.getMaxX()-WALL&&p.getZ()>=box.getMinZ()+WALL&&p.getZ()<=box.getMaxZ()-WALL&&p.getY()>=box.getMinY()&&p.getY()<=box.getMaxY()+3;}
        boolean within(BlockPos p){return p.getX()>=box.getMinX()&&p.getX()<=box.getMaxX()&&p.getZ()>=box.getMinZ()&&p.getZ()<=box.getMaxZ()&&p.getY()>=box.getMinY()-4&&p.getY()<=box.getMaxY()+6;}
    }
    private static final class Hold{final Maze maze;BlockPos safe;Hold(Maze m,BlockPos at){maze=m;safe=at;}}

    private static final Map<Long,Maze> MAZES=new HashMap<>();
    private static final Map<UUID,Hold> HELD=new HashMap<>();
    /** Blocos de raiz crescidos sobre a entrada de cada labirinto, para que sejam removidos mesmo depois de um reinício. */
    private static final Map<Long,List<BlockPos>> ROOTS=new HashMap<>();

    static void init(){
        ServerTickEvents.END_SERVER_TICK.register(LabyrinthLock::tick);
        ServerPlayerEvents.AFTER_RESPAWN.register((old,now,alive)->HELD.remove(now.getUuid()));
        ServerPlayConnectionEvents.DISCONNECT.register((h,s)->HELD.remove(h.player.getUuid()));
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s->{MAZES.clear();HELD.clear();ROOTS.clear();});
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(net.minecraft.server.command.CommandManager.literal("aetheria").requires(s->s.hasPermissionLevel(2))
            .then(net.minecraft.server.command.CommandManager.literal("labyrinth")
                .then(net.minecraft.server.command.CommandManager.literal("info").executes(c->info(c.getSource().getPlayerOrThrow())))
                .then(net.minecraft.server.command.CommandManager.literal("go").then(net.minecraft.server.command.CommandManager.argument("steps",com.mojang.brigadier.arguments.IntegerArgumentType.integer(-64,64))
                    .executes(c->go(c.getSource().getPlayerOrThrow(),com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"steps"))))))));
    }

    /** QA: o labirinto mais próximo, encontrado pelo baú nos chunks carregados em volta do jogador. */
    private static Maze nearest(ServerPlayerEntity p){
        var w=p.getServerWorld();int cx=p.getBlockX()>>4,cz=p.getBlockZ()>>4;
        for(int x=cx-7;x<=cx+7;x++)for(int z=cz-7;z<=cz+7;z++){if(!w.isChunkLoaded(x,z))continue;
            for(var be:w.getChunk(x,z).getBlockEntities().values())if(be instanceof ChestBlockEntity chest&&chest.getCustomName()!=null&&TREASURE.equals(chest.getCustomName().getString())){
                found(w,chest);return maze(chest);}}
        return null;
    }
    /** O meio da abertura da entrada (aberta ou fechada por raízes) e a direção para dentro do labirinto. */
    private static BlockPos[] entrance(ServerWorld w,Maze m){
        var b=m.box;int y=b.getMinY()+2,n=0;long sx=0,sz=0;
        for(int x=b.getMinX();x<=b.getMaxX();x++)for(int z=b.getMinZ();z<=b.getMaxZ();z++){
            boolean edge=x<b.getMinX()+WALL||x>b.getMaxX()-WALL||z<b.getMinZ()+WALL||z>b.getMaxZ()-WALL;if(!edge)continue;
            var st=w.getBlockState(new BlockPos(x,y,z));if(st.isAir()||st.isOf(Blocks.MANGROVE_ROOTS)){sx+=x;sz+=z;n++;}}
        if(n==0)return null;
        var at=new BlockPos((int)(sx/n),y,(int)(sz/n));int dx=b.getCenter().getX()-at.getX(),dz=b.getCenter().getZ()-at.getZ();
        var in=Math.abs(dx)>Math.abs(dz)?(dx>0?Direction.EAST:Direction.WEST):(dz>0?Direction.SOUTH:Direction.NORTH);
        return new BlockPos[]{at,new BlockPos(in.getVector())};
    }
    /** Bits do nível: 1 labirinto com 80 de largura, 2 parede externa com pelo menos 9 de altura, 4 jogador preso, 8 entrada com raízes, 16 Naja viva, 32 entrada aberta, 64 jogador dentro do labirinto. */
    private static int info(ServerPlayerEntity p){
        var w=p.getServerWorld();var m=nearest(p);if(m==null){com.aetheria.Aetheria.LOGGER.info("[LabyrinthQA] no labyrinth near {}",p.getBlockPos());p.addExperienceLevels(-p.experienceLevel);return 0;}
        var b=m.box;int h=0;for(int y=b.getMinY()+2;y<=b.getMaxY();y++)if(!w.getBlockState(new BlockPos(b.getMinX(),y,b.getMinZ())).isAir())h++;
        var gate=entrance(w,m);boolean rooted=gate!=null&&w.getBlockState(gate[0]).isOf(Blocks.MANGROVE_ROOTS),open=gate!=null&&w.getBlockState(gate[0]).isAir();
        boolean naja=!w.getEntitiesByClass(BeastBossEntity.class,new net.minecraft.util.math.Box(m.heart).expand(64),e->e.lair()==m.key&&e.isAlive()).isEmpty();
        int bits=(b.getBlockCountX()==SIZE&&b.getBlockCountZ()==SIZE?1:0)|(h>=HEIGHT?2:0)|(held(p.getUuid())?4:0)|(rooted?8:0)|(naja?16:0)|(open?32:0)|(m.inside(p.getBlockPos())?64:0);
        com.aetheria.Aetheria.LOGGER.info("[LabyrinthQA] box={} size={}x{} wallHeight={} entrance={} held={} roots={} naja={} player={} bits={}",b,b.getBlockCountX(),b.getBlockCountZ(),h,gate==null?null:gate[0],held(p.getUuid()),roots(),naja,p.getBlockPos(),bits);
        p.addExperienceLevels(bits-p.experienceLevel);return bits;
    }
    /** QA: fica na entrada, o número dado de passos para dentro (negativo: do lado de fora), de frente para o labirinto. */
    private static int go(ServerPlayerEntity p,int steps){
        var w=p.getServerWorld();var m=nearest(p);if(m==null)return 0;var gate=entrance(w,m);if(gate==null)return 0;
        var at=gate[0].add(gate[1].multiply(steps));if(steps<0)at=at.withY(w.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING,at.getX(),at.getZ()));
        float yaw=Direction.fromVector(gate[1].getX(),0,gate[1].getZ()).asRotation();
        p.teleport(w,at.getX()+.5,at.getY(),at.getZ()+.5,Set.of(),yaw,10);
        com.aetheria.Aetheria.LOGGER.info("[LabyrinthQA] go {} -> {}",steps,at);return 1;
    }

    /** QA: se há um jogador preso, e quantos blocos de raiz fecham as entradas. */
    public static boolean held(UUID player){return HELD.containsKey(player);}
    public static int roots(){return ROOTS.values().stream().mapToInt(List::size).sum();}

    /** The maze (beaten or not) whose box holds a position, found from a Naja chest in the loaded chunks around it. */
    static Maze mazeAround(ServerWorld w,BlockPos at){
        int cx=at.getX()>>4,cz=at.getZ()>>4;
        for(int x=cx-5;x<=cx+5;x++)for(int z=cz-5;z<=cz+5;z++){if(!w.isChunkLoaded(x,z))continue;
            for(var be:w.getChunk(x,z).getBlockEntities().values())if(be instanceof ChestBlockEntity chest&&chest.getCustomName()!=null&&TREASURE.equals(chest.getCustomName().getString())){
                var m=maze(chest);if(m.within(at))return m;}}
        return null;
    }
    /** The maze of a chest key, if that chest's chunk is loaded. */
    static Maze mazeOf(ServerWorld w,long key){
        var at=BlockPos.fromLong(key);if(!w.isChunkLoaded(at.getX()>>4,at.getZ()>>4))return null;
        return w.getBlockEntity(at) instanceof ChestBlockEntity chest?maze(chest):null;
    }

    /** Chamado pela varredura de baús de BeastLairs: o labirinto em volta de um baú de tesouro da Naja. */
    static void found(ServerWorld w,ChestBlockEntity chest){
        long key=chest.getPos().asLong();
        if(MAZES.containsKey(key)||BeastLairs.State.get(w).beaten.contains(key))return;
        MAZES.put(key,maze(chest));
        var roots=BeastLairs.State.get(w).roots.get(key);
        if(roots!=null&&!ROOTS.containsKey(key))ROOTS.put(key,new ArrayList<>(roots));
    }

    private static Maze maze(ChestBlockEntity chest){
        Direction f=chest.getCachedState().get(ChestBlock.FACING),x=f.rotateYCounterclockwise();
        BlockPos c=chest.getPos();
        BlockPos a=c.offset(x,-CHEST_X).offset(f,-CHEST_Z).down(2),b=c.offset(x,SIZE-1-CHEST_X).offset(f,SIZE-1-CHEST_Z).up(HEIGHT);
        return new Maze(c.asLong(),BlockBox.create(a,b),c.offset(f,HEART));
    }

    private static void tick(MinecraftServer server){
        if(server.getTicks()%5!=0||MAZES.isEmpty()&&ROOTS.isEmpty())return;
        ServerWorld w=server.getOverworld();var state=BeastLairs.State.get(w);
        for(var p:server.getPlayerManager().getPlayerList()){
            var hold=HELD.get(p.getUuid());
            if(p.isCreative()||p.isSpectator()||!p.isAlive()){if(hold!=null)HELD.remove(p.getUuid());continue;}
            if(hold==null){
                if(p.getServerWorld()==w)for(var m:MAZES.values())if(m.inside(p.getBlockPos())&&!state.beaten.contains(m.key)){enter(w,p,m);break;}
                continue;
            }
            Maze m=hold.maze;
            if(state.beaten.contains(m.key)){HELD.remove(p.getUuid());p.sendMessage(Text.translatable("message.aetheria.labyrinth.freed").formatted(net.minecraft.util.Formatting.GREEN),true);continue;}
            BlockPos at=p.getBlockPos();
            if(p.getServerWorld()!=w||!m.within(at)){pullBack(w,p,hold);continue;}
            if(m.inside(at)&&p.isOnGround()&&at.getY()<=m.box.getMinY()+3)hold.safe=at;
            // Ela não pode sumir enquanto alguém está preso: se ela se perdeu (descarregada, removida), volta para o coração.
            if(server.getTicks()%40==0&&w.getEntitiesByClass(BeastBossEntity.class,new net.minecraft.util.math.Box(m.box.getMinX(),m.box.getMinY()-8,m.box.getMinZ(),m.box.getMaxX()+1,m.box.getMaxY()+8,m.box.getMaxZ()+1),e->e.lair()==m.key&&e.isAlive()).isEmpty())
                BeastLairs.spawn(w,m.heart,1,m.key);
        }
        // Labirintos sem ninguém preso reabrem a entrada e são esquecidos quando não há jogador por perto.
        for(var it=MAZES.values().iterator();it.hasNext();){
            var m=it.next();boolean holding=HELD.values().stream().anyMatch(h->h.maze.key==m.key);
            if(!holding&&ROOTS.containsKey(m.key)&&w.isChunkLoaded(m.heart.getX()>>4,m.heart.getZ()>>4))open(w,m.key);
            if(state.beaten.contains(m.key)&&!holding||w.getPlayers().stream().noneMatch(p->p.getBlockPos().getSquaredDistance(m.heart)<160*160))it.remove();
        }
    }

    private static void enter(ServerWorld w,ServerPlayerEntity p,Maze m){
        HELD.put(p.getUuid(),new Hold(m,p.getBlockPos()));
        boolean awake=!w.getEntitiesByClass(BeastBossEntity.class,new net.minecraft.util.math.Box(m.heart).expand(48),e->e.lair()==m.key&&e.isAlive()).isEmpty();
        if(!awake)BeastLairs.spawn(w,m.heart,1,m.key);
        if(!ROOTS.containsKey(m.key))close(w,m);
        p.sendMessage(Text.translatable("message.aetheria.labyrinth.sealed").formatted(net.minecraft.util.Formatting.DARK_GREEN),true);
        com.aetheria.Aetheria.LOGGER.info("[Lair] {} held in the labyrinth at {}",p.getName().getString(),BlockPos.fromLong(m.key));
    }

    private static void pullBack(ServerWorld w,ServerPlayerEntity p,Hold hold){
        var s=hold.safe;
        if(p.hasVehicle())p.stopRiding();
        p.teleport(w,s.getX()+.5,s.getY(),s.getZ()+.5,Set.of(),p.getYaw(),p.getPitch());
        p.setVelocity(0,0,0);p.velocityModified=true;p.fallDistance=0;
        w.spawnParticles(ParticleTypes.SPORE_BLOSSOM_AIR,s.getX()+.5,s.getY()+1,s.getZ()+.5,30,.6,1,.6,0);
        w.playSound(null,s,SoundEvents.BLOCK_ROOTS_PLACE,SoundCategory.HOSTILE,1.2F,.7F);
        p.sendMessage(Text.translatable("message.aetheria.labyrinth.pulled_back").formatted(net.minecraft.util.Formatting.DARK_GREEN),true);
    }

    /** Faz crescer raízes de mangue sobre cada abertura na parede externa (a entrada e qualquer buraco cavado nela). */
    private static void close(ServerWorld w,Maze m){
        var placed=new ArrayList<BlockPos>();var b=m.box;var cur=new BlockPos.Mutable();
        for(int y=b.getMinY()+2;y<b.getMinY()+2+HEIGHT;y++)for(int x=b.getMinX();x<=b.getMaxX();x++)for(int z=b.getMinZ();z<=b.getMaxZ();z++){
            boolean edge=x<b.getMinX()+WALL||x>b.getMaxX()-WALL||z<b.getMinZ()+WALL||z>b.getMaxZ()-WALL;
            if(!edge){z=b.getMaxZ()-WALL;continue;}
            cur.set(x,y,z);var st=w.getBlockState(cur);
            if(st.isAir()||st.isReplaceable()){w.setBlockState(cur,Blocks.MANGROVE_ROOTS.getDefaultState());placed.add(cur.toImmutable());}
        }
        ROOTS.put(m.key,placed);var s=BeastLairs.State.get(w);s.roots.put(m.key,placed);s.markDirty();
        for(int i=0;i<placed.size();i+=3){var at=placed.get(i);w.spawnParticles(ParticleTypes.SPORE_BLOSSOM_AIR,at.getX()+.5,at.getY()+.5,at.getZ()+.5,3,.3,.3,.3,0);}
        w.playSound(null,m.heart,SoundEvents.BLOCK_ROOTS_PLACE,SoundCategory.HOSTILE,2,.6F);
    }

    private static void open(ServerWorld w,long key){
        var placed=ROOTS.remove(key);if(placed==null)return;
        for(var at:placed)if(w.getBlockState(at).isOf(Blocks.MANGROVE_ROOTS))w.setBlockState(at,Blocks.AIR.getDefaultState());
        var s=BeastLairs.State.get(w);s.roots.remove(key);s.markDirty();
    }

    private LabyrinthLock(){}
}
