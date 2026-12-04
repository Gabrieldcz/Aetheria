package com.aetheria.dragon;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import java.util.List;
import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/**
 * Six elemental dragons (the mod keeps it at ten at most), each tied to its own lands. One wild dragon at a time
 * finds a player who wanders its lands: it arrives perched on high ground some way off, and only takes to the air
 * when someone comes close.
 */
public final class Dragons {
    public static final EntityType<ElementalDragonEntity> DRAGON=Registry.register(Registries.ENTITY_TYPE,Identifier.of("aetheria","elemental_dragon"),
        EntityType.Builder.create(ElementalDragonEntity::new,SpawnGroup.MONSTER).dimensions(3.2F,2.6F).eyeHeight(2.2F).maxTrackingRange(12).build());
    /** Biome path fragments per element (aetheria biomes first, then the vanilla lands that share their climate). */
    private static final List<List<String>> LANDS=List.of(
        List.of("cume_glacial","frozen_peaks","ice_spikes","snowy_slopes"),
        List.of("basalt_deltas","nether_wastes","crimson_forest"),
        List.of("dunas_de_ossos","desert"),
        List.of("charco_profundo","swamp","mangrove_swamp"),
        List.of("pico_das_tempestades","jagged_peaks","stony_peaks","windswept_hills"),
        List.of("deep_ocean","deep_cold_ocean","deep_lukewarm_ocean","deep_frozen_ocean"),
        List.of("prism_forest"),
        List.of("moonlit_forest","dark_forest"),
        List.of("selva_esmeralda","bosque_da_serpente","jungle","bamboo_jungle","sparse_jungle"),
        List.of("desfiladeiro_rubro","badlands","wooded_badlands","eroded_badlands"));

