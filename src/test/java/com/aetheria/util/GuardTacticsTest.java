package com.aetheria.util;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.aetheria.util.GuardTactics.*;

class GuardTacticsTest {
    @Test void arrowsLandOnTheMarkAtEveryRangeAnArcherShootsFrom(){
        // Um arqueiro de rua (1,6) e um sentinela de torre (2,4), no plano, morro acima e morro abaixo: o tiro elevado passa a
        // três quartos de bloco do alvo em todo alcance, então as costas de uma aranha são atingidas tão bem quanto o peito de um zumbi.
        for(double speed:new double[]{1.6,2.4})for(double h=6;h<=(speed>2?40:20);h+=2)for(double dy:new double[]{-6,-1,0,2}){
            double[] v=launch(h,dy,0,speed);
            assertEquals(speed,Math.sqrt(v[0]*v[0]+v[1]*v[1]+v[2]*v[2]),1e-9);
            assertTrue(Math.abs(miss(v,h,dy))<.75,"speed "+speed+" h "+h+" dy "+dy+" misses by "+miss(v,h,dy));
        }
        // A fórmula antiga da rua (mira elevada em um quinto da distância) passava por cima de qualquer coisa baixa a meia distância.
        double h=10,old=Math.hypot(h,-.87+h*.2),k=1.6/old;
        assertTrue(miss(new double[]{h*k,(-.87+h*.2)*k,0},h,-.87)>.7);
    }
    @Test void theFlightIsTheLineThatMustBeClear(){
        double[] v=launch(16,0,0,1.6);double[][] f=flight(v,16,2);
        assertArrayEquals(new double[]{0,0,0},f[0],1e-12);
        assertTrue(f.length>=5&&f.length<=12,"legs "+f.length);
        // Ele sobe acima da linha de visão no caminho (o que um lintel ou um piso saliente pega) e volta a descer.
        double top=0;for(var p:f)top=Math.max(top,p[1]);
        assertTrue(top>.6&&top<3,"apex "+top);
        assertTrue(Math.hypot(f[f.length-1][0],f[f.length-1][2])>=16);
        // Os passos só rareiam as amostras: o último ponto é o mesmo.
        double[][] fine=flight(v,16,1);assertArrayEquals(fine[fine.length-1],f[f.length-1],1e-9);
        // Um tiro sem velocidade não entra em laço infinito.
        assertEquals(2,flight(new double[]{0,0,0},10,1).length);
        assertArrayEquals(new double[]{0,0,0},launch(0,0,0,1.6),1e-12);
    }
    @Test void anArcherWithoutALineSidestepsThenClosesIn(){
        assertEquals(1,lineSide(0,1));assertEquals(-1,lineSide(1,1));assertEquals(1,lineSide(2,1));assertEquals(-1,lineSide(0,-1));
        assertEquals(3,NO_LINE_CLOSE_IN);
    }
    @Test void guardsLeaveAFoeTheyCannotReachAndComeBackToItLater(){
        assertFalse(givesUp(0));assertFalse(givesUp(3));assertTrue(givesUp(4));assertTrue(givesUp(9));
        assertTrue(SHUN_TICKS>=100&&SHUN_TICKS<=600);
    }
    @Test void aWedgedCitizenReadsReplansAndNeverPushesAtAWallForLong(){
        assertEquals(Wedge.NONE,wedge(0,true));
        assertEquals(Wedge.READ,wedge(1,false));assertEquals(Wedge.READ,wedge(1,true));
        assertEquals(Wedge.NONE,wedge(2,false));
        assertEquals(Wedge.REPATH,wedge(3,false));
        // Ninguém olhando: colocado no fim do trecho depois de seis segundos. Sendo observado: o trecho é abandonado depois de oito.
        assertEquals(Wedge.JUMP_AHEAD,wedge(6,true));assertEquals(Wedge.NONE,wedge(6,false));assertEquals(Wedge.NONE,wedge(7,false));
        assertEquals(Wedge.ABANDON,wedge(8,false));assertEquals(Wedge.JUMP_AHEAD,wedge(8,true));
        for(int s=1;s<40;s++)assertNotNull(wedge(s,s%2==0));
        assertTrue(WEDGED_LEGS>=2);
    }
    @Test void oneOfTwoInANarrowWayAlwaysYields(){
        assertTrue(yields(9,4));assertFalse(yields(4,9));
        for(int a=0;a<20;a++)for(int b=0;b<20;b++)if(a!=b)assertNotEquals(yields(a,b),yields(b,a));
        assertTrue(DOOR_HOLD>20);
        // Primeiro direto para trás, depois inclinando para cada lado, nunca para a frente.
        assertEquals(0,BACK_OFF[0],1e-12);for(double a:BACK_OFF)assertTrue(Math.abs(a)<=Math.PI/2+1e-9);
    }
    @Test void aWedgedBossStepsBackTowardTheMiddleOfItsArena(){
        // Encostado num pilar a leste do centro: o passo tem uma parte clara para oeste, desviada para o lado escolhido.
        double[] left=unwedge(10,0,0,0,14,0,1),right=unwedge(10,0,0,0,14,0,-1);
        assertEquals(1,Math.hypot(left[0],left[1]),1e-9);assertEquals(1,Math.hypot(right[0],right[1]),1e-9);
        assertTrue(left[0]<-.7&&right[0]<-.7);assertTrue(left[1]*right[1]<0,"the two sides differ");
        // Parado bem em cima do centro, ele dá o passo na direção do alvo em vez de para lugar nenhum.
        double[] mid=unwedge(0,0,0,0,6,0,1);assertTrue(mid[0]>.7);
        double[] none=unwedge(0,0,0,0,0,0,1);assertEquals(1,Math.hypot(none[0],none[1]),1e-9);
        assertTrue(BOSS_STUCK_SAMPLES*5>=20);
    }
    @Test void aBossDoesNotForgetWhoItWasFightingBehindAPillar(){
        assertTrue(holdsTarget(0,true,true));assertTrue(holdsTarget(BOSS_GRUDGE_TICKS,true,true));
        assertFalse(holdsTarget(BOSS_GRUDGE_TICKS+1,true,true));
        // Morto, ou fora da arena, é liberado na hora: nenhuma luta fica mais difícil de abandonar.
        assertFalse(holdsTarget(10,false,true));assertFalse(holdsTarget(10,true,false));
    }

