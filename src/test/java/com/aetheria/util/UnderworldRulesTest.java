package com.aetheria.util;

import org.junit.jupiter.api.Test;
import java.util.*;
import static com.aetheria.util.UnderworldRules.*;
import static org.junit.jupiter.api.Assertions.*;

class UnderworldRulesTest {
    private static Map<Integer,Integer> draws(java.util.function.DoubleFunction<Integer> pick){
        var out=new HashMap<Integer,Integer>();for(int i=0;i<1000;i++)out.merge(pick.apply(i/1000.0),1,Integer::sum);return out;
    }
    @Test void threePhases(){
        assertEquals(1,phase(900,900));assertEquals(1,phase(601,900));assertEquals(2,phase(600,900));assertEquals(2,phase(301,900));assertEquals(3,phase(300,900));assertEquals(3,phase(0,900));
    }
    @Test void hadesReadsTheFight(){
        // De perto: a varrida do bidente domina; nada que precise de distância.
        var close=draws(r->hadesMove(3,0,3,1,false,0,0,r));
        assertTrue(close.getOrDefault(H_SWEEP,0)>close.getOrDefault(H_PHLEGETHON,0));assertFalse(close.containsKey(H_THROW));
        // Longe: o bidente arremessado e as correntes aparecem, a varrida não.
        var far=draws(r->hadesMove(12,0,3,1,false,0,0,r));
        assertTrue(far.containsKey(H_THROW));assertTrue(far.containsKey(H_CHAINS));assertFalse(far.containsKey(H_SWEEP));
        // O elmo e o julgamento esperam suas fases.
        assertFalse(far.containsKey(H_HELM));assertFalse(far.containsKey(H_JUDGEMENT));
        assertTrue(draws(r->hadesMove(6,0,3,2,false,0,0,r)).containsKey(H_HELM));
        var signature=draws(r->hadesMove(6,0,3,3,true,0,0,r));
        assertTrue(signature.get(H_JUDGEMENT)>250,"phase-3 signature turn favours the judgement: "+signature);
        // Quem fica parado atrai a chuva de almas com mais frequência; lacaios só são erguidos quando restam poucos.
        assertTrue(draws(r->hadesMove(6,60,3,1,false,0,0,r)).get(H_SOUL_RAIN)>draws(r->hadesMove(6,0,3,1,false,0,0,r)).get(H_SOUL_RAIN));
        assertFalse(draws(r->hadesMove(6,0,3,1,false,0,0,r)).containsKey(H_RAISE));
        assertTrue(draws(r->hadesMove(6,0,0,1,false,0,0,r)).containsKey(H_RAISE));
    }
    @Test void wendigoAndHagReadTheFight(){
        assertTrue(draws(r->wendigoMove(9,0,1,0,0,r)).get(W_LUNGE)>350);
        assertTrue(draws(r->wendigoMove(3,0,1,0,0,r)).get(W_BREATH)>350);
        assertTrue(draws(r->wendigoMove(6,60,1,0,0,r)).get(W_SPIKES)>draws(r->wendigoMove(6,0,1,0,0,r)).get(W_SPIKES));
        // A bruxa escapa quando encurralada ou ferida, e só ergue o pântano a partir da fase 2.
        assertTrue(draws(r->hagMove(2,3,.9F,1,0,0,r)).get(G_BREW)>300);
        assertTrue(draws(r->hagMove(8,3,.3F,1,0,0,r)).get(G_BREW)>draws(r->hagMove(8,3,.9F,1,0,0,r)).getOrDefault(G_BREW,0));
        assertFalse(draws(r->hagMove(8,3,.9F,1,0,0,r)).containsKey(G_BOG));assertTrue(draws(r->hagMove(8,3,.9F,2,0,0,r)).containsKey(G_BOG));
        assertFalse(draws(r->hagMove(8,3,.9F,1,0,0,r)).containsKey(G_FROGS));
        assertEquals(340,health("wendigo"));assertEquals(280,health("swamp_hag"));
    }
    @Test void zeusReadsTheFight(){
        var close=draws(r->zeusMove(3,0,2,1,1,false,0,0,r));assertTrue(close.get(Z_GUST)>200);assertFalse(close.containsKey(Z_CHAIN));assertFalse(close.containsKey(Z_TEMPEST));
        var far=draws(r->zeusMove(12,0,2,1,1,false,0,0,r));assertTrue(far.get(Z_BOLT)>150);assertFalse(far.containsKey(Z_GUST));
        assertTrue(draws(r->zeusMove(8,0,2,3,2,false,0,0,r)).get(Z_CHAIN)>draws(r->zeusMove(8,0,2,1,2,false,0,0,r)).get(Z_CHAIN),"chain lightning favoured with company");
        assertTrue(draws(r->zeusMove(8,0,2,1,3,true,0,0,r)).get(Z_TEMPEST)>300);
        for(double r=0;r<1;r+=.01)assertNotEquals(Z_GUST,zeusMove(3,0,2,1,1,false,Z_GUST,1,r));
        // Os raios da tempestade ficam a um quarto de volta um do outro e giram 30 graus por pulso.
        assertEquals(Math.PI/2,tempestAngle(0,1,0)-tempestAngle(0,0,0),1e-9);assertEquals(Math.PI/6,tempestAngle(1,0,0)-tempestAngle(0,0,0),1e-9);
        assertEquals(1000,health("zeus"));assertTrue(length("zeus",Z_TEMPEST)>=90);
    }
    @Test void cronosReadsTheFightAndRewinds(){
        var close=draws(r->cronosMove(3,0,3,1,false,0,0,0,r));assertTrue(close.get(T_SCYTHE)>250);assertFalse(close.containsKey(T_DEVOUR)&&close.get(T_DEVOUR)>150);
        var far=draws(r->cronosMove(12,0,3,1,false,0,0,0,r));assertTrue(far.get(T_DEVOUR)>200);assertFalse(far.containsKey(T_SCYTHE));
        // O retrocesso, o relógio parado e o mostrador esperam suas fases; o retrocesso também precisa de perdas recentes.
        assertFalse(far.containsKey(T_REWIND));assertFalse(far.containsKey(T_STOP));assertFalse(far.containsKey(T_DIAL));
        assertFalse(draws(r->cronosMove(8,0,3,2,false,.01,0,0,r)).containsKey(T_REWIND));
        assertTrue(draws(r->cronosMove(8,0,3,2,false,.1,0,0,r)).get(T_REWIND)>150);
        assertTrue(draws(r->cronosMove(8,0,3,3,true,0,0,0,r)).get(T_DIAL)>300);
        for(double r=0;r<1;r+=.01)assertNotEquals(T_SCYTHE,cronosMove(3,0,3,1,false,0,T_SCYTHE,1,r));
        // O que ele faz voltar: no máximo 8%, nada quando quebrado.
        assertEquals(50,rewindHeal(50,1300,0),1e-4);assertEquals(104,rewindHeal(500,1300,0),1e-4);assertEquals(0,rewindHeal(500,1300,60),1e-4);
        assertFalse(rewindBroken(51,1300));assertTrue(rewindBroken(52,1300));
        // O mostrador: ponteiros opostos, uma hora por passo, e o movimento dura até a última batida.
        assertEquals(Math.PI,dialAngle(0,1,0)-dialAngle(0,0,0),1e-9);assertEquals(Math.PI/6,dialAngle(1,0,0)-dialAngle(0,0,0),1e-9);
        assertTrue(length("cronos",T_DIAL)>DIAL_START+DIAL_STEP*DIAL_STEPS);
        assertEquals(1300,health("cronos"));assertTrue(finale("cronos")&&finale("zeus")&&finale("hades")&&!finale("medusa"));
    }
    @Test void medusaGazeAndMoves(){
        // Olhar direto para ela transforma você em pedra; olhar para outro lado ou para o chão, não.
        assertTrue(meetsGaze(0,0,1,0,0,10));assertTrue(meetsGaze(0,0,1,3,1,10));
        assertFalse(meetsGaze(0,0,-1,0,0,10));assertFalse(meetsGaze(0,-1,0,0,0,10));assertFalse(meetsGaze(1,0,0,0,0,10));
        assertTrue(draws(r->medusaMove(2,0,3,1,0,0,r)).get(M_TAIL)>300);
        assertFalse(draws(r->medusaMove(10,0,3,1,0,0,r)).containsKey(M_TAIL));
        assertFalse(draws(r->medusaMove(10,0,0,1,0,0,r)).containsKey(M_SNAKES));assertTrue(draws(r->medusaMove(10,0,0,2,0,0,r)).containsKey(M_SNAKES));
        assertEquals(320,health("medusa"));
    }
    @Test void neverThreeTimesRunning(){
        for(double r=0;r<1;r+=.01){
            assertNotEquals(H_SWEEP,hadesMove(3,0,3,1,false,H_SWEEP,1,r));
            assertNotEquals(C_BREATH,cerberusMove(3,0,1,C_BREATH,1,r));
            assertNotEquals(K_OAR,charonMove(2,0,2,1,K_OAR,1,r));
            assertNotEquals(B_VENOM,broodMove(2,4,1,B_VENOM,1,r));
            assertNotEquals(N_CLEAVE,knightMove(2,0,1,N_CLEAVE,1,r));
        }
    }
    @Test void miniBossesReadDistance(){
        assertFalse(draws(r->cerberusMove(2,0,1,0,0,r)).containsKey(C_PYRES));
        assertTrue(draws(r->cerberusMove(8,0,1,0,0,r)).get(C_POUNCE)>200);
        // Caronte atravessa as sombras até um alvo que está longe ou escondido.
        assertTrue(draws(r->charonMove(16,0,2,1,0,0,r)).get(K_FERRY)>300);
        assertFalse(draws(r->charonMove(4,0,2,1,0,0,r)).containsKey(K_FERRY));
        assertFalse(draws(r->knightMove(3,0,1,0,0,r)).containsKey(N_CRY));
        assertTrue(draws(r->knightMove(10,0,1,0,0,r)).get(N_CHARGE)>300);
        assertFalse(draws(r->broodMove(5,4,1,0,0,r)).containsKey(B_BROOD));
        // O escorpião só belisca de perto e se enterra sob quem fica longe.
        assertFalse(draws(r->scorpionMove(9,0,1,0,0,r)).containsKey(S_CLAWS));
        assertTrue(draws(r->scorpionMove(12,0,1,0,0,r)).get(S_BURROW)>400);
        assertFalse(draws(r->scorpionMove(3,0,1,0,0,r)).containsKey(S_STORM));
    }
    @Test void everyMoveHasALengthAndRecoveryShrinks(){
        for(int m=1;m<=8;m++)assertTrue(length("hades",m)>=30);
        for(int m=1;m<=4;m++){assertTrue(length("cerberus",m)>=30);assertTrue(length("brood_mother",m)>=30);assertTrue(length("headless_knight",m)>=30);}
        for(int m=1;m<=5;m++)assertTrue(length("charon",m)>=26);
        assertTrue(recovery(3,0,false)<recovery(1,0,false));assertTrue(recovery(3,99999,false)>=18);
    }
    @Test void tollRippleAndChains(){
        assertEquals(0,tollDamage(true,12));assertEquals(12,tollDamage(false,12));
        assertTrue(ripple(7,7.5,true));assertFalse(ripple(7,7.5,false));assertFalse(ripple(3,7.5,true));
        assertEquals(0,front(0,14,34));assertEquals(14,front(34,14,34),1e-9);assertEquals(14,front(80,14,34),1e-9);
        assertEquals(0,chainPull(1));assertEquals(0,chainPull(20));assertTrue(chainPull(15)>chainPull(4));assertTrue(chainPull(15)<.25);
    }
    @Test void physicalBlowsOutweighArmour(){
        assertEquals(1F,blowScale(true,true),1e-6);assertEquals(1.6F,blowScale(false,true),1e-6);assertEquals(1.84F,blowScale(false,false),1e-5);assertEquals(1.15F,blowScale(true,false),1e-6);
    }
    @Test void rematchesGrowHarderAndPayMore(){
        assertEquals(1,rematchHealth(0),1e-9);assertEquals(1.75,rematchHealth(5),1e-9);assertEquals(1.75,rematchHealth(9),1e-9);
        assertEquals(1,rematchDamage(0),1e-6);assertEquals(1.5F,rematchDamage(7),1e-6);
        assertEquals(0,rematchBonusRolls(0));assertEquals(1,rematchBonusRolls(1));assertEquals(2,rematchBonusRolls(2));assertEquals(2,rematchBonusRolls(5));
    }
    @Test void wanderersAreRare(){
        assertFalse(wanderSpawn(1000,0,0,true),"cooldown blocks a second sighting the same day");
        assertTrue(wanderSpawn(100000,0,.001,false));assertFalse(wanderSpawn(100000,0,.01,false));assertTrue(wanderSpawn(100000,0,.01,true));
        assertEquals(900,health("hades"));assertTrue(health("cerberus")<health("hades"));
    }
    @Test void everyWarningGivesTheFloorAndTheDialStartsOnAnHourLine(){
        // F5: each lane of the dial is shown for one step before it sweeps, so the step is the dial's warning.
        assertTrue(DIAL_STEP>=MIN_WARNING);assertEquals(14,MIN_WARNING);
        for(double roll=0;roll<1;roll+=.013){double a=dialStart(roll)/(Math.PI/6);assertEquals(Math.rint(a),a,1e-9,"on an hour line");assertTrue(a>=0&&a<12);}
        assertEquals(0,dialStart(0),1e-12);assertEquals(11*Math.PI/6,dialStart(1),1e-9);
    }
}
