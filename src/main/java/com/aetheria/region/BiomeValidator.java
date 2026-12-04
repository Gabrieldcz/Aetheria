package com.aetheria.region;

import com.aetheria.Aetheria;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Identifier;
import net.minecraft.world.biome.Biome;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Valida, na subida do servidor, que todo bioma pertence a exatamente uma regiao.
 *
 * <p>Nao derruba o servidor: um data pack de terceiros pode adicionar um bioma a duas
 * tags, e derrubar o mundo por isso seria pior que avisar alto no log. O relatorio fica
 * disponivel em {@code /aetheria region check}.</p>
 */
public final class BiomeValidator {

    private static Report lastReport;

    public static void init() {
        ServerLifecycleEvents.SERVER_STARTED.register(BiomeValidator::onServerStarted);
        Aetheria.LOGGER.info("[Aetheria] Validador de biomas registrado ({} regioes).", Region.values().length);
    }

    private static void onServerStarted(MinecraftServer server) {
        lastReport = inspect(server);
        report(lastReport);
    }

    public static Report inspect(MinecraftServer server) {
        Registry<Biome> registry = server.getRegistryManager().get(RegistryKeys.BIOME);

        Set<String> known = new HashSet<>();
        // O marcador interno do TerraBlender nunca é atribuído a terreno jogável.
        List<RegistryEntry.Reference<Biome>> entries = registry.streamEntries()
                .filter(e->!e.registryKey().getValue().toString().equals("terrablender:deferred_placeholder")).toList();
        for (RegistryEntry.Reference<Biome> entry : entries) {
            known.add(entry.registryKey().getValue().toString());
        }

        Map<Region, Set<String>> byRegion = new EnumMap<>(Region.class);
        for (Region region : Region.values()) {
            TagKey<Biome> tag = TagKey.of(RegistryKeys.BIOME,
                    Identifier.of(Aetheria.MOD_ID, region.tagPath()));
            Set<String> biomes = new HashSet<>();
            for (RegistryEntry.Reference<Biome> entry : entries) {
                if (entry.isIn(tag)) {
                    biomes.add(entry.registryKey().getValue().toString());
                }
            }
            byRegion.put(region, biomes);
        }

        return new Report(RegionCoverage.analyze(byRegion, known), byRegion, known.size());
    }

    public static Report getLastReport() {
        return lastReport;
    }

    private static void report(Report report) {
        RegionCoverage.Report coverage = report.coverage();

        if (!coverage.unmapped().isEmpty()) {
            Aetheria.LOGGER.warn("[Aetheria] {} bioma(s) sem regiao: {}",
                    coverage.unmapped().size(), String.join(", ", coverage.unmapped()));
        }
        for (Map.Entry<String, List<Region>> duplicate : coverage.duplicates().entrySet()) {
            Aetheria.LOGGER.error("[Aetheria] Bioma {} pertence a mais de uma regiao: {}",
                    duplicate.getKey(), duplicate.getValue());
        }
        if (!coverage.unknown().isEmpty()) {
            Aetheria.LOGGER.warn("[Aetheria] Tag cita bioma inexistente: {}",
                    String.join(", ", coverage.unknown()));
        }

        Aetheria.LOGGER.info("[Aetheria] {} biomas mapeados em {} regioes ({} associacoes, saude={}).",
                report.knownBiomes(), Region.values().length, coverage.totalTagged(),
                coverage.isHealthy() ? "OK" : "PROBLEMAS");
    }

    /** Resultado da validacao, exposto para log e comando. */
    public record Report(RegionCoverage.Report coverage, Map<Region, Set<String>> byRegion, int knownBiomes) {
    }

    private BiomeValidator() {
    }
}
