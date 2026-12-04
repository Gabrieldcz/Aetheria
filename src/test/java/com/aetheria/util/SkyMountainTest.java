package com.aetheria.util;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SkyMountainTest {
    @Test void summitIsFlatAndHighAboveTheClouds(){
        for(int x=-30;x<=30;x+=3)for(int z=-30;z<=30;z+=3)if(x*x+z*z<=SkyMountain.PLATEAU*SkyMountain.PLATEAU)assertEquals(SkyMountain.TOP,SkyMountain.top(x,z));
        // As nuvens vanilla ficam em 192: o cume (e o templo sobre ele) fica bem acima delas, abaixo do limite de construção.
        assertTrue(SkyMountain.TOP>192+40&&SkyMountain.TOP+40<320);
    }
    @Test void flanksFallToTheFootAndEndInsideTheBuildArea(){
        for(int a=0;a<360;a+=7){double r=Math.toRadians(a);int last=SkyMountain.TOP+5;boolean ended=false;
            for(int d=SkyMountain.PLATEAU+1;d<=SkyMountain.EXTENT+4;d++){
                int x=(int)Math.round(Math.cos(r)*d),z=(int)Math.round(Math.sin(r)*d);int t=SkyMountain.top(x,z);
                if(t==SkyMountain.NONE){ended=true;assertTrue(d<=SkyMountain.EXTENT,"foot beyond the builder at "+a);break;}
                assertTrue(t<=last+3,"no big rise walking down at "+a+"/"+d);last=Math.min(last,t);
                int b=SkyMountain.bottom(x,z);assertTrue(b<t&&b>=SkyMountain.BOTTOM_MIN,"underside below the surface");
            }
            assertTrue(ended,"the mountain ends at "+a);
        }
    }
    @Test void crustHidesEveryHollowAndStaysThin(){
        long blocks=0,columns=0;
        for(int x=-SkyMountain.EXTENT;x<=SkyMountain.EXTENT;x++)for(int z=-SkyMountain.EXTENT;z<=SkyMountain.EXTENT;z++){
            int t=SkyMountain.top(x,z);if(t==SkyMountain.NONE)continue;columns++;
            int b=SkyMountain.bottom(x,z);int up=Math.max(b,SkyMountain.crustFloor(x,z,t)),lo=Math.min(t,SkyMountain.crustCeiling(x,z,b));
            blocks+=t-up+1+Math.max(0,Math.min(lo,up-1)-b+1);
            // Toda face vizinha que a coluna mostra (entre o topo do vizinho e o nosso) é crosta sólida.
            for(int[] o:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){int n=SkyMountain.top(x+o[0],z+o[1]);if(n!=SkyMountain.NONE&&n<t)assertTrue(up<=n+1,"hollow shows at "+x+","+z);}
        }
        // Uma montanha maciça teria vários milhões de blocos; a crosta a mantém bem abaixo de um milhão.
        assertTrue(blocks<900_000,"crust blocks "+blocks+" over "+columns+" columns");
    }
}
