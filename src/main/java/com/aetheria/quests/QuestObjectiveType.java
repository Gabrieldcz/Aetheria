package com.aetheria.quests;

/** Tipos de objetivo suportados pelo motor de missoes. */
public enum QuestObjectiveType {
    /** Mata N mobs do tipo alvo. Acumula por evento de morte. */
    KILL_MOB,
    /** Possui N itens do tipo alvo no inventario. Recalculado periodicamente. */
    COLLECT_ITEM,
    /** Alca o nivel de personagem informado. Recalculado periodicamente. */
    REACH_LEVEL,
    /** Conclui a Provação informada (ex.: forest_waves). Avanca por evento. */
    CLEAR_TRIAL,
    VISIT_BIOME,
    VISIT_STRUCTURE,
    TALK_NPC,
    DELIVER_ITEM,
    REACH_LOCATION,
    DEFEAT_BOSS,
    /**
     * Lança N habilidades de classe. Alvo: {@code any}, {@code element:<earth|fire|water|air|ice|void>},
     * {@code class:<id>}, {@code ability:<id>} ou {@code effect:<nome>}. Avança no instante do lançamento
     * (CombatFeed); num alvo {@code any}, cada reação elemental disparada vale por três lançamentos.
     */
    USE_ABILITY,
    /**
     * Dispara N reações elementais em combate. Alvo: {@code any} ou {@code kind:<nome de ComboRules.Kind em minúsculas>}.
     * Conta a reação do próprio jogador e a de um companheiro de clã a até 20 blocos.
     */
    TRIGGER_COMBO,
    /**
     * Realiza um rito num lugar da história: botão direito num bloco dentro do raio do ponto (mesmo formato de alvo de
     * REACH_LOCATION), ficar ali enquanto o rito corre (som, partículas, título). Avança por evento.
     */
    INTERACT_RITUAL,
    /**
     * Tem a criatura registrada no diário de campo. Alvo: {@code aetheria:<página>} (uma página exata) ou
     * {@code #aetheria:<prefixo>} (N páginas distintas que comecem por esse prefixo, ex.: dragões). Recalculado.
     */
    OBSERVE_CREATURE,
    /** Fabrica N unidades do item depois de o passo abrir (estatística vanilla de fabricação; bancada, forja, fornalha). */
    CRAFT_ITEM,
    /**
     * Resiste a N ondas de guardiões num ponto (alvo no formato de REACH_LOCATION; {@code npc} é o tipo de entidade
     * do guardião). A onda começa quando o jogador chega; sair de perto ou morrer encerra a tentativa.
     */
    DEFEND_POINT
}
