package com.aetheria.exploration;

import com.aetheria.Aetheria;
import com.aetheria.city.CityDiscovery;
import com.aetheria.city.CityRegion;
import com.aetheria.city.CitySites;
import com.aetheria.city.CityWorldState;
import com.aetheria.city.RegionalShops;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.command.CommandSource;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.item.FilledMapItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.map.MapDecorationType;
import net.minecraft.item.map.MapDecorationTypes;
import net.minecraft.item.map.MapState;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.World;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Mapas de Exploração e Tesouro: cria mapas de explorador preenchidos de verdade do Minecraft apontando para cidades de Aetheria,
 * Covis de Feras, Criptas Esquecidas, santuários regionais, naufrágios e torres de vigia.
 * Os resultados ficam em cache por semente do mundo, para que abrir a lista de trocas do mercador continue instantâneo e sem travadas.
 *
 * <p>Structures are looked for a little per tick ({@link StructureSeeker}), never in one go: a map whose target is
 * not known yet is simply not there yet. Every target starts being looked for when the world opens, so merchants
 * have their maps long before a player reaches them, and a catacomb chest receives its map when the search ends.
 */
public final class ExplorationMaps {
    public record TargetSpec(String id, String targetType, String targetId, String nameKey, String loreKey, int tint) {
    }

    public static final Map<String, TargetSpec> CATALOG = buildCatalog();

    private static Map<String, TargetSpec> buildCatalog() {
        var m = new LinkedHashMap<String, TargetSpec>();
        add(m, "city_limiar", "city", "limiar", "map.aetheria.city.limiar", "map.aetheria.lore.city", 0x58B86A);
        add(m, "city_vidral", "city", "vidral", "map.aetheria.city.vidral", "map.aetheria.lore.city", 0x9C6ADE);
        add(m, "city_forjaluto", "city", "forjaluto", "map.aetheria.city.forjaluto", "map.aetheria.lore.city", 0xE67E32);
        add(m, "city_mare_vela", "city", "mare_vela", "map.aetheria.city.mare_vela", "map.aetheria.lore.city", 0x3FA8D6);
        add(m, "city_valcoroa", "city", "valcoroa", "map.aetheria.city.valcoroa", "map.aetheria.lore.city", 0xE8C46A);
        add(m, "arena_minotauro", "structure", "aetheria:arena_minotauro", "map.aetheria.lair.minotaur", "map.aetheria.lore.lair", 0xC44A3B);
        add(m, "labirinto_naja", "structure", "aetheria:labirinto_naja", "map.aetheria.lair.naja", "map.aetheria.lore.lair", 0x56A84C);
        add(m, "cripta_esquecida", "structure", "aetheria:cripta_esquecida", "map.aetheria.crypt.forgotten", "map.aetheria.lore.crypt", 0x7A6A9A);
        add(m, "santuario_abissal", "structure", "aetheria:santuario_abissal", "map.aetheria.sanctuary.abyssal", "map.aetheria.lore.sanctuary", 0x2F7AC4);
        add(m, "astral_sanctum", "structure", "aetheria:astral_sanctum", "map.aetheria.sanctuary.astral", "map.aetheria.lore.sanctuary", 0xA88BFF);
        add(m, "wreck_galleon", "structure", "aetheria:wreck_galleon", "map.aetheria.wreck.galleon", "map.aetheria.lore.wreck", 0x4CA4B8);
        add(m, "mountain_sanctuary", "structure", "aetheria:mountain_sanctuary", "map.aetheria.regional.mountain_sanctuary", "map.aetheria.lore.regional", 0xC8B48A);
        add(m, "forest_lookout", "structure", "aetheria:forest_lookout", "map.aetheria.regional.forest_lookout", "map.aetheria.lore.regional", 0x6CA858);
        return Collections.unmodifiableMap(m);
    }

    private static void add(Map<String, TargetSpec> m, String id, String type, String target, String nameKey, String loreKey, int tint) {
        m.put(id, new TargetSpec(id, type, target, nameKey, loreKey, tint));
    }

