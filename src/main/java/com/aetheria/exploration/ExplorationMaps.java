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
import net.minecraft.registry.entry.RegistryEntryList;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.gen.structure.Structure;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Mapas de Exploração e Tesouro: cria mapas de explorador preenchidos de verdade do Minecraft apontando para cidades de Aetheria,
 * Covis de Feras, Criptas Esquecidas, santuários regionais, naufrágios e torres de vigia.
 * Os resultados ficam em cache por semente do mundo, para que abrir a lista de trocas do mercador continue instantâneo e sem travadas.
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

    public static void clearCache() {
        POS_CACHE.clear();
    }

    public static void init() {
        RegionalShops.setMapSupplier(ExplorationMaps::mapsForShop);
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> clearCache());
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
                                                p.sendMessage(Text.translatable("message.aetheria.map.not_found", id).formatted(Formatting.RED), false);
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

    /** Cria um mapa de exploração aleatório para baús de catacumba / tesouro. */
    public static ItemStack randomTreasureMap(ServerWorld world, BlockPos origin, long seed) {
        if (world == null) return ItemStack.EMPTY;
        int start = Math.floorMod(Long.hashCode(seed), CATACOMB_POOL.size());
        for (int i = 0; i < CATACOMB_POOL.size(); i++) {
            String id = CATACOMB_POOL.get((start + i) % CATACOMB_POOL.size());
            ItemStack stack = createMap(world, id, origin);
            if (!stack.isEmpty()) return stack;
        }
        return ItemStack.EMPTY;
    }

    /** Monta um mapa de explorador preenchido do Minecraft apontando para {@code catalogId}, ou {@link ItemStack#EMPTY} se não for localizável. */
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
                // Recorre às coordenadas planejadas e determinísticas de CitySites quando a cidade ainda não foi gerada.
                var planned = CitySites.plannedPos(world, spec.targetId());
                if (planned != null) found = planned;
            }
        } else if ("structure".equals(spec.targetType())) {
            Identifier sid = Identifier.tryParse(spec.targetId());
            if (sid != null) {
                var reg = world.getRegistryManager().get(RegistryKeys.STRUCTURE);
                var entry = reg.getEntry(RegistryKey.of(RegistryKeys.STRUCTURE, sid));
                if (entry.isPresent()) {
                    var pair = world.getChunkManager().getChunkGenerator().locateStructure(
                            world, RegistryEntryList.of(entry.get()), origin, 100, false);
                    if (pair != null) found = pair.getFirst();
                }
            }
        }
        POS_CACHE.put(cacheKey, Optional.ofNullable(found));
        return found;
    }

    private ExplorationMaps() {
    }
}
