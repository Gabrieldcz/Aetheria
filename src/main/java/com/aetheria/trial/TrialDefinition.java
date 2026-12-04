package com.aetheria.trial;

import com.aetheria.region.Region;

import java.util.List;

/**
 * Definicao de uma Provação de Ondas.
 *
 * @param id      identificador em snake_case
 * @param region  regiao a que pertence
 * @param waves   ondas, na ordem
 */
public record TrialDefinition(String id, Region region, List<TrialWave> waves) {

    public TrialDefinition {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("id de provacao vazio");
        }
        if (!id.equals(id.toLowerCase()) || id.contains(" ")) {
            throw new IllegalArgumentException("id de provacao precisa ser snake_case: " + id);
        }
        if (waves.isEmpty()) {
            throw new IllegalArgumentException("provacao sem ondas: " + id);
        }
        waves = List.copyOf(waves);
    }

    public int totalMobs() {
        return this.waves.stream().mapToInt(TrialWave::count).sum();
    }
}
