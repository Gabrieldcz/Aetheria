package com.aetheria.client.model;

/** Visão pública dos ids de rig do Submundo (a classe de animação é package-private). */
public final class UnderworldRigs {
    public static boolean contains(String id){return UnderworldAnimations.RIGS.contains(id);}
    private UnderworldRigs(){}
}
