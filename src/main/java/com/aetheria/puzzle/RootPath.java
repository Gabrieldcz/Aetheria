package com.aetheria.puzzle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * F10, the Root's Path of the Seal of the Root (bible: docs/renascimento/PUZZLES.md): a 5x5 patch of moss where the
 * root comes in at one edge tile. Walking from there, every moss tile withers under the feet; withering all of them,
 * each once, answers it. Stepping on a withered tile or off the patch makes the moss grow back. The patch is cut from a
 * winding walk, so it always has a way through. Cells are numbered row by row (index = z*SIZE + x).
 */
public final class RootPath {
    public static final int SIZE=5,CELLS=SIZE*SIZE,HINT_AFTER=4;
    public record Patch(boolean[] moss,int start){}

    static int[] near(int c){var l=new ArrayList<Integer>();int x=c%SIZE,z=c/SIZE;
        if(z>0)l.add(c-SIZE);if(x<SIZE-1)l.add(c+1);if(z<SIZE-1)l.add(c+SIZE);if(x>0)l.add(c-1);return l.stream().mapToInt(i->i).toArray();}
    public static boolean adjacent(int a,int b){for(int n:near(a))if(n==b)return true;return false;}
    static boolean edge(int c){int x=c%SIZE,z=c/SIZE;return x==0||z==0||x==SIZE-1||z==SIZE-1;}

    /** A patch from a random self-avoiding walk of 16 to 25 tiles starting at an edge tile; the rest is stone. */
    public static Patch patch(long seed,int turn){
        var r=SealMix.rng(seed,turn,4);
        while(true){
            int start;do start=r.nextInt(CELLS);while(!edge(start));
            var walk=new ArrayList<Integer>();walk.add(start);
            while(true){var options=new ArrayList<Integer>();for(int n:near(walk.get(walk.size()-1)))if(!walk.contains(n))options.add(n);
                if(options.isEmpty())break;Collections.shuffle(options,r);walk.add(options.get(0));}
            if(walk.size()<16)continue;
            boolean[] moss=new boolean[CELLS];for(int c:walk)moss[c]=true;
            return new Patch(moss,start);
        }
    }
    /** Where the walker is after stepping on a tile: the new trail, or null if that step makes the moss grow back. */
    public static List<Integer> step(Patch p,List<Integer> trail,int cell){
        if(cell<0||!p.moss()[cell])return null;
        if(trail.isEmpty())return cell==p.start()?List.of(cell):null;
        if(trail.contains(cell)||!adjacent(trail.get(trail.size()-1),cell))return null;
        var out=new ArrayList<>(trail);out.add(cell);return out;
    }
    public static int mossCount(Patch p){int n=0;for(boolean b:p.moss())if(b)n++;return n;}
    public static boolean done(Patch p,List<Integer> trail){return trail.size()==mossCount(p);}
    /** A full walk from the start, or null (never, for dealt patches). */
    public static List<Integer> solve(Patch p){var trail=new ArrayList<Integer>();trail.add(p.start());return dfs(p,trail)?trail:null;}
    private static boolean dfs(Patch p,List<Integer> trail){
        if(trail.size()==mossCount(p))return true;
        for(int n:near(trail.get(trail.size()-1)))if(p.moss()[n]&&!trail.contains(n)){trail.add(n);if(dfs(p,trail))return true;trail.remove(trail.size()-1);}
        return false;
    }
    private RootPath(){}
}
