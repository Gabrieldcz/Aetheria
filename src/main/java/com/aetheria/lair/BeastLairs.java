package com.aetheria.lair;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtLongArray;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.PersistentState;
import net.minecraft.world.gen.structure.Structure;
import java.util.HashSet;
import java.util.Set;
import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/**
 * The Minotaur's arena (Mata Fechada), the Naja's labyrinth (Bosque da Serpente) and the Bell Hall at the bottom of the
 * Forgotten Crypt (generate_crypts.py). When a player walks into a lair
 * whose master was never beaten, the master appears at its heart; once beaten, the lair stays quiet for good.
 */
public final class BeastLairs {
    public static final EntityType<BeastBossEntity> BEAST=Registry.register(Registries.ENTITY_TYPE,Identifier.of("aetheria","forest_beast"),
        EntityType.Builder.create(BeastBossEntity::new,SpawnGroup.MONSTER).dimensions(1.6F,3.4F).eyeHeight(3F).maxTrackingRange(10).build());

    public static final class State extends PersistentState {
        private static final Type<State> TYPE=new Type<>(State::new,State::read,null);
        final Set<Long> beaten=new HashSet<>();
        /** Roots grown over a labyrinth's entrance while someone is held inside (LabyrinthLock), by lair. */
        final java.util.Map<Long,java.util.List<BlockPos>> roots=new java.util.HashMap<>();
        static State get(ServerWorld w){return w.getPersistentStateManager().getOrCreate(TYPE,"aetheria_lairs");}
        private static State read(NbtCompound n,RegistryWrapper.WrapperLookup l){var s=new State();for(long v:n.getLongArray("beaten"))s.beaten.add(v);
            var r=n.getCompound("roots");for(var k:r.getKeys())s.roots.put(Long.parseLong(k),java.util.Arrays.stream(r.getLongArray(k)).mapToObj(BlockPos::fromLong).collect(java.util.stream.Collectors.toCollection(java.util.ArrayList::new)));return s;}
        @Override public NbtCompound writeNbt(NbtCompound n,RegistryWrapper.WrapperLookup l){n.put("beaten",new NbtLongArray(beaten.stream().mapToLong(Long::longValue).toArray()));
            var r=new NbtCompound();roots.forEach((k,v)->r.putLongArray(Long.toString(k),v.stream().mapToLong(BlockPos::asLong).toArray()));n.put("roots",r);return n;}
    }

    public static void init(){
        FabricDefaultAttributeRegistry.register(BEAST,BeastBossEntity.attributes());
        ServerTickEvents.END_SERVER_TICK.register(BeastLairs::tick);
        LabyrinthLock.init();
        CryptQa.init();
        AbyssQa.init();
        CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(literal("aetheria").requires(s->s.hasPermissionLevel(2))
            .then(literal("treasure").executes(c->{
                // QA: step beside the nearest lair treasure chest (lairs may be rotated when placed).
                var p=c.getSource().getPlayerOrThrow();var w=c.getSource().getWorld();int cx=p.getBlockX()>>4,cz=p.getBlockZ()>>4;
                for(int x=cx-6;x<=cx+6;x++)for(int z=cz-6;z<=cz+6;z++){if(!w.isChunkLoaded(x,z))continue;
                    for(var be:w.getChunk(x,z).getBlockEntities().values())if(be instanceof net.minecraft.block.entity.ChestBlockEntity chest&&chest.getCustomName()!=null&&java.util.Arrays.asList(TREASURES).contains(chest.getCustomName().getString())){
                        var at=chest.getPos();p.teleport(w,at.getX()+.5,at.getY()+1,at.getZ()+.5,java.util.Set.of(),p.getYaw(),0);com.aetheria.Aetheria.LOGGER.info("[Lair] treasure at {}",at);return 1;}}
                return 0;}))
            .then(literal("beast").then(argument("kind",com.mojang.brigadier.arguments.StringArgumentType.word())
                .suggests((c,b)->net.minecraft.command.CommandSource.suggestMatching(BeastBossEntity.KINDS,b))
                .executes(c->{int k=java.util.Arrays.asList(BeastBossEntity.KINDS).indexOf(com.mojang.brigadier.arguments.StringArgumentType.getString(c,"kind"));
                    if(k<0)return 0;var b=spawn(c.getSource().getWorld(),BlockPos.ofFloored(c.getSource().getPosition()),k,0);return b==null?0:1;})))));
    }

    static void defeated(ServerWorld w,long lair){if(lair==0)return;var s=State.get(w);s.beaten.add(lair);s.markDirty();com.aetheria.Aetheria.LOGGER.info("[Lair] beaten {}",BlockPos.fromLong(lair));}

    /** Each lair's treasure chest carries its name; the master wakes when someone comes near a chest of an unbeaten lair. */
    private static final String[] TREASURES={"Tesouro do Minotauro","Tesouro da Naja","Tesouro da Cripta","Tesouro do Abismo"};
    private static void tick(MinecraftServer server){
        if(server.getTicks()%40!=0)return;
        var w=server.getOverworld();
        for(var p:w.getPlayers()){
            if(p.isSpectator()||p.isCreative())continue;
            int cx=p.getBlockX()>>4,cz=p.getBlockZ()>>4;
            // Four chunks around: the labyrinth is 80 blocks wide and must be known from its entrance.
            for(int x=cx-4;x<=cx+4;x++)for(int z=cz-4;z<=cz+4;z++){
                if(!w.isChunkLoaded(x,z))continue;
                for(var be:w.getChunk(x,z).getBlockEntities().values()){
                    if(!(be instanceof net.minecraft.block.entity.ChestBlockEntity chest)||chest.getCustomName()==null)continue;
                    int k=java.util.Arrays.asList(TREASURES).indexOf(chest.getCustomName().getString());
                    if(k==1)LabyrinthLock.found(w,chest);
                    if(k<0||chest.getPos().getSquaredDistance(p.getPos())>30*30)continue;
                    long key=chest.getPos().asLong();
                    if(State.get(w).beaten.contains(key))continue;
                    if(!w.getEntitiesByClass(BeastBossEntity.class,new net.minecraft.util.math.Box(chest.getPos()).expand(40),b->b.lair()==key).isEmpty())continue;
                    // The master rises a few steps in front of its treasure, toward the middle of the lair.
                    var heart=k>=1?chest.getPos().offset(chest.getCachedState().get(net.minecraft.block.ChestBlock.FACING),6):chest.getPos().add(-3,0,5);
                    var b=spawn(w,heart,k,key);
                    if(b!=null)p.sendMessage(Text.translatable(k==0?"message.aetheria.lair.wake_minotaur":k==1?"message.aetheria.lair.wake_naja":k==3?"message.aetheria.lair.wake_abyss":"message.aetheria.lair.wake_bell").formatted(k==0?net.minecraft.util.Formatting.RED:k==1?net.minecraft.util.Formatting.GREEN:k==3?net.minecraft.util.Formatting.DARK_AQUA:net.minecraft.util.Formatting.DARK_PURPLE),true);
                }
            }
        }
    }

    public static BeastBossEntity spawn(ServerWorld w,BlockPos at,int kind,long lair){
        var b=BEAST.create(w);if(b==null)return null;
        b.refreshPositionAndAngles(at.getX()+.5,at.getY(),at.getZ()+.5,180,0);b.setup(kind,at,lair);w.spawnEntity(b);
        com.aetheria.Aetheria.LOGGER.info("[Lair] {} awakens at {}",BeastBossEntity.KINDS[kind],at);
        return b;
    }
    private BeastLairs(){}
}
