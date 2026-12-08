package com.aetheria.puzzle;

import java.util.*;

/**
 * F10, the Sluices of the Seal of the Tide (bible: docs/renascimento/PUZZLES.md): three glass tanks of different
 * heights on the rim, the tallest full. Choosing a tank and then another pours the first into the second until the
 * first is empty or the second full; nothing is lost. Leaving the asked measure in any tank answers it.
 */
public final class TideTanks {
    public static final int TANKS=3,HINT_AFTER=10;
    public record Deal(int[] cap,int goal){ public int[] start(){return new int[]{cap[0],0,0};} }
    static final int[][] SETS={{8,5,3},{9,7,4},{9,5,4},{7,5,3}};

    public static int[] pour(int[] cap,int[] water,int from,int to){
        int[] w=water.clone();if(from==to)return w;int n=Math.min(w[from],cap[to]-w[to]);w[from]-=n;w[to]+=n;return w;
    }
    public static boolean done(int[] water,int goal){for(int v:water)if(v==goal)return true;return false;}
    /** The shortest list of pours {from,to} reaching the goal, or null if none. */
    public static List<int[]> solve(int[] cap,int[] water,int goal){
        var prev=new HashMap<String,Object[]>();var q=new ArrayDeque<int[]>();q.add(water);prev.put(Arrays.toString(water),null);
        while(!q.isEmpty()){int[] w=q.poll();
            if(done(w,goal)){var path=new ArrayList<int[]>();String k=Arrays.toString(w);while(prev.get(k)!=null){Object[] p=prev.get(k);path.add(0,(int[])p[1]);k=(String)p[0];}return path;}
            for(int a=0;a<TANKS;a++)for(int b=0;b<TANKS;b++)if(a!=b){int[] n=pour(cap,w,a,b);String k=Arrays.toString(n);if(!prev.containsKey(k)){prev.put(k,new Object[]{Arrays.toString(w),new int[]{a,b}});q.add(n);}}}
        return null;
    }
    /** A set of tanks and a measure that takes 4 to 9 pours. */
    public static Deal deal(long seed,int turn){
        var r=SealMix.rng(seed,turn,3);
        while(true){int[] cap=SETS[r.nextInt(SETS.length)];int goal=1+r.nextInt(cap[0]-1);
            if(goal==cap[1]||goal==cap[2])continue;
            var d=new Deal(cap,goal);var p=solve(cap,d.start(),goal);if(p!=null&&p.size()>=4&&p.size()<=9)return d;}
    }
    private TideTanks(){}
}
