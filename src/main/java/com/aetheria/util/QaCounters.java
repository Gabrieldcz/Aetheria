package com.aetheria.util;

import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Conta coisas que aconteceram dentro da IA e das habilidades (uma investida, uma parede quebrada, um tiro devolvido) para que uma
 * execução de QA isolada possa verificar o que de fato aconteceu em vez do que uma captura de tela parece mostrar. Desligado fora de
 * {@code -Daetheria.isolatedQa=true} num ambiente de desenvolvimento: um teste booleano por chamada e nada mais.
 */
public final class QaCounters {
    private static final boolean ENABLED=enabled();
    private static final Map<String,AtomicInteger> COUNTS=new ConcurrentHashMap<>();
    private static boolean enabled(){
        try{return net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment()&&Boolean.getBoolean("aetheria.isolatedQa");}
        catch(Throwable outsideTheGame){return false;}
    }
    /** Whether an isolated QA run is counting: for the few places that also log what they counted. */
    public static boolean on(){return ENABLED;}
    public static void bump(String key){if(ENABLED)COUNTS.computeIfAbsent(key,k->new AtomicInteger()).incrementAndGet();}
    public static int get(String key){var c=COUNTS.get(key);return c==null?0:c.get();}
    public static Map<String,Integer> all(){var out=new TreeMap<String,Integer>();COUNTS.forEach((k,v)->out.put(k,v.get()));return out;}
    public static void clear(){COUNTS.clear();}
    private QaCounters(){}
}
