package com.aetheria.tree;

/** Tipo de efeito concedido por um no da arvore. */
public enum NodeEffectKind {
    /** Nao concede nada: no puramente estrutural (o Despertar). */
    NONE,
    /** Libera uma habilidade do catalogo. */
    GRANT_SKILL,
    /** Modificador permanente em generic.max_health. */
    MAX_HEALTH,
    /** Modificador permanente em generic.attack_damage. */
    ATTACK_DAMAGE,
    /** Modificador permanente em generic.movement_speed. */
    MOVEMENT_SPEED,
    /** Modificador permanente em generic.luck. */
    LUCK
}