    /** ID da loja -> lista de IDs do catálogo de mapas de exploração vendidos por aquele mercador. */
    public static List<String> mapIdsForShop(String shopId) {
        if (shopId == null) return List.of();
        return switch (shopId) {
            case "limiar_provisions" -> List.of("city_vidral", "city_valcoroa", "arena_minotauro", "forest_lookout");
            case "vidral_scholar" -> List.of("city_forjaluto", "cripta_esquecida", "astral_sanctum", "mountain_sanctuary");
            case "mare_vela_cartographer" -> List.of("city_limiar", "wreck_galleon", "santuario_abissal", "city_valcoroa");
            case "valcoroa" -> List.of("labirinto_naja", "cripta_esquecida", "mountain_sanctuary");
            default -> List.of();
        };
    }

    public static final List<String> CATACOMB_POOL = List.of(
            "arena_minotauro", "labirinto_naja", "cripta_esquecida", "santuario_abissal",
            "astral_sanctum", "wreck_galleon", "mountain_sanctuary", "forest_lookout"
    );

    private static final Map<String, Optional<BlockPos>> POS_CACHE = new ConcurrentHashMap<>();
    /** Searches under way, oldest first (server thread only). */
    private static final Map<String, StructureSeeker> SEEKING = new LinkedHashMap<>();
    /** Chests waiting for their map (server thread only; a server that stops in the meantime leaves them without). */
    private static final List<Delivery> DELIVERIES = new ArrayList<>();
    /** What all the searches together may take from one tick. */
    private static final long BUDGET_NANOS = 1_500_000L;

    private record Delivery(RegistryKey<World> dimension, BlockPos chest, int start) {
    }

    public static void clearCache() {
        POS_CACHE.clear();
        SEEKING.clear();
        DELIVERIES.clear();
    }

