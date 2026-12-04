package com.aetheria.audit;

import com.aetheria.Aetheria;
import com.google.gson.GsonBuilder;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Auditoria explícita de desenvolvimento dos registros carregados; nunca roda em servidores de jogadores. */
public final class ContentAudit {
    public static void init() {
        if (FabricLoader.getInstance().isDevelopmentEnvironment() && Boolean.getBoolean("aetheria.contentAudit"))
            ServerLifecycleEvents.SERVER_STARTED.register(ContentAudit::export);
    }

    private static void export(MinecraftServer server) {
        try {
            var out = Path.of(System.getProperty("aetheria.auditOutput", "../docs/runtime-audit"));
            Files.createDirectories(out);
            var biomes = server.getRegistryManager().get(RegistryKeys.BIOME);
            var structures = server.getRegistryManager().get(RegistryKeys.STRUCTURE);
            var dimensions = new TreeMap<String, Set<String>>();
            for (var world : server.getWorlds()) {
                for (var entry : world.getChunkManager().getChunkGenerator().getBiomeSource().getBiomes()) {
                    entry.getKey().ifPresent(key -> dimensions.computeIfAbsent(key.getValue().toString(), k -> new TreeSet<>())
                            .add(world.getRegistryKey().getValue().toString()));
                }
            }
            var records = new ArrayList<Map<String, Object>>();
            int playable = 0, associations = 0;
            for (var entry : biomes.streamEntries().sorted(Comparator.comparing(e -> e.registryKey().getValue().toString())).toList()) {
                String id = entry.registryKey().getValue().toString();
                boolean excluded = id.equals("terrablender:deferred_placeholder");
                var row = new LinkedHashMap<String, Object>();
                row.put("id", id);
                row.put("dimensions", dimensions.getOrDefault(id, Set.of()));
                row.put("family", family(id));
                row.put("excluded", excluded);
                row.put("exclusion_reason", excluded ? "TerraBlender technical marker; not playable terrain" : "");
                var spawns = new ArrayList<Map<String, Object>>();
                var ids = new TreeSet<String>();
                for (var group : SpawnGroup.values()) {
                    for (var spawn : entry.value().getSpawnSettings().getSpawnEntries(group).getEntries()) {
                        var entityId = Registries.ENTITY_TYPE.getId(spawn.type);
                        if (!entityId.getNamespace().equals("aetheria")) continue;
                        ids.add(entityId.toString());
                        spawns.add(Map.of("id", entityId.toString(), "group", group.getName(),
                                "weight", spawn.getWeight().getValue(), "min", spawn.minGroupSize, "max", spawn.maxGroupSize));
                    }
                }
                var validStructures = new TreeSet<String>();
                for (var s : structures.getEntrySet()) {
                    if (s.getKey().getValue().getNamespace().equals("aetheria") && s.getValue().getValidBiomes().contains(entry))
                        validStructures.add(s.getKey().getValue().toString());
                }
                row.put("existing_natural_creatures", ids);
                row.put("spawn_entries", spawns);
                row.put("existing_registered_structures", validStructures);
                row.put("biome_exclusive_creatures_verified", 0);
                row.put("new_structures_after_08_verified", 0);
                row.put("creature_target", 10);
                row.put("new_structure_target", 6);
                row.put("status", excluded ? "excluded" : "audited_pending_expansion");
                if (!excluded) { playable++; associations += ids.size(); }
                records.add(row);
            }
            var result = new LinkedHashMap<String, Object>();
            result.put("schema_version", 1);
            result.put("minecraft", "1.21.1");
            result.put("source", "loaded_server_registry_after_datapacks_and_biome_modifications");
            result.put("registered_biomes", records.size());
            result.put("included_biomes", playable);
            result.put("required_creature_biome_slots", playable * 10);
            result.put("required_new_structure_biome_slots", playable * 6);
            result.put("existing_spawn_associations_not_unique_species", associations);
            result.put("new_useful_item_target", 50);
            result.put("biomes", records);
            var gson = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
            var blockStates = new TreeMap<String,Map<String,List<String>>>();
            for(var block : Registries.BLOCK) {
                var properties = new TreeMap<String,List<String>>();
                for(var property : block.getStateManager().getProperties())
                    properties.put(property.getName(),propertyValueNames(property));
                blockStates.put(Registries.BLOCK.getId(block).toString(),properties);
            }
            Files.writeString(out.resolve("registered-blockstates.json"),gson.toJson(Map.of("minecraft","1.21.1","source","loaded_block_registry","blocks",blockStates)),StandardCharsets.UTF_8);
            Files.writeString(out.resolve("biome-coverage.json"), gson.toJson(result), StandardCharsets.UTF_8);
            var csv = new StringBuilder("id,family,dimensions,excluded,reason,existing_natural_species,biome_exclusive_verified,new_structures_verified,creature_target,structure_target,status\n");
            for (var row : records) csv.append(row.get("id")).append(',').append(row.get("family")).append(',')
                    .append(((Set<?>)row.get("dimensions")).stream().map(Object::toString).collect(java.util.stream.Collectors.joining("|"))).append(',').append(row.get("excluded")).append(',')
                    .append(row.get("exclusion_reason")).append(',').append(((Set<?>)row.get("existing_natural_creatures")).size())
                    .append(",0,0,10,6,").append(row.get("status")).append('\n');
            Files.writeString(out.resolve("biome-coverage.csv"), csv, StandardCharsets.UTF_8);
            Files.writeString(out.resolve("registered-content.json"), gson.toJson(Map.of(
                    "entities", Registries.ENTITY_TYPE.getIds().stream().filter(i -> i.getNamespace().equals("aetheria")).sorted().map(Object::toString).toList(),
                    "items", Registries.ITEM.getIds().stream().filter(i -> i.getNamespace().equals("aetheria")).sorted().map(Object::toString).toList(),
                    "blocks", Registries.BLOCK.getIds().stream().filter(i -> i.getNamespace().equals("aetheria")).sorted().map(Object::toString).toList())), StandardCharsets.UTF_8);
            Aetheria.LOGGER.info("[ContentAudit] biomes={} creatureSlots={} structureSlots={} export={}", playable, playable * 10, playable * 6, out.toAbsolutePath());
        } catch (Exception error) {
            throw new IllegalStateException("Could not export loaded content inventory", error);
        }
    }

    private static String family(String id) {
        String path = id.substring(id.indexOf(':') + 1);
        if (path.contains("ocean") || path.contains("river")) return "aquatic";
        if (path.contains("caves") || path.equals("deep_dark")) return "cave";
        if (Set.of("nether_wastes", "soul_sand_valley", "crimson_forest", "warped_forest", "basalt_deltas").contains(path)) return "nether";
        if (path.contains("end") || path.equals("small_end_islands")) return "end";
        if (path.contains("forest") || path.contains("taiga") || path.contains("jungle") || path.equals("selva_esmeralda") || path.contains("grove")) return "woodland";
        return path;
    }
    private static <T extends Comparable<T>> List<String> propertyValueNames(net.minecraft.state.property.Property<T> property) {
        return property.getValues().stream().map(property::name).sorted().toList();
    }
    private ContentAudit() { }
}
