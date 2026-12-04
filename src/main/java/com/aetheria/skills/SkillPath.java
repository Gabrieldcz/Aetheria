package com.aetheria.skills;

/** Os tres caminhos da arvore de habilidades. */
public enum SkillPath {
    /** No central, sem caminho. */
    CORE("core"),
    IRON("iron"),
    ETHER("ether"),
    VEIL("veil");

    private final String id;

    SkillPath(String id) {
        this.id = id;
    }

    public String id() {
        return this.id;
    }
}
