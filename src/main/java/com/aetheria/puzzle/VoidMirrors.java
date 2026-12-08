package com.aetheria.puzzle;

/**
 * F10, the Mirrors of the Seal of the Void (bible: docs/renascimento/PUZZLES.md): a 5x5 floor where some tiles are
 * mirrors, each leaning one of two ways ("/" or "\"); touching one leans it the other way. A beam comes in from the west
 * on one row and runs straight until a mirror turns it; leading it out through the eye on the edge answers it.
 * Cells are numbered row by row (index = z*SIZE + x, z grows south). Exits are numbered: north 0..4 (by x), east 5..9
 * (by z), south 10..14 (by x), west 15..19 (by z). lean 0 = "/", 1 = "\".
 */
public final class VoidMirrors {
    public static final int SIZE=5,CELLS=SIZE*SIZE,HINT_AFTER=12;
    public record Deal(boolean[] mirror,int[] start,int row,int eye){}

    /** Where the beam leaves the floor, entering from the west on a row; the cells it crosses are added to path if given. */
    public static int trace(boolean[] mirror,int[] lean,int row,java.util.List<Integer> path){
        int x=0,z=row,dx=1,dz=0;
        for(int guard=0;guard<4*CELLS;guard++){
            if(x<0)return 15+z;if(x>=SIZE)return 5+z;if(z<0)return x;if(z>=SIZE)return 10+x;
            int c=z*SIZE+x;if(path!=null)path.add(c);
            if(mirror[c]){int ndx,ndz;if(lean[c]==0){ndx=-dz;ndz=-dx;}else{ndx=dz;ndz=dx;}dx=ndx;dz=ndz;}
            x+=dx;z+=dz;
        }
        return -1;
    }
    /** The fewest mirrors to flip (a cell list) so the beam leaves by the eye, or null. */
    public static java.util.List<Integer> solve(boolean[] mirror,int[] lean,int row,int eye){
        var idx=new java.util.ArrayList<Integer>();for(int c=0;c<CELLS;c++)if(mirror[c])idx.add(c);
        java.util.List<Integer> best=null;
        for(int s=0;s<(1<<idx.size());s++){if(best!=null&&Integer.bitCount(s)>=best.size())continue;
            int[] l=lean.clone();var flips=new java.util.ArrayList<Integer>();
            for(int k=0;k<idx.size();k++)if((s>>k&1)==1){int c=idx.get(k);l[c]^=1;flips.add(c);}
            if(trace(mirror,l,row,null)==eye)best=flips;}
        return best;
    }
    public static int hint(boolean[] mirror,int[] lean,int row,int eye){var s=solve(mirror,lean,row,eye);return s==null||s.isEmpty()?-1:s.get(0);}
    /** Seven mirrors, a row and an eye that the start misses and 3 or more flips reach. */
    public static Deal deal(long seed,int turn){
        var r=SealMix.rng(seed,turn,5);
        while(true){boolean[] m=new boolean[CELLS];int placed=0;while(placed<7){int c=r.nextInt(CELLS);if(!m[c]){m[c]=true;placed++;}}
            int[] lean=new int[CELLS];for(int c=0;c<CELLS;c++)lean[c]=r.nextInt(2);int row=r.nextInt(SIZE);
            int eye=r.nextInt(20);if(eye==15+row||trace(m,lean,row,null)==eye)continue;
            var s=solve(m,lean,row,eye);if(s!=null&&s.size()>=3)return new Deal(m,lean,row,eye);}
    }
    private VoidMirrors(){}
}