    @Test void aBlowReachesTheSameDistanceAlongEveryBearing(){
        // Two 0.6-wide boxes 1.2 apart straight ahead: 0.6 between them; diagonally, the corners are as far as the sides.
        assertEquals(.6,gap(0,0,.6,.6,1.2,0,1.8,.6),1e-9);
        assertEquals(Math.hypot(.6,.6),gap(0,0,.6,.6,1.2,1.2,1.8,1.8),1e-9);
        assertEquals(0,gap(0,0,1,1,.5,.5,1.5,1.5),1e-9);
        var a=new net.minecraft.util.math.Box(0,0,0,.6,1.8,.6);
        // Straight back three ticks at a walk from .6 apart (1.25): beyond a guard's blade; on the diagonal a widened box reached it.
        assertFalse(reaches(a,new net.minecraft.util.math.Box(1.85,0,0,2.45,1.8,.6),BLOW_REACH,.6));
        assertTrue(reaches(a,new net.minecraft.util.math.Box(1.2,0,0,1.8,1.8,.6),BLOW_REACH,.6));
        // The stalker's bite on prey 1.84 off along a diagonal (DelayedBlowTest): the widened box took it, the gap does not.
        var off=new net.minecraft.util.math.Box(1.9,0,1.9,2.5,1.8,2.5);
        assertTrue(a.expand(1.5,.8,1.5).intersects(off));
        assertFalse(reaches(a,off,1.5,.8));
        assertFalse(reaches(a,new net.minecraft.util.math.Box(.6,3,0,1.2,4.8,.6),BLOW_REACH,.6));
    }
}
