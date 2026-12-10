package com.aetheria.city;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Random;
import org.junit.jupiter.api.Test;

/** F11: the summed-area check of a lot answers exactly as the column-by-column one, everywhere. */
class LotFitTest {
    @Test void summedAreaMatchesTheColumnByColumnCheck(){
        var rnd=new Random(7);
        for(int round=0;round<6;round++){
            var t=new boolean[113][113];
            for(int a=0;a<113;a++)for(int c=0;c<113;c++)t[a][c]=rnd.nextInt(10)<round;
            var sum=CityQuarters.taken(t);
            for(int i=0;i<4000;i++){
                int x=rnd.nextInt(130)-65,z=rnd.nextInt(130)-65,w=6+rnd.nextInt(6),d=6+rnd.nextInt(6);
                assertEquals(slow(t,x,z,w,d),CityQuarters.fits(sum,x,z,w,d),"x="+x+" z="+z+" w="+w+" d="+d);
            }
        }
    }
    private static boolean slow(boolean[][] t,int x,int z,int w,int d){
        for(int a=x;a<x+w;a++)for(int c=z;c<z+d;c++)if(Math.abs(a)>56||Math.abs(c)>56||t[a+56][c+56])return false;
        return true;
    }
}
