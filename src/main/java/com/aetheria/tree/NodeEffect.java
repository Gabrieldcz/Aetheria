package com.aetheria.tree;

/**
 * Efeito de um no.
 *
 * @param kind    tipo do efeito
 * @param value   valor numerico (ignorado em NONE e GRANT_SKILL)
 * @param skillId id da skill liberada (apenas em GRANT_SKILL)
 */
public record NodeEffect(NodeEffectKind kind, double value, String skillId) {

    public static final NodeEffect NONE = new NodeEffect(NodeEffectKind.NONE, 0.0, null);

    public static NodeEffect grantSkill(String skillId) {
        return new NodeEffect(NodeEffectKind.GRANT_SKILL, 0.0, skillId);
    }

    public static NodeEffect attribute(NodeEffectKind kind, double value) {
        if (kind == NodeEffectKind.NONE || kind == NodeEffectKind.GRANT_SKILL) {
            throw new IllegalArgumentException("efeito de atributo invalido: " + kind);
        }
        return new NodeEffect(kind, value, null);
    }

    public boolean grantsSkill() {
        return this.kind == NodeEffectKind.GRANT_SKILL;
    }

    public boolean modifiesAttribute() {
        return this.kind != NodeEffectKind.NONE && this.kind != NodeEffectKind.GRANT_SKILL;
    }
}
