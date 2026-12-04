package com.aetheria.trial;

/**
 * Uma onda de mobs.
 *
 * @param mobId id de entidade (ex.: aetheria:root_stalker)
 * @param count quantos spawnam
 */
public record TrialWave(String mobId, int count) {

    public TrialWave {
        if (mobId == null || mobId.isBlank()) {
            throw new IllegalArgumentException("mobId vazio");
        }
        if (count <= 0) {
            throw new IllegalArgumentException("onda sem mobs: " + mobId);
        }
    }
}
