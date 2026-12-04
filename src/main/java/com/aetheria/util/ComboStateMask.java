package com.aetheria.util;
import java.util.*;

/**
 * Forma de rede dos estados elementais de um inimigo (um bit por {@link ComboRules.State} mais os ticks que restam a cada um),
 * e o controle, no cliente, do que desenhar acima das cabeças. Puro, então é testado sem o jogo.
 */
public final class ComboStateMask {
    public static final int ALL=(1<<ComboRules.State.values().length)-1;
    public static int bit(ComboRules.State s){return 1<<s.ordinal();}
    public static int mask(Collection<ComboRules.State> states){int m=0;for(var s:states)m|=bit(s);return m;}
    public static EnumSet<ComboRules.State> states(int mask){var out=EnumSet.noneOf(ComboRules.State.class);for(var s:ComboRules.State.values())if((mask&bit(s))!=0)out.add(s);return out;}
    /** Ticks restantes por estado presente, em ordem de ordinal (uma entrada por bit ligado); entradas expiradas ficam de fora dos dois. */
    public record Encoded(int mask,int[] ticks){}
    public static Encoded encode(Map<ComboRules.State,Long> expiry,long now){
        int m=0;var t=new ArrayList<Integer>();
        for(var s:ComboRules.State.values()){Long until=expiry.get(s);if(until!=null&&until>now){m|=bit(s);t.add((int)Math.min(Integer.MAX_VALUE,until-now));}}
        return new Encoded(m,t.stream().mapToInt(Integer::intValue).toArray());
    }
    public record Active(ComboRules.State state,long ticksLeft){}
    /** id da entidade -> tick de expiração por ordinal de estado (0 = ausente), no relógio de quem recebe. Ids desconhecidos simplesmente aparecem vazios. */
    public static final class Tracker {
        private final Map<Integer,long[]> byEntity=new HashMap<>();
        /** Substitui o conjunto inteiro da entidade: uma máscara zero (consumida ou limpa) a esquece. */
        public void apply(int entity,int mask,int[] ticks,long now){
            mask&=ALL;if(mask==0){byEntity.remove(entity);return;}
            var until=new long[ComboRules.State.values().length];int i=0;
            for(var s:ComboRules.State.values())if((mask&bit(s))!=0){int left=ticks!=null&&i<ticks.length?ticks[i]:0;i++;if(left>0)until[s.ordinal()]=now+left;}
            for(long u:until)if(u>0){byEntity.put(entity,until);return;}
            byEntity.remove(entity);
        }
        public List<Active> active(int entity,long now){
            var until=byEntity.get(entity);if(until==null)return List.of();var out=new ArrayList<Active>(2);
            for(var s:ComboRules.State.values()){long u=until[s.ordinal()];if(u>now)out.add(new Active(s,u-now));}
            return out;
        }
        /** Descarta entidades cujos estados todos já se esgotaram. */
        public void prune(long now){byEntity.values().removeIf(until->{for(long u:until)if(u>now)return false;return true;});}
        public Set<Integer> entities(){return Collections.unmodifiableSet(byEntity.keySet());}
        public boolean isEmpty(){return byEntity.isEmpty();}
        public void clear(){byEntity.clear();}
    }
    private ComboStateMask(){}
}
