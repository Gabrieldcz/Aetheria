package com.aetheria.util;

import java.util.regex.Pattern;

/** Articulações anatômicas, não índices de irmãos fixados nem cubos filhos decorativos. */
public final class CreaturePoseRules {
    private static final Pattern WING=Pattern.compile("(?:wing[lr]|leftwing|rightwing|wing_left|wing_right|left_wing|right_wing|wingleft|wingright)");
    private static final Pattern LEG_DETAIL=Pattern.compile(".*(?:lower|bottom|mid|claw|armor).*?");
    private static final Pattern LEG_HASH=Pattern.compile(".*_[0-9a-f]{8}$");
    private static final Pattern LEG_SEGMENT=Pattern.compile(".*leg[lr][2-9].*");
    public static boolean primaryWing(String n){return WING.matcher(n).matches();}
    public static boolean primaryLeg(String n){
        if(!n.contains("leg")||LEG_DETAIL.matcher(n).matches()||LEG_HASH.matcher(n).matches())return false;
        if(n.startsWith("legtop"))return true;
        return !LEG_SEGMENT.matcher(n).matches();
    }
    public static float phase(String n){
        boolean odd=n.contains("right")||n.contains("leg_fr")||n.contains("leg_bl")||n.contains("backlegl")||n.equals("leg2")||n.equals("leg3")||n.startsWith("legr");
        if(n.startsWith("legtop"))odd=n.contains("r2")^n.endsWith("_1");
        return odd?(float)Math.PI:0;
    }
    private CreaturePoseRules(){}
}
