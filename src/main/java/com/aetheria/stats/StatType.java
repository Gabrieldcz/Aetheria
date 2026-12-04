package com.aetheria.stats;

import java.util.Arrays;
import java.util.Optional;

/**
 * Os cinco atributos primarios do jogador.
 *
 * <p>Classe Java pura (sem tipos do Minecraft) para poder ser testada em unidade.</p>
 */
public enum StatType {
    STRENGTH("strength"),
    VITALITY("vitality"),
    DEXTERITY("dexterity"),
    ARCANE("arcane"),
    LUCK("luck");

    private final String id;

    StatType(String id) {
        this.id = id;
    }

    public String id() {
        return this.id;
    }

    public String translationKey() {
        return "stat.aetheria." + this.id;
    }

    public static Optional<StatType> byId(String id) {
        return Arrays.stream(values()).filter(type -> type.id.equals(id)).findFirst();
    }
}
