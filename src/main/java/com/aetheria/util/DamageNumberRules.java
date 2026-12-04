package com.aetheria.util;

import java.util.Locale;

/** How a floating damage number reads, grows and rises. Pure, so the unit tests pin it without a game. */
public final class DamageNumberRules {
    /** Ticks a number lives. */
    public static final int LIFE=26;

    /** 12 for 12.4, 7,2 for 7.2 (a comma for readers who use one), 3 for 3.0: whole numbers from ten up, one decimal below. */
    public static String format(float amount,boolean comma){
        if(!Float.isFinite(amount)||amount<0)amount=0;
        if(amount>=9.95F)return Integer.toString(Math.round(amount));
        String s=String.format(Locale.ROOT,"%.1f",amount);
        if(s.endsWith(".0"))s=s.substring(0,s.length()-2);
        return comma?s.replace('.',','):s;
    }
    /** The size of a number: gently bigger for harder blows (by the logarithm), bigger for a critical hit or a reaction. */
    public static float scale(float amount,boolean crit,boolean reaction,boolean heal){
        float s=.026F*(1F+Math.min(.45F,(float)Math.log10(1+Math.max(0,amount))*.18F));
        if(crit)s*=1.3F;
        if(reaction)s*=1.35F;
        if(heal)s*=.95F;
        return s;
    }
    /**
     * How a number is resized for its distance from the eye. A number is drawn in the world, so untouched it would
     * fill the view at arm's length and vanish across a field: within five blocks it shrinks with the distance (it
     * keeps the size it has at five), and from fourteen blocks on it grows a little to stay readable.
     */
    public static float distanceScale(double blocks){
        if(!(blocks>0))return .35F;
        if(blocks<5)return (float)Math.max(.35,blocks/5);
        return (float)Math.min(1.8,Math.max(1,blocks/14));
    }
    /** Blocks a number has risen after t ticks: quick at first, settling as it fades; never falls back. */
    public static double rise(float t){double k=Math.max(0,Math.min(1,t/LIFE));return 1.05*(1-(1-k)*(1-k));}
    /** Opacity after t ticks: whole for two thirds of its life, then fading to nothing. */
    public static float alpha(float t){return t>LIFE*.66F?Math.max(0F,1F-(t-LIFE*.66F)/(LIFE*.34F)):1F;}

    private DamageNumberRules(){}
}
