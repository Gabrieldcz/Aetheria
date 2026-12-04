package com.aetheria.city;
import java.util.*;
/** Uma entrada suprimida é consumida: esperar lá dentro nunca repete o título. */
public final class CityEntryTracker {
    private String current="";
    private final Map<String,Long> last=new HashMap<>();
    public boolean enter(String id,long tick){
        if(id.equals(current))return false;
        current=id;
        if(id.isEmpty() || tick-last.getOrDefault(id,Long.MIN_VALUE/2)<1200)return false;
        last.put(id,tick);return true;
    }
}
