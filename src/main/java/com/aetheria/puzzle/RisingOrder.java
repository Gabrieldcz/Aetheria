package com.aetheria.puzzle;

/**
 * F10: seals that must be lit in a hidden order (the tide sanctum). The order comes from a seed and is shown only by
 * marks in the world (how many lights stand on each seal), never by text. Pure, so tests can drive it:
 * <ul>
 * <li>{@link #accepts} tells whether a seal may be lit now (the next one in the order);</li>
 * <li>a wrong seal puts every seal out (the caller does that) and counts a failure;</li>
 * <li>after {@link #HINT_AFTER} failures the caller may show which seal comes next ({@link #next});</li>
 * <li>{@link #valid} checks a saved mask: one that is not a prefix of the order (an old world, lit in any order)
 *     is put out, so the puzzle can never be left unsolvable.</li>
 * </ul>
 */
public final class RisingOrder {
    public static final int HINT_AFTER=3;
    private RisingOrder(){}
    public static int[] order(int seals,long seed){return EchoSequence.permutation(seals,seed);}
    /** The seal that must be lit next for this lit mask, or -1 when all are lit. */
    public static int next(int[] order,int mask){int step=Integer.bitCount(mask);return step>=order.length?-1:order[step];}
    public static boolean accepts(int[] order,int mask,int seal){return seal==next(order,mask)&&(mask&(1<<seal))==0;}
    /** Whether the lit seals are exactly the first ones of the order. */
    public static boolean valid(int[] order,int mask){
        int step=Integer.bitCount(mask),want=0;
        for(int i=0;i<Math.min(step,order.length);i++)want|=1<<order[i];
        return step<=order.length&&want==mask;
    }
    /** How many lights mark a seal: its place in the order, from one to the number of seals. */
    public static int marks(int[] order,int seal){for(int i=0;i<order.length;i++)if(order[i]==seal)return i+1;return 0;}
}
