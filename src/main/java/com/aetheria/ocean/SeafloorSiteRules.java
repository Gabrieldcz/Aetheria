package com.aetheria.ocean;

import java.util.Arrays;
import java.util.OptionalInt;

public final class SeafloorSiteRules {
    public static OptionalInt base(int[] seabeds,int height,int seaLevel,int cover,int minY,boolean buried) {
        if(seabeds.length==0)return OptionalInt.empty();
        int low=Arrays.stream(seabeds).min().orElseThrow(),high=Arrays.stream(seabeds).max().orElseThrow();
        int base=low-(buried?8:0);
        if(high-low>5 || base<minY+4 || base+height>seaLevel-cover)return OptionalInt.empty();
        return OptionalInt.of(base);
    }
    private SeafloorSiteRules() { }
}
