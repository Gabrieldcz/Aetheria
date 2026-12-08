package com.aetheria.puzzle;

import java.util.Random;

/** F10: one seeded random source for the seal trials (SplitMix64 first, since java.util.Random's first draws barely move between near seeds). */
final class SealMix {
    static Random rng(long seed,int turn,int salt){
        long z=seed*0x9E3779B97F4A7C15L+turn*0xD1B54A32D192ED03L+salt*0x8CB92BA72F3D8DD7L;
        z=(z^(z>>>30))*0xBF58476D1CE4E5B9L;z=(z^(z>>>27))*0x94D049BB133111EBL;return new Random(z^(z>>>31));
    }
    private SealMix(){}
}
