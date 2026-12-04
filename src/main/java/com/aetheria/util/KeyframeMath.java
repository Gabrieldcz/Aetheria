package com.aetheria.util;

public final class KeyframeMath {
    public static float fraction(float time,float start,float end){return end<=start?0:Math.clamp((time-start)/(end-start),0,1);}
    private KeyframeMath(){}
}
