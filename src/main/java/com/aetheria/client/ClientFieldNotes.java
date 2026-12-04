package com.aetheria.client;
import com.aetheria.network.FieldNotesPayload;
import java.util.Set;
public final class ClientFieldNotes {
    private static Set<String> seen=Set.of(),won=Set.of();
    private static long revision;
    public static long revision(){return revision;}
    public static void update(FieldNotesPayload p){seen=p.discovered();won=p.defeated();revision++;}
    public static boolean discovered(String id){return seen.contains(id);}
    public static boolean defeated(String id){return won.contains(id);}
    public static void reset(){seen=Set.of();won=Set.of();revision++;}
    private ClientFieldNotes(){}
}
