package com.aetheria.stats;

import com.aetheria.util.LevelCurve;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Estado de progressao do jogador: atributos, nivel, XP e pontos livres.
 *
 * <p>Imutavel de proposito. Toda alteracao devolve uma nova instancia, o que elimina a
 * classe de bug mais comum do genero: dois sistemas mutando o mesmo objeto e o
 * modificador de atributo sendo aplicado duas vezes.</p>
 */
public record PlayerStats(
        int strength,
        int vitality,
        int dexterity,
        int arcane,
        int luck,
        int level,
        int xp,
        int statPoints,
        int skillPoints) {

    public static final PlayerStats STARTING = new PlayerStats(
            StatMath.BASE, StatMath.BASE, StatMath.BASE, StatMath.BASE, StatMath.BASE,
            1, 0, 5, 3);

    public static final Codec<PlayerStats> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("schema_version", 0).forGetter(value -> 1),
            Codec.INT.optionalFieldOf("strength", StatMath.BASE).forGetter(PlayerStats::strength),
            Codec.INT.optionalFieldOf("vitality", StatMath.BASE).forGetter(PlayerStats::vitality),
            Codec.INT.optionalFieldOf("dexterity", StatMath.BASE).forGetter(PlayerStats::dexterity),
            Codec.INT.optionalFieldOf("arcane", StatMath.BASE).forGetter(PlayerStats::arcane),
            Codec.INT.optionalFieldOf("luck", StatMath.BASE).forGetter(PlayerStats::luck),
            Codec.INT.optionalFieldOf("level", 1).forGetter(PlayerStats::level),
            Codec.INT.optionalFieldOf("xp", 0).forGetter(PlayerStats::xp),
            Codec.INT.optionalFieldOf("stat_points", 5).forGetter(PlayerStats::statPoints),
            Codec.INT.optionalFieldOf("skill_points", 3).forGetter(PlayerStats::skillPoints)
    ).apply(instance, (version,strength,vitality,dexterity,arcane,luck,level,xp,points,skills) -> new PlayerStats(strength,vitality,dexterity,arcane,luck,level,xp,points,skills)));

    public int get(StatType type) {
        return switch (type) {
            case STRENGTH -> this.strength;
            case VITALITY -> this.vitality;
            case DEXTERITY -> this.dexterity;
            case ARCANE -> this.arcane;
            case LUCK -> this.luck;
        };
    }

    /** Devolve uma copia com o atributo trocado (valor limitado a 0..MAX). */
    public PlayerStats withStat(StatType type, int value) {
        int clamped = StatMath.clamp(value);
        return switch (type) {
            case STRENGTH -> new PlayerStats(clamped, vitality, dexterity, arcane, luck, level, xp, statPoints, skillPoints);
            case VITALITY -> new PlayerStats(strength, clamped, dexterity, arcane, luck, level, xp, statPoints, skillPoints);
            case DEXTERITY -> new PlayerStats(strength, vitality, clamped, arcane, luck, level, xp, statPoints, skillPoints);
            case ARCANE -> new PlayerStats(strength, vitality, dexterity, clamped, luck, level, xp, statPoints, skillPoints);
            case LUCK -> new PlayerStats(strength, vitality, dexterity, arcane, clamped, level, xp, statPoints, skillPoints);
        };
    }

    public PlayerStats addStat(StatType type, int delta) {
        return withStat(type, get(type) + delta);
    }

    /**
     * Gasta um ponto de atributo no atributo informado.
     *
     * @return a mesma instancia se nao houver ponto livre ou se o atributo ja estiver no teto
     */
    public PlayerStats spendPoint(StatType type) {
        if (this.statPoints <= 0 || get(type) >= StatMath.MAX) {
            return this;
        }
        return withStat(type, get(type) + 1).withPoints(this.statPoints - 1, this.skillPoints);
    }

    public PlayerStats withPoints(int statPoints, int skillPoints) {
        return new PlayerStats(strength, vitality, dexterity, arcane, luck,
                level, xp, Math.max(0, statPoints), Math.max(0, skillPoints));
    }

    /** Adiciona XP e recalcula nivel e pontos ganhos. */
    public PlayerStats gainXp(int amount) {
        if (amount <= 0 || this.level >= LevelCurve.MAX_LEVEL) {
            return this;
        }
        int total = (int) Math.min((long) this.xp + amount,
                LevelCurve.totalXpForLevel(LevelCurve.MAX_LEVEL));
        int newLevel = LevelCurve.levelFromTotalXp(total);
        int gainedLevels = newLevel - this.level;
        if (gainedLevels <= 0) {
            return new PlayerStats(strength, vitality, dexterity, arcane, luck, level, total, statPoints, skillPoints);
        }
        int newStatPoints = this.statPoints + gainedLevels;
        int newSkillPoints = this.skillPoints
                + (LevelCurve.skillPointsForLevel(newLevel) - LevelCurve.skillPointsForLevel(this.level));
        return new PlayerStats(strength, vitality, dexterity, arcane, luck,
                newLevel, total, newStatPoints, newSkillPoints);
    }
}
