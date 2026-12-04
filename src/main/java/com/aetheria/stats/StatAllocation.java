package com.aetheria.stats;

/** Alocação atômica compartilhada pelo handler da GUI e pelos testes de unidade. */
public final class StatAllocation {
    public static PlayerStats allocate(PlayerStats current, int... amounts) {
        if (amounts.length != StatType.values().length) return current;
        long total = 0;
        for (int i = 0; i < amounts.length; i++) {
            if (amounts[i] < 0 || amounts[i] > StatMath.MAX
                    || current.get(StatType.values()[i]) + amounts[i] > StatMath.MAX) return current;
            total += amounts[i];
        }
        if (total == 0 || total > current.statPoints()) return current;
        PlayerStats updated = current;
        for (int i = 0; i < amounts.length; i++) updated = updated.addStat(StatType.values()[i], amounts[i]);
        return updated.withPoints(current.statPoints() - (int) total, current.skillPoints());
    }
    private StatAllocation() { }
}