    public static void init() {
        RegionalShops.setMapSupplier(ExplorationMaps::mapsForShop);
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> clearCache());
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            ServerWorld overworld = server.getOverworld();
            for (TargetSpec spec : CATALOG.values()) if ("structure".equals(spec.targetType())) resolveTarget(overworld, spec, overworld.getSpawnPos());
        });
        ServerTickEvents.END_SERVER_TICK.register(ExplorationMaps::tick);
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, env) ->
                dispatcher.register(CommandManager.literal("aetheria")
                        .requires(src -> src.hasPermissionLevel(2))
                        .then(CommandManager.literal("map")
                                .then(CommandManager.argument("target", StringArgumentType.word())
                                        .suggests((c, b) -> CommandSource.suggestMatching(CATALOG.keySet(), b))
                                        .executes(c -> {
                                            var p = c.getSource().getPlayerOrThrow();
                                            String id = StringArgumentType.getString(c, "target");
                                            ItemStack stack = createMap(p.getServerWorld(), id, p.getBlockPos());
                                            if (stack.isEmpty()) {
                                                boolean seeking = SEEKING.containsKey(p.getServerWorld().getSeed() + "|" + id);
                                                p.sendMessage(Text.translatable(seeking ? "message.aetheria.map.searching" : "message.aetheria.map.not_found", id).formatted(seeking ? Formatting.YELLOW : Formatting.RED), false);
                                                return 0;
                                            }
                                            if (!p.giveItemStack(stack)) p.dropItem(stack, false);
                                            p.sendMessage(Text.translatable("message.aetheria.map.given", stack.getName()).formatted(Formatting.GOLD), false);
                                            return 1;
                                        })))));
    }

    /** Devolve até 3 pilhas de mapa de explorador resolvidas para a loja de um mercador. */
    public static List<ItemStack> mapsForShop(ServerWorld world, String shopId) {
        if (world == null) return List.of();
        ServerWorld overworld = world.getServer().getOverworld();
        BlockPos origin = overworld.getSpawnPos();
        var ids = mapIdsForShop(shopId);
        if (ids.isEmpty()) return List.of();
        var out = new ArrayList<ItemStack>(ids.size());
        for (String id : ids) {
            ItemStack map = createMap(overworld, id, origin);
            if (!map.isEmpty()) out.add(map);
        }
        return out;
    }

    /** Leaves one treasure map in that chest as soon as its target is known: the search never holds a tick. */
    public static void treasureMapInto(ServerWorld world, BlockPos chest, long seed) {
        if (world == null) return;
        DELIVERIES.add(new Delivery(world.getRegistryKey(), chest.toImmutable(), Math.floorMod(Long.hashCode(seed), CATACOMB_POOL.size())));
    }

    private static void tick(MinecraftServer server) {
        if (!SEEKING.isEmpty()) {
            long deadline = System.nanoTime() + BUDGET_NANOS;
            var searches = SEEKING.entrySet().iterator();
            while (searches.hasNext()) {
                var search = searches.next();
                if (!search.getValue().work(deadline)) break;      // out of time: the rest waits for the next tick
                BlockPos found = search.getValue().found();
                POS_CACHE.put(search.getKey(), Optional.ofNullable(found));
                Aetheria.LOGGER.info("[Maps] search over target={} found={} candidates={}", search.getKey().substring(search.getKey().indexOf('|') + 1), found == null ? "none" : found.getX() + "," + found.getZ(), search.getValue().looked());
                searches.remove();
                if (System.nanoTime() >= deadline) break;
            }
        }
        if (!DELIVERIES.isEmpty() && server.getTicks() % 20 == 0) DELIVERIES.removeIf(delivery -> deliver(server, delivery));
    }

    /** True when there is nothing left to wait for. */
    private static boolean deliver(MinecraftServer server, Delivery delivery) {
        ServerWorld world = server.getWorld(delivery.dimension());
        if (world == null) return true;
        BlockPos at = delivery.chest();
        for (int i = 0; i < CATACOMB_POOL.size(); i++) {
            String id = CATACOMB_POOL.get((delivery.start() + i) % CATACOMB_POOL.size());
            Optional<BlockPos> known = POS_CACHE.get(world.getSeed() + "|" + id);
            if (known == null) {
                resolveTarget(world, CATALOG.get(id), at);
                if (!POS_CACHE.containsKey(world.getSeed() + "|" + id)) return false;      // being looked for
                known = POS_CACHE.get(world.getSeed() + "|" + id);
            }
            if (known.isEmpty()) continue;
            if (!world.isChunkLoaded(ChunkSectionPos.getSectionCoord(at.getX()), ChunkSectionPos.getSectionCoord(at.getZ()))) return false;
            if (!(world.getBlockEntity(at) instanceof ChestBlockEntity chest)) return true;
            ItemStack map = createMap(world, id, at);
            if (map.isEmpty()) continue;
            for (int slot = 0; slot < chest.size(); slot++) {
                if (!chest.getStack(slot).isEmpty()) continue;
                chest.setStack(slot, map);
                chest.markDirty();
                Aetheria.LOGGER.info("[Maps] treasure map {} left in the chest at {}", id, at.toShortString());
                break;
            }
            return true;
        }
        return true;
    }

    /** Builds a filled Minecraft explorer map targeting {@code catalogId}, or {@link ItemStack#EMPTY} if unlocatable
     *  or still being looked for. */
    public static ItemStack createMap(ServerWorld world, String catalogId, BlockPos searchOrigin) {
        TargetSpec spec = CATALOG.get(catalogId);
        if (world == null || spec == null) return ItemStack.EMPTY;
        BlockPos target = resolveTarget(world, spec, searchOrigin == null ? world.getSpawnPos() : searchOrigin);
        if (target == null) return ItemStack.EMPTY;

        ItemStack map = FilledMapItem.createMap(world, target.getX(), target.getZ(), (byte) 2, true, true);
        FilledMapItem.fillExplorationMap(world, map);
        RegistryEntry<MapDecorationType> icon = switch (spec.targetType()) {
            case "city" -> MapDecorationTypes.VILLAGE_PLAINS;
            default -> spec.id().startsWith("wreck_") ? MapDecorationTypes.MONUMENT
                    : spec.id().contains("sanctum") || spec.id().contains("sanctuary") ? MapDecorationTypes.MANSION
                    : MapDecorationTypes.RED_X;
        };
        MapState.addDecorationsNbt(map, target, "+", icon);
        map.set(DataComponentTypes.CUSTOM_NAME, Text.translatable(spec.nameKey()).styled(s -> s.withColor(spec.tint()).withItalic(false)));
        map.set(DataComponentTypes.LORE, new LoreComponent(List.of(
                Text.translatable(spec.loreKey(), target.getX(), target.getZ()).formatted(Formatting.GRAY)
        )));
        return map;
    }

    /**
     * Where the nearest structure of that kind is from {@code origin} (to within a region of 1024 blocks), without
     * holding a tick: null while it is still being looked for, empty when there is none within reach. Rumors and the
     * Echo Guide use it; nothing is generated or loaded.
     */
    public static Optional<BlockPos> locate(ServerWorld world, Identifier structure, BlockPos origin) {
        if (world == null || structure == null || origin == null) return Optional.empty();
        String cacheKey = world.getSeed() + "|" + structure + "@" + (origin.getX() >> 10) + "," + (origin.getZ() >> 10);
        Optional<BlockPos> cached = POS_CACHE.get(cacheKey);
        if (cached != null) return cached;
        var entry = world.getRegistryManager().get(RegistryKeys.STRUCTURE).getEntry(RegistryKey.of(RegistryKeys.STRUCTURE, structure));
        if (entry.isEmpty()) return Optional.empty();
        SEEKING.computeIfAbsent(cacheKey, key -> new StructureSeeker(world, entry.get(), origin));
        return null;
    }

    /** The same search done at once, for operator commands and audits only (it holds the tick, but generates nothing). */
    public static Optional<BlockPos> locateNow(ServerWorld world, Identifier structure, BlockPos origin) {
        var entry = world.getRegistryManager().get(RegistryKeys.STRUCTURE).getEntry(RegistryKey.of(RegistryKeys.STRUCTURE, structure));
        if (entry.isEmpty()) return Optional.empty();
        var seeker = new StructureSeeker(world, entry.get(), origin);
        while (!seeker.work(Long.MAX_VALUE)) { }
        return Optional.ofNullable(seeker.found());
    }

    /** The place a map of the catalog points at, if it was already found (a map in someone's hands always was). */
    public static BlockPos knownTarget(ServerWorld world, String catalogId) {
        TargetSpec spec = CATALOG.get(catalogId);
        if (world == null || spec == null) return null;
        if ("city".equals(spec.targetType())) return resolveTarget(world, spec, world.getSpawnPos());
        Optional<BlockPos> cached = POS_CACHE.get(world.getSeed() + "|" + spec.id());
        return cached == null ? null : cached.orElse(null);
    }

    /** The catalog entry whose map carries that name, or null. */
    public static TargetSpec byNameKey(String nameKey) {
        for (TargetSpec spec : CATALOG.values()) if (spec.nameKey().equals(nameKey)) return spec;
        return null;
    }

    /** Where the target is, once known. A structure nobody asked about before starts being looked for and answers null. */
    private static BlockPos resolveTarget(ServerWorld world, TargetSpec spec, BlockPos origin) {
        String cacheKey = world.getSeed() + "|" + spec.id();
        Optional<BlockPos> cached = POS_CACHE.get(cacheKey);
        if (cached != null) return cached.orElse(null);

        BlockPos found = null;
        if ("city".equals(spec.targetType())) {
            CityRegion region = CityWorldState.get(world).cities.get(spec.targetId());
            if (region != null) {
                found = new BlockPos(region.x(), region.y(), region.z());
            } else {
                // Fall back to the planned coordinates while the city is not built; not remembered, the real site may differ.
                return CitySites.plannedPos(world, spec.targetId());
            }
        } else if ("structure".equals(spec.targetType())) {
            Identifier sid = Identifier.tryParse(spec.targetId());
            if (sid != null) {
                var reg = world.getRegistryManager().get(RegistryKeys.STRUCTURE);
                var entry = reg.getEntry(RegistryKey.of(RegistryKeys.STRUCTURE, sid));
                if (entry.isPresent()) {
                    SEEKING.computeIfAbsent(cacheKey, key -> new StructureSeeker(world, entry.get(), origin));
                    return null;
                }
            }
        }
        POS_CACHE.put(cacheKey, Optional.ofNullable(found));
        return found;
    }

    private ExplorationMaps() {
    }
}
