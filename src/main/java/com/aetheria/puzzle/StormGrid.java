package com.aetheria.puzzle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * F10, the Storm Conductors on Olympus's summit (bible: docs/renascimento/PUZZLES.md), pure so tests can drive it: a 5x5
 * grid of copper pieces, straight or bent, each turnable a quarter at a time. The storm enters the top row through one
 * cell's north side (under a lightning rod) and must leave the bottom row through one cell's south side (into a bulb);
 * the answer is a chain of pieces whose ends meet. The layout, the entry and the exit change per world and per turn.
 * Cells are numbered row by row (index = z*SIZE + x); sides are bits N=1, E=2, S=4, W=8.
 */
public final class StormGrid {
    public static final int SIZE=5,CELLS=SIZE*SIZE,N=1,E=2,S=4,W=8,STRAIGHT=0,BENT=1,HINT_AFTER=30;
    /** A layout: the shape of each cell, a rotation that solves it, the starting rotations, entry and exit columns. */
    public record Layout(int[] shape,int[] answer,int[] start,int entry,int exit){}

    /** The sides a piece opens to: a straight piece joins N and S at rotation 0, a bent one N and E; each turn is clockwise. */
    public static int sides(int shape,int rot){int m=shape==STRAIGHT?(N|S):(N|E);for(int i=0;i<(rot&3);i++)m=((m<<1)|(m>>>3))&15;return m;}
    static int opposite(int side){return side==N?S:side==S?N:side==E?W:E;}
    static int step(int cell,int side){int x=cell%SIZE,z=cell/SIZE;
        if(side==N)z--;else if(side==S)z++;else if(side==E)x++;else x--;
        return x<0||z<0||x>=SIZE||z>=SIZE?-1:z*SIZE+x;}

    private static Random rng(long seed,int turn){
        long z=seed*0x9E3779B97F4A7C15L+turn*0x632BE59BD9B4E019L+83;
        z=(z^(z>>>30))*0xBF58476D1CE4E5B9L;z=(z^(z>>>27))*0x94D049BB133111EBL;return new Random(z^(z>>>31));
    }
    /** A new layout: a winding path of at least 9 pieces from entry to exit, the other cells random, every piece turned at random. */
    public static Layout layout(long seed,int turn){
        var r=rng(seed,turn);
        while(true){
            int entry=r.nextInt(SIZE),exit=r.nextInt(SIZE);
            var path=new ArrayList<Integer>();path.add(entry);
            if(!walk(path,exit,r)||path.size()<9)continue;
            int[] shape=new int[CELLS],answer=new int[CELLS],start=new int[CELLS];
            for(int i=0;i<CELLS;i++){shape[i]=r.nextInt(2);answer[i]=r.nextInt(4);}
            for(int k=0;k<path.size();k++){
                int cell=path.get(k),in=k==0?N:side(cell,path.get(k-1)),out=k==path.size()-1?S:side(cell,path.get(k+1));
                int want=in|out;shape[cell]=(want==(N|S)||want==(E|W))?STRAIGHT:BENT;
                for(int rot=0;rot<4;rot++)if(sides(shape[cell],rot)==want){answer[cell]=rot;break;}
            }
            for(int i=0;i<CELLS;i++)start[i]=r.nextInt(4);
            if(connected(shape,start,entry,exit))continue;
            return new Layout(shape,answer,start,entry,exit);
        }
    }
    private static int side(int from,int to){for(int s:new int[]{N,E,S,W})if(step(from,s)==to)return s;throw new IllegalArgumentException();}
    /** Randomised depth-first search for a self-avoiding path to the bottom row's exit cell. */
    private static boolean walk(List<Integer> path,int exit,Random r){
        int cell=path.get(path.size()-1);
        if(cell==(SIZE-1)*SIZE+exit)return true;
        var dirs=new ArrayList<>(List.of(N,E,S,W));Collections.shuffle(dirs,r);
        for(int d:dirs){int next=step(cell,d);if(next<0||path.contains(next))continue;path.add(next);if(walk(path,exit,r))return true;path.remove(path.size()-1);}
        return false;
    }
    /** Whether the storm runs from the entry (north of the top row) to the exit (south of the bottom row). */
    public static boolean connected(int[] shape,int[] rot,int entry,int exit){
        int cell=entry,in=N;boolean[] seen=new boolean[CELLS];
        while(true){
            int open=sides(shape[cell],rot[cell]);if((open&in)==0||seen[cell])return false;seen[cell]=true;
            int out=open&~in;
            if(cell==(SIZE-1)*SIZE+exit&&out==S)return true;
            int next=step(cell,out);if(next<0)return false;
            cell=next;in=opposite(out);
        }
    }
    /** The rotations that join entry to exit from where the pieces are, changing as few as it can along the way; null if none. */
    public static int[] solve(int[] shape,int[] rot,int entry,int exit){
        int[] out=rot.clone();boolean[] seen=new boolean[CELLS];
        return solve(shape,out,seen,entry,N,exit)?out:null;
    }
    private static boolean solve(int[] shape,int[] rot,boolean[] seen,int cell,int in,int exit){
        seen[cell]=true;int was=rot[cell];
        for(int k=0;k<4;k++){int r=(was+k)&3;int open=sides(shape[cell],r);if((open&in)==0)continue;
            int out=open&~in;rot[cell]=r;
            if(cell==(SIZE-1)*SIZE+exit&&out==S)return true;
            int next=step(cell,out);if(next>=0&&!seen[next]&&solve(shape,rot,seen,next,opposite(out),exit))return true;}
        rot[cell]=was;seen[cell]=false;return false;
    }
    /** A cell worth turning next (on a way through), or -1 when already joined. */
    public static int hint(int[] shape,int[] rot,int entry,int exit){
        if(connected(shape,rot,entry,exit))return -1;
        int[] s=solve(shape,rot,entry,exit);if(s==null)return -1;
        for(int i=0;i<CELLS;i++)if(sides(shape[i],s[i])!=sides(shape[i],rot[i]))return i;return -1;
    }
    private StormGrid(){}
}
