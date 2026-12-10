package com.aetheria.puzzle;

import static org.junit.jupiter.api.Assertions.*;

import com.aetheria.puzzle.SunPath.Part;
import org.junit.jupiter.api.Test;

class SunPathTest {
    @Test void eachBrazierKnowsItsPartFromWhereItStands(){
        assertEquals(Part.DAWN,SunPath.part(6,0,0));
        assertEquals(Part.DUSK,SunPath.part(-6,0,0));
        assertEquals(Part.NIGHT,SunPath.part(0,0,-6));
        assertEquals(Part.NIGHT,SunPath.part(0,0,6));
        assertEquals(Part.NOON,SunPath.part(0,6,0));
        // a brazier by every wall: in each of the four turns the temple may be placed with, one stands east, one west
        int[][] walls={{6,0,0},{-6,0,0},{0,0,-6},{0,0,6}};
        for(int turn=0;turn<4;turn++){
            int dawn=0,dusk=0,night=0;
            for(var o:walls){int x=o[0],z=o[2];for(int k=0;k<turn;k++){int t=x;x=-z;z=t;}
                var p=SunPath.part(x,o[1],z);if(p==Part.DAWN)dawn++;else if(p==Part.DUSK)dusk++;else if(p==Part.NIGHT)night++;}
            assertEquals(1,dawn,"turn "+turn);assertEquals(1,dusk,"turn "+turn);assertEquals(2,night,"turn "+turn);
        }
    }

    @Test void onlyTheSunsWayOpensIt(){
        int d=0;
        for(Part p:SunPath.ORDER)d=SunPath.light(d,p);
        assertTrue(SunPath.solved(d));
        assertEquals(-1,SunPath.light(0,Part.NOON),"noon before dawn");
        assertEquals(-1,SunPath.light(1,Part.DUSK),"dusk before noon");
        assertEquals(-1,SunPath.light(2,Part.NIGHT),"the night is never lit");
        assertEquals(-1,SunPath.light(0,Part.NIGHT));
        assertEquals(-1,SunPath.light(3,Part.DAWN),"nothing after it is open");
        assertFalse(SunPath.solved(2));
    }

    @Test void everyOtherOrderFails(){
        Part[] all=Part.values();int opened=0;
        for(Part a:all)for(Part b:all)for(Part c:all){
            int d=SunPath.light(SunPath.light(SunPath.light(0,a),b),c);
            if(SunPath.solved(d))opened++;
        }
        assertEquals(1,opened);
    }
}
