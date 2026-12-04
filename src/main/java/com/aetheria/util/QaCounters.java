package com.aetheria.util;

import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Counts things that happened inside the AI and the abilities (a lunge, a wall smashed, a shot turned back) so an
 * isolated QA run can assert on what really took place instead of on what a screenshot seems to show. Off outside
 * {@code -Daetheria.isolatedQa=true} in a development environment: one boolean test per call and nothing else.
 */
public final class QaCounters {
    private static final boolean ENABLED=enabled();
    private static final Map<String,AtomicInteger> COUNTS=new ConcurrentHashMap<>();
    private static boolean enabled(){
        try{return net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment()&&Boolean.getBoolean("aetheria.isolatedQa");}
        catch(Throwable outsideTheGame){return false;}
    }
    public static void bump(String key){if(ENABLED)COUNTS.computeIfAbsent(key,k->new AtomicInteger()).incrementAndGet();}
    public static int get(String key){var c=COUNTS.get(key);return c==null?0:c.get();}
    public static Map<String,Integer> all(){var out=new TreeMap<String,Integer>();COUNTS.forEach((k,v)->out.put(k,v.get()));return out;}
    public static void clear(){COUNTS.clear();}
    private QaCounters(){}
}
