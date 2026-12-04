package com.aetheria.client.model;

/** Public view of the Underworld rig ids (the animation class is package-private). */
public final class UnderworldRigs {
    public static boolean contains(String id){return UnderworldAnimations.RIGS.contains(id);}
    private UnderworldRigs(){}
}
