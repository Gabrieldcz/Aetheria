package com.aetheria.character;
import com.aetheria.tree.TreeRules;
import java.util.*;
import java.util.function.Function;

/** Pure unlock rules of the class and shared trees, plus repair of saved node lists. */
public final class TalentRules {
    public enum State { UNLOCKED, AVAILABLE, EXCLUDED, NEEDS_LEVEL, NEEDS_PREREQUISITE, NEEDS_POINTS, FOREIGN }
    /** Default refund for a saved node id the catalog no longer knows: its real cost is lost with the definition. */
    public static final int UNKNOWN_REFUND=1;
    public static boolean usable(CharacterCatalog.Talent t,String vocation){return t!=null&&(t.general()||t.owner().equals(vocation));}
    public static boolean excluded(CharacterCatalog.Talent t,Set<String> unlocked){for(var id:t.excludes())if(unlocked.contains(id))return true;return false;}
    public static TreeRules.Result check(CharacterCatalog.Talent t,String vocation,Set<String> unlocked,int points,int level){
        if(t==null)return TreeRules.Result.UNKNOWN_NODE;
        if(!usable(t,vocation)||excluded(t,unlocked)&&!unlocked.contains(t.id()))return TreeRules.Result.MISSING_PREREQUISITE;
        return TreeRules.check(t.node(),unlocked,points,level);
    }
    public static State state(CharacterCatalog.Talent t,String vocation,Set<String> unlocked,int points,int level){
        if(!usable(t,vocation))return State.FOREIGN;
        if(unlocked.contains(t.id()))return State.UNLOCKED;
        if(excluded(t,unlocked))return State.EXCLUDED;
        if(!unlocked.containsAll(t.requires()))return State.NEEDS_PREREQUISITE;
        if(level<t.level())return State.NEEDS_LEVEL;
        return points<t.cost()?State.NEEDS_POINTS:State.AVAILABLE;
    }
    public record Repaired(List<String> nodes,int refund,List<String> dropped){}
    /**
     * Keeps saved nodes that still exist, belong to this class (or the shared tree), have their prerequisites kept and
     * do not collide with an exclusive sibling kept earlier. Everything else is dropped and refunded once; running it
     * again on its own output changes nothing.
     */
    public static Repaired repair(List<String> saved,String vocation,Function<String,CharacterCatalog.Talent> lookup){
        var kept=new LinkedHashSet<String>();var dropped=new ArrayList<String>();int refund=0;String origin=vocation+"_origin";kept.add(origin);
        var pending=new ArrayList<CharacterCatalog.Talent>();
        for(String id:new LinkedHashSet<>(saved)){
            if(id.equals(origin))continue;var t=lookup.apply(id);
            if(t==null){dropped.add(id);refund+=UNKNOWN_REFUND;continue;}
            if(!usable(t,vocation)){dropped.add(id);continue;} // another class's node was never paid from this profile
            pending.add(t);
        }
        // Shallow rows first so a child is only kept once its parents are.
        pending.sort(Comparator.comparingInt(CharacterCatalog.Talent::row));
        for(var t:pending){
            if(kept.containsAll(t.requires())&&!excluded(t,kept))kept.add(t.id());else{dropped.add(t.id());refund+=t.cost();}
        }
        // A parent dropped above can strand an already kept child of the same row order only through exclusion; re-check.
        boolean changed=true;while(changed){changed=false;for(var it=kept.iterator();it.hasNext();){String id=it.next();var t=lookup.apply(id);if(t!=null&&!kept.containsAll(t.requires())){it.remove();dropped.add(id);refund+=t.cost();changed=true;}}}
        return new Repaired(List.copyOf(kept),refund,List.copyOf(dropped));
    }
    /** Points spent on every node of the list the catalog knows (origin is free). */
    public static int spent(Collection<String> nodes){int n=0;for(var id:nodes){var t=CharacterCatalog.talent(id);if(t!=null)n+=t.cost();}return n;}
    private TalentRules(){}
}
