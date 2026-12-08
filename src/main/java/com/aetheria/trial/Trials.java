package com.aetheria.trial;

import com.aetheria.region.Region;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Catalogo de provacoes. As ondas de verdade correm no nucleo da masmorra (dungeon/DungeonCoreBlockEntity), que conclui
 * "forest_waves" para a missao provacao_da_mata e anota no historico do jogador (TrialDataAttachment).
 */
public final class Trials {

    private static final List<TrialDefinition> ALL = List.of(
            new TrialDefinition("forest_waves", Region.FOREST, List.of(
                    new TrialWave("aetheria:root_stalker", 2),
                    new TrialWave("aetheria:root_stalker", 3),
                    new TrialWave("aetheria:root_stalker", 4)
            ))
    );

    private static final Map<String, TrialDefinition> BY_ID = new LinkedHashMap<>();

    static {
        for (TrialDefinition definition : ALL) {
            if (BY_ID.put(definition.id(), definition) != null) {
                throw new IllegalStateException("id de provacao duplicado: " + definition.id());
            }
        }
    }

    public static Optional<TrialDefinition> byId(String id) {
        return Optional.ofNullable(BY_ID.get(id));
    }

    public static Optional<TrialDefinition> forRegion(Region region) {
        return ALL.stream().filter(definition -> definition.region() == region).findFirst();
    }

    public static Collection<TrialDefinition> all() {
        return ALL;
    }

    private Trials() {
    }
}
