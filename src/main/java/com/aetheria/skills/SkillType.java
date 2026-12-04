package com.aetheria.skills;

/** Categoria de comportamento da habilidade. */
public enum SkillType {
    /** Instantanea: paga, aplica efeito, entra em cooldown. */
    ACTIVE,
    /** Liga/desliga; consome recurso continuamente enquanto ativa. */
    TOGGLE,
    /** Sempre ativa, sem custo. */
    PASSIVE,
    /** Ativa com cooldown longo. */
    ULTIMATE
}
