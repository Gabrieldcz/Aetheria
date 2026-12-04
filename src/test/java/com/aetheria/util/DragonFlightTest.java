package com.aetheria.util;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.aetheria.util.DragonFlight.*;

class DragonFlightTest {
    @Test void aRiddenDragonTakesOffAndTouchesDownOnTheSameRuleOnBothSides(){
        assertTrue(wantsUp(-25,1));assertFalse(wantsUp(-25,0));assertFalse(wantsUp(0,1));
        // No chão, ele só sai quando pedem; sem chão embaixo, está voando, pedindo ou não.
        assertFalse(takesOff(true,0,1));assertTrue(takesOff(true,-30,1));assertTrue(takesOff(false,40,0));
        // Pouso: nariz para baixo, ou rédeas soltas. Nunca enquanto o cavaleiro pede o céu, nunca no ar.
        assertTrue(lands(true,35,1));assertTrue(lands(true,0,0));assertTrue(lands(true,5,-1));
        assertFalse(lands(true,-30,1));assertFalse(lands(false,60,0));
        // Raspar o chão em velocidade com a cabeça nivelada ainda é voo (a regra antiga, mantida).
        assertFalse(lands(true,0,1));assertFalse(lands(true,20,1));
        // As mesmas entradas nunca podem ao mesmo tempo decolar e pousar.
        for(float pitch=-90;pitch<=90;pitch+=5)for(float forward=-1;forward<=1;forward++)
            assertFalse(lands(true,pitch,forward)&&takesOff(true,pitch,forward),pitch+" "+forward);
    }
    @Test void theBodyTurnsAtADragonsPaceAndNeverPastTheRider(){
        assertTrue(turnRate(true,1.3)<turnRate(true,0));assertTrue(turnRate(true,0)<turnRate(false,0)); // aberto em velocidade, rápido pairando, mais rápido a pé
        assertEquals(4.5F,turnRate(true,5),1e-6);assertEquals(10F,turnRate(true,0),1e-6);
        // Uma correção pequena é feita na hora; uma grande é distribuída em vários ticks, pelo caminho mais curto.
        assertEquals(3,turn(0,3,true,1),1e-4);
        float step=turn(0,170,true,1);assertEquals(6,step,1e-4);
        assertEquals(-turnRate(true,0),turn(0,-170,true,0),1e-4);
        assertEquals(360-10,turn(360,190,true,0)+0,1e-3); // 360 -> 190 são 170 para a esquerda: um passo de 10
        float yaw=0;int ticks=0;while(Math.abs(yaw-179)>1e-3&&ticks<100){yaw=turn(yaw,179,true,1.3);ticks++;}
        assertTrue(ticks>20&&ticks<50,"a half turn at full speed is a second or two, not a snap: "+ticks);
        // Pairando, a mesma curva leva menos de um segundo.
        yaw=0;ticks=0;while(Math.abs(yaw-179)>1e-3&&ticks<100){yaw=turn(yaw,179,true,0);ticks++;}
        assertTrue(ticks<=18,"hovering half turn: "+ticks);
    }
    @Test void itFlaresBeforeItTouches(){
        assertEquals(-1.2,flare(-1.2,9),1e-9);           // lá no alto o mergulho é do cavaleiro
        assertEquals(.3,flare(.3,0),1e-9);               // subir nunca é desacelerado
        assertEquals(-.1,flare(-1.2,0),1e-9);            // o último bloco é feito com suavidade
        assertTrue(flare(-1.2,1)>flare(-1.2,3));         // mais lento quanto mais perto do chão
        assertEquals(-.05,flare(-.05,0),1e-9);           // já mais lento que o limite: intocado
        double v=-1.2;for(int c=4;c>=0;c--){double f=flare(v,c);assertTrue(f>=v);v=f;}
    }
    @Test void headwayInTheAirIsMeasuredInThreeDimensions(){
        var stall=new Stall();
        // Subir reto por um paredão é avanço: nunca é lido como travado.
        for(int i=0;i<40;i++)assertFalse(stall.sample(0,i*1.2,0,true,8));
        stall.reset();
        // Pressionado contra um teto, tentando: travado depois do limite, e não antes.
        for(int i=0;i<8;i++)assertFalse(stall.sample(5,60,5,true,8),"sample "+i);
        assertTrue(stall.sample(5.1,60.05,5,true,8));assertEquals(8,stall.samples());
        // Pairar de propósito não é estar travado.
        assertFalse(stall.sample(5,60,5,false,8));assertEquals(0,stall.samples());
    }
    @Test void underARoofItFliesBetweenFloorAndCeilingNotAboveTheHeightmap(){
        // Ao ar livre: a altura desejada, mantida longe do terreno ali.
        assertEquals(90,cruise(70,83,7,false,Double.NaN,Double.NaN,2.6),1e-9);
        assertEquals(100,cruise(100,83,7,false,Double.NaN,Double.NaN,2.6),1e-9);
        // O Nether: o "topo do terreno" é o teto de bedrock em 128. Mirar sete acima dele prendia o dragão na rocha.
        double y=cruise(45,128,7,true,34,52,2.6);
        assertTrue(y<52-2.6&&y>34,"between floor and ceiling: "+y);
        // Uma caverna baixa: ele se mantém fora do chão mesmo quando não há espaço para a altura que queria.
        assertEquals(35,cruise(45,128,7,true,34,36,2.6),1e-9);
        // Nada medido: a altura desejada vale.
        assertEquals(45,cruise(45,128,7,true,Double.NaN,Double.NaN,2.6),1e-9);
    }
    @Test void aTameDragonNeverComesDownWhereThereIsNothingToStandOn(){
        // Os casos simples ainda seguem Tactics.follow.
        assertEquals(Follow.TELEPORT,follow(80,0,false,false,0,0,true,false));
        assertEquals(Follow.STAY,follow(5,0,false,false,0,0,true,false));
        assertEquals(Follow.WALK,follow(12,0,false,false,0,0,true,false));
        assertEquals(Follow.FLY,follow(30,0,false,false,0,0,true,false));
        assertEquals(Follow.FLY,follow(12,0,false,false,8,0,true,false));
        assertEquals(Follow.LAND,follow(6,0,true,false,0,0,true,false));
        assertEquals(Follow.FLY,follow(6,0,true,true,0,0,true,false));
        // Dono num barco, numa copa de árvore, num pináculo: sem chão para pousar, então ele paira em vez de cair no mar.
        assertEquals(Follow.HOVER,follow(6,0,true,false,0,0,false,false));
    }
    @Test void aFlightThatLeadsNowhereEndsOnTheGroundOrBesideItsOwner(){
        // Três segundos sem avançar no ar: perto, ele pousa onde está; longe, é levado até o dono.
        assertEquals(Follow.FLY,follow(18,-6,true,false,0,FLIGHT_STUCK-1,false,false));
        assertEquals(Follow.SETTLE,follow(18,-6,true,false,0,FLIGHT_STUCK,false,false));
        assertEquals(Follow.TELEPORT,follow(30,-20,true,false,0,FLIGHT_STUCK,false,false));
        // Pousado, ele espera: não decola de novo contra o mesmo teto, mesmo que a regra simples diga voar.
        assertEquals(Follow.FLY,follow(30,-6,false,false,0,0,false,false));
        assertEquals(Follow.STAY,follow(30,-6,false,false,0,0,false,true));
        assertEquals(Follow.STAY,follow(18,-6,false,false,0,0,false,true));
        assertEquals(Follow.STAY,follow(40,-20,false,false,9,0,false,true));
        // ...mas nunca fica para trás de vez: além de 64 blocos ele é levado junto como sempre.
        assertEquals(Follow.TELEPORT,follow(70,-20,false,false,0,0,false,true));
        // A espera termina quando o dono volta para debaixo do céu, foi para outro lugar ou veio até ele.
        assertTrue(stopsWaiting(true,0,18));assertTrue(stopsWaiting(false,13,18));assertTrue(stopsWaiting(false,0,5));
        assertFalse(stopsWaiting(false,6,18));
    }
    @Test void aWildDragonDoesNotSpendFireOnAWall(){
        assertFalse(abortsBreath(0));assertFalse(abortsBreath(BREATH_BLIND-1));assertTrue(abortsBreath(BREATH_BLIND));
        // Ele circula aberto e alto com linha de visão, e se aproxima e desce conforme somam os segundos sem ela, até um piso.
        assertEquals(16,orbitRadius(0),1e-9);assertEquals(11,orbitHeight(0),1e-9);
        assertTrue(orbitRadius(60)<orbitRadius(0)&&orbitHeight(60)<orbitHeight(0));
        assertEquals(9,orbitRadius(100000),1e-9);assertEquals(5,orbitHeight(100000),1e-9);
        for(int b=0;b<400;b+=20){assertTrue(orbitRadius(b+20)<=orbitRadius(b));assertTrue(orbitHeight(b+20)<=orbitHeight(b));}
    }
    @Test void onFootItNeitherSitsBlindNorLeavesPreyItCanSeeInPeace(){
        // Os motivos antigos para sair do chão continuam valendo.
        assertTrue(leavesGround(241,5,false,false,false,0));assertTrue(leavesGround(50,19,false,false,false,0));
        assertTrue(leavesGround(50,5,true,false,false,0));assertTrue(leavesGround(50,5,false,true,false,0));assertTrue(leavesGround(50,5,false,false,true,0));
        assertFalse(leavesGround(50,5,false,false,false,0));
        // Novo: três segundos sem ver a presa, e ele sai do teto da toca dela.
        assertFalse(leavesGround(70,3,false,false,false,59));assertTrue(leavesGround(70,3,false,false,false,60));
        assertFalse(leavesGround(30,3,false,false,false,200)); // não nos três primeiros segundos depois de pousar
        // Presa à vista que ele não consegue alcançar leva um sopro do chão, assim que ele para de avançar.
        assertTrue(groundBreath(9,true,0,2));assertTrue(groundBreath(13,true,0,5));
        assertFalse(groundBreath(9,false,0,6));  // precisa de linha de visão
        assertFalse(groundBreath(4,true,0,6));   // ao alcance da mordida
        assertFalse(groundBreath(20,true,0,6));  // fora do cone
        assertFalse(groundBreath(9,true,30,6));  // ainda esfriando
        assertFalse(groundBreath(9,true,0,0));   // ainda perseguindo em campo aberto: a luta antiga, sem mudança
        assertFalse(groundBreath(9,true,0,1));
    }
    @Test void theChosenMoveIsCheckedAgainstWhatItCanDoFromThere(){
        // Um sopro não começa contra uma presa sem linha de visão.
        assertEquals(1,wildMove(1,false,true,true));assertEquals(0,wildMove(1,false,false,true));
        // Um pouso vale quando o chão está seco e o último não foi à toa.
        assertEquals(4,wildMove(4,false,false,true));assertEquals(4,wildMove(4,false,true,true));
        // Depois de um pouso inútil, ou sobre a água: um sopro se tiver linha de visão, senão continua circulando.
        assertEquals(1,wildMove(4,true,true,true));assertEquals(0,wildMove(4,true,false,true));
        assertEquals(1,wildMove(4,false,true,false));assertEquals(0,wildMove(4,false,false,false));
        // Mergulhos e rasantes ficam como foram escolhidos.
        assertEquals(2,wildMove(2,true,false,false));assertEquals(3,wildMove(3,true,true,false));
    }
}