    public static void init(){
        FabricDefaultAttributeRegistry.register(DRAGON,ElementalDragonEntity.attributes());
        DragonSounds.register();
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playC2S().register(DragonBreathPayload.ID,DragonBreathPayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(DragonBreathPayload.ID,(payload,context)->context.server().execute(()->{
            var p=context.player();if(p.isAlive()&&p.getVehicle() instanceof ElementalDragonEntity d)d.riderBreath(p);}));
        ServerTickEvents.END_SERVER_TICK.register(Dragons::tick);
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server->{LAST_POS.clear();LAST_WORLD.clear();});
        // An ally at its owner's side goes with them through a portal (or any other change of world) instead of being
        // left behind in a dimension that unloads the moment they are gone. One told to wait stays where it was told.
        net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player,origin,destination)->{
            for(var dragon:List.copyOf(origin.getEntitiesByType(DRAGON,d->d.followsAcross(player))))dragon.followAcross(player,destination);
        });
        CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(literal("aetheria").requires(s->s.hasPermissionLevel(2))
            .then(literal("dragon").then(argument("element",com.mojang.brigadier.arguments.StringArgumentType.word())
                .suggests((c,b)->net.minecraft.command.CommandSource.suggestMatching(ElementalDragonEntity.ELEMENTS,b))
                .executes(c->{int el=java.util.Arrays.asList(ElementalDragonEntity.ELEMENTS).indexOf(com.mojang.brigadier.arguments.StringArgumentType.getString(c,"element"));
                    if(el<0)return 0;var dr=spawn(c.getSource().getWorld(),c.getSource().getPosition(),el);return dr==null?0:1;})))
            .then(literal("dragonland").then(argument("biome",com.mojang.brigadier.arguments.StringArgumentType.word()).executes(c->{
                // QA: find the nearest patch of an aetheria biome, stand over it, and report (as the level) 1 + the element whose land it is.
                var p=c.getSource().getPlayerOrThrow();var w=c.getSource().getWorld();String id=com.mojang.brigadier.arguments.StringArgumentType.getString(c,"biome");
                var found=w.locateBiome(b->b.matchesId(Identifier.of("aetheria",id)),p.getBlockPos(),6400,32,64);
                if(found==null){p.addExperienceLevels(-p.experienceLevel);com.aetheria.Aetheria.LOGGER.info("[Dragon] land {} not found",id);return 0;}
                var at=found.getFirst();w.getChunk(at.getX()>>4,at.getZ()>>4);int y=w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,at.getX(),at.getZ());
                p.teleport(w,at.getX()+.5,y+28,at.getZ()-30.5,java.util.Set.of(),0,35);
                int el=elementFor(id);p.addExperienceLevels(el+1-p.experienceLevel);
                com.aetheria.Aetheria.LOGGER.info("[Dragon] land {} at {} ({} blocks) belongs to {}",id,at,Math.round(Math.sqrt(at.getSquaredDistance(c.getSource().getPosition()))),el<0?"nobody":ElementalDragonEntity.ELEMENTS[el]);
                return 1;})))));
    }

    public static int elementFor(String biomePath){
        for(int i=0;i<LANDS.size();i++)for(String land:LANDS.get(i))if(biomePath.equals(land))return i;
        return -1;
    }

    /** Where each player stood a tick ago, to notice a jump no legs can make: a teleport, a far respawn. */
    private static final java.util.Map<java.util.UUID,Vec3d> LAST_POS=new java.util.HashMap<>();
    private static final java.util.Map<java.util.UUID,net.minecraft.registry.RegistryKey<net.minecraft.world.World>> LAST_WORLD=new java.util.HashMap<>();
    /** Blocks in one tick that only a teleport covers. */
    static final double JUMP=64;
    /**
     * An ally at its owner's side goes with them when they are carried far within the same world (a teleport, a
     * waystone, waking at a distant bed): the chunk it stood in stops ticking the moment they are gone, so it could
     * never fly after them. The same guard as for portals applies: only one that was accompanying them, never one
     * told to wait.
     */
    private static void carried(MinecraftServer s){
        var players=s.getPlayerManager().getPlayerList();
        if(LAST_POS.size()>players.size()){var online=new java.util.HashSet<java.util.UUID>();for(var p:players)online.add(p.getUuid());LAST_POS.keySet().retainAll(online);LAST_WORLD.keySet().retainAll(online);}
        for(var p:players){
            var world=p.getWorld().getRegistryKey();Vec3d now=p.getPos(),before=LAST_POS.put(p.getUuid(),now);var worldBefore=LAST_WORLD.put(p.getUuid(),world);
            if(before==null||worldBefore!=world||!p.isAlive()||p.isSpectator()||before.squaredDistanceTo(now)<JUMP*JUMP)continue;
            var w=p.getServerWorld();
            for(var dragon:List.copyOf(w.getEntitiesByType(DRAGON,d->d.followsAcross(p)&&d.squaredDistanceTo(before)<96*96)))dragon.followAcross(p,w);
        }
    }
    private static void tick(MinecraftServer s){
        carried(s);
        if(s.getTicks()%400!=0)return;
        for(var w:s.getWorlds()){
            if(!w.getGameRules().getBoolean(net.minecraft.world.GameRules.DO_MOB_SPAWNING))continue;
            for(var p:w.getPlayers()){
                if(p.isSpectator()||w.random.nextInt(24)!=0)continue;
                int el=elementFor(w.getBiome(p.getBlockPos()).getKey().map(k->k.getValue().getPath()).orElse(""));
                if(el<0)continue;
                if(!w.getEntitiesByClass(ElementalDragonEntity.class,p.getBoundingBox().expand(256),d->true).isEmpty())continue;
                // A few bearings are tried for a place its body actually fits: it used to be put wherever the dice fell,
                // which in the Nether (and for the tide dragon, placed at the player's own height) was often solid rock,
                // and in a chunk not yet loaded was the bottom of the world.
                for(int attempt=0;attempt<6;attempt++){
                    double a=w.random.nextDouble()*Math.PI*2;
                    int x=net.minecraft.util.math.MathHelper.floor(p.getX()+Math.cos(a)*48),z=net.minecraft.util.math.MathHelper.floor(p.getZ()+Math.sin(a)*48);
                    if(!w.isChunkLoaded(new BlockPos(x,p.getBlockY(),z)))continue;
                    double y=el==5?p.getY():w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,x,z);
                    if(el==1)y=p.getY()+2;
                    Vec3d wanted=new Vec3d(x+.5,y,z+.5),spot=freeSpot(w,wanted);
                    // On the surface the top of the terrain is never inside it (only a tree may crowd the spot, and
                    // leaves do not smother): there the old placement stands when no clear box is found.
                    if(spot==null&&el!=1&&el!=5)spot=wanted;
                    if(spot==null)continue;
                    spawn(w,spot,el);break;
                }
            }
        }
    }
    /** The wanted point, or the first place within twelve blocks above it where the dragon's whole body is clear of blocks; null if none. */
    static Vec3d freeSpot(ServerWorld w,Vec3d at){
        var size=DRAGON.getDimensions();
        for(int up=0;up<=12;up+=2){Vec3d p=at.add(0,up,0);if(w.isInBuildLimit(BlockPos.ofFloored(p))&&w.isSpaceEmpty(size.getBoxAt(p)))return p;}
        return null;
    }

    public static ElementalDragonEntity spawn(ServerWorld w,Vec3d at,int element){
        ElementalDragonEntity d;
        try{
            d=DRAGON.create(w);if(d==null)return null;
            d.setElement(element);d.refreshPositionAndAngles(at.x,at.y,at.z,w.random.nextFloat()*360,0);
            w.spawnEntity(d);
        }catch(RuntimeException e){com.aetheria.Aetheria.LOGGER.error("[Dragon] spawn failed",e);throw e;}
        com.aetheria.Aetheria.LOGGER.info("[Dragon] spawned element={} at={}",ElementalDragonEntity.ELEMENTS[element],BlockPos.ofFloored(at));
        return d;
    }
    private Dragons(){}
}
