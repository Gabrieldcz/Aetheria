package com.aetheria.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** A esquiva universal e os números de dano flutuantes: os números que os jogadores sentem, fixados sem jogo. */
class CombatFeelRulesTest {
    private static void assertDirection(double x,double z,double[] got){assertEquals(x,got[0],1e-9);assertEquals(z,got[1],1e-9);}

    @Test void aDodgeGoesWhereTheKeysPointAndStepsBackWithNoneHeld(){
        // Virado para o sul (yaw 0): frente é +z, esquerda é leste (+x), direita é oeste.
        assertDirection(0,1,DodgeRules.direction(1,0,0));
        assertDirection(0,-1,DodgeRules.direction(-1,0,0));
        assertDirection(1,0,DodgeRules.direction(0,1,0));
        assertDirection(-1,0,DodgeRules.direction(0,-1,0));
        // Nenhuma tecla pressionada: um passo para trás, para longe do que estiver à frente.
        assertDirection(0,-1,DodgeRules.direction(0,0,0));
        // Virado para o oeste (yaw 90): frente é -x, e um passo para trás é +x.
        assertDirection(-1,0,DodgeRules.direction(1,0,90));
        assertDirection(1,0,DodgeRules.direction(0,0,90));
        // As diagonais são tão longas quanto as esquivas retas, e entradas absurdas contam como as teclas que são.
        for(float yaw:new float[]{0,37,90,-135,271})for(int f=-1;f<=1;f++)for(int s=-1;s<=1;s++){var d=DodgeRules.direction(f,s,yaw);assertEquals(1,Math.hypot(d[0],d[1]),1e-9);}
        assertDirection(0,1,DodgeRules.direction(99,0,0));
        var diagonal=DodgeRules.direction(1,1,0);assertTrue(diagonal[0]>0&&diagonal[1]>0);assertEquals(diagonal[0],diagonal[1],1e-9);
    }
    @Test void theDodgeIsBriefCostsVigorAndCannotBeChained(){
        // A janela em que os golpes atravessam é de seis a sete ticks, bem dentro da recarga.
        assertTrue(DodgeRules.IFRAMES>=6&&DodgeRules.IFRAMES<=7);assertEquals(30,DodgeRules.COOLDOWN);assertTrue(DodgeRules.IFRAMES*3<DodgeRules.COOLDOWN);assertTrue(DodgeRules.COST>0);
        long at=1000;
        assertFalse(DodgeRules.untouchable(at-1,at));assertTrue(DodgeRules.untouchable(at,at));assertTrue(DodgeRules.untouchable(at+DodgeRules.IFRAMES-1,at));assertFalse(DodgeRules.untouchable(at+DodgeRules.IFRAMES,at));
        long ready=at+DodgeRules.COOLDOWN;
        assertFalse(DodgeRules.ready(at,ready));assertFalse(DodgeRules.ready(ready-1,ready));assertTrue(DodgeRules.ready(ready,ready));
        // A maior parte da recarga se passa exposto: a esquiva é um instante, não um escudo.
        assertFalse(DodgeRules.untouchable(ready-1,at));
        assertEquals(0F,DodgeRules.recovered(at,ready),1e-6);assertEquals(.5F,DodgeRules.recovered(at+DodgeRules.COOLDOWN/2,ready),1e-6);assertEquals(1F,DodgeRules.recovered(ready,ready),1e-6);assertEquals(1F,DodgeRules.recovered(ready+500,ready),1e-6);
        // Na água o deslize é mais curto, nunca mais longo.
        assertTrue(DodgeRules.WATER>0&&DodgeRules.WATER<1);assertTrue(DodgeRules.SPEED>0&&DodgeRules.SPEED<1.2);
    }
    @Test void damageNumbersReadPlainlyInEitherNotation(){
        assertEquals("12",DamageNumberRules.format(12.4F,false));assertEquals("10",DamageNumberRules.format(9.96F,false));assertEquals("250",DamageNumberRules.format(249.6F,true));
        assertEquals("7.2",DamageNumberRules.format(7.2F,false));assertEquals("7,2",DamageNumberRules.format(7.2F,true));
        assertEquals("3",DamageNumberRules.format(3F,true));assertEquals("0,4",DamageNumberRules.format(.4F,true));
        // Bobagem nunca chega à tela como bobagem.
        assertEquals("0",DamageNumberRules.format(-5F,false));assertEquals("0",DamageNumberRules.format(Float.NaN,true));assertEquals("0",DamageNumberRules.format(Float.POSITIVE_INFINITY,true));
    }
    @Test void harderBlowsCriticalsAndReactionsStandOutWithoutFillingTheScreen(){
        float small=DamageNumberRules.scale(4,false,false,false),large=DamageNumberRules.scale(60,false,false,false),huge=DamageNumberRules.scale(1_000_000,false,false,false);
        assertTrue(large>small);assertTrue(huge>=large);assertTrue(huge<=small*1.6F,"the size is capped");
        assertTrue(DamageNumberRules.scale(20,true,false,false)>DamageNumberRules.scale(20,false,false,false));
        assertTrue(DamageNumberRules.scale(20,false,true,false)>DamageNumberRules.scale(20,true,false,false));
        assertTrue(DamageNumberRules.scale(20,false,false,true)<DamageNumberRules.scale(20,false,false,false));
        // Um número só sobe, para um pouco acima de um bloco de altura e some exatamente quando sua vida acaba.
        double last=-1;for(int t=0;t<=DamageNumberRules.LIFE+5;t++){double y=DamageNumberRules.rise(t);assertTrue(y>=last);last=y;}
        assertEquals(0,DamageNumberRules.rise(0),1e-9);assertEquals(1.05,DamageNumberRules.rise(DamageNumberRules.LIFE),1e-9);assertEquals(1.05,DamageNumberRules.rise(999),1e-9);
        assertEquals(1F,DamageNumberRules.alpha(0),1e-6);assertEquals(1F,DamageNumberRules.alpha(DamageNumberRules.LIFE*.5F),1e-6);assertEquals(0F,DamageNumberRules.alpha(DamageNumberRules.LIFE),1e-6);
        assertTrue(DamageNumberRules.alpha(DamageNumberRules.LIFE*.8F)>0&&DamageNumberRules.alpha(DamageNumberRules.LIFE*.8F)<1);
        // De perto, um número mantém o tamanho que tem a cinco blocos em vez de encher a visão (o tamanho na tela é a
        // escala dividida pela distância); do outro lado de um campo ele cresce um pouco, nunca muito.
        assertEquals(1F,DamageNumberRules.distanceScale(5),1e-6);assertEquals(1F,DamageNumberRules.distanceScale(10),1e-6);
        assertEquals(DamageNumberRules.distanceScale(5)/5,DamageNumberRules.distanceScale(2.5)/2.5,1e-6);
        assertTrue(DamageNumberRules.distanceScale(.5)>=.35F);assertTrue(DamageNumberRules.distanceScale(0)>0);assertTrue(DamageNumberRules.distanceScale(Double.NaN)>0);
        assertTrue(DamageNumberRules.distanceScale(28)>1F);assertEquals(1.8F,DamageNumberRules.distanceScale(500),1e-6);
        double last2=0;for(double dist=.5;dist<60;dist+=.5){float k=DamageNumberRules.distanceScale(dist);assertTrue(k>=last2);last2=k;}
    }
    @Test void everyBiomeOfTheModHasAnAirOfItsOwnAndTheBudgetStaysSmall() throws Exception {
        // Cada bioma que o mod traz precisa parecer um lugar: nenhum pode cair no ar comum.
        var dir=java.nio.file.Path.of("src/main/resources/data/aetheria/worldgen/biome");int seen=0;
        try(var files=java.nio.file.Files.list(dir)){
            for(var file:files.toList()){String id=file.getFileName().toString().replace(".json","");seen++;assertNotEquals(AmbienceRules.Mood.PLAIN,AmbienceRules.ofBiome(id),id+" has no atmosphere");}
        }
        assertTrue(seen>=12);
        assertEquals(AmbienceRules.Mood.PRISM,AmbienceRules.ofBiome("prism_forest"));assertEquals(AmbienceRules.Mood.MOON,AmbienceRules.ofBiome("moonlit_forest"));
        assertEquals(AmbienceRules.Mood.CINDER,AmbienceRules.ofBiome("cinder_forest"));assertEquals(AmbienceRules.Mood.OLYMPUS,AmbienceRules.ofBiome("olympus_heights"));
        assertEquals(AmbienceRules.Mood.SEA,AmbienceRules.ofBiome("deep_lukewarm_ocean"));assertEquals(AmbienceRules.Mood.DESERT,AmbienceRules.ofBiome("desert"));assertEquals(AmbienceRules.Mood.DESERT,AmbienceRules.ofBiome("eroded_badlands"));
        assertEquals(AmbienceRules.Mood.SWAMP,AmbienceRules.ofBiome("mangrove_swamp"));assertEquals(AmbienceRules.Mood.SNOW,AmbienceRules.ofBiome("snowy_taiga"));assertEquals(AmbienceRules.Mood.SNOW,AmbienceRules.ofBiome("jagged_peaks"));
        assertEquals(AmbienceRules.Mood.PLAIN,AmbienceRules.ofBiome("plains"));assertEquals(AmbienceRules.Mood.PLAIN,AmbienceRules.ofBiome(null));
        // O orçamento: nunca mais que um punhado por tick, seja qual for o clima, e abaixo de dois por tick em média.
        for(var mood:AmbienceRules.Mood.values()){
            assertTrue(mood.rate>0&&mood.rate<=1.5F,mood.name());
            float[] carry={0};int total=0,worst=0;for(int tick=0;tick<1000;tick++){int n=AmbienceRules.spawn(mood,1F,carry);total+=n;worst=Math.max(worst,n);assertTrue(carry[0]>=0&&carry[0]<=1F);}
            assertTrue(worst<=AmbienceRules.MAX_PER_TICK);assertEquals(mood.rate*1000,total,2.0,mood.name());
        }
        // Uma taxa abaixo de um ainda desenha (uma partícula a cada poucos ticks), o controle deslizante no zero não desenha nada, e o movimento reduzido rareia o ar.
        float[] carry={0};int plain=0;for(int tick=0;tick<100;tick++)plain+=AmbienceRules.spawn(AmbienceRules.Mood.PLAIN,1F,carry);assertEquals(20,plain,1);
        carry[0]=.9F;assertEquals(0,AmbienceRules.spawn(AmbienceRules.Mood.CINDER,0F,carry));assertEquals(0F,carry[0]);
        assertEquals(0F,AmbienceRules.level(0F,false));assertEquals(1F,AmbienceRules.level(1F,false));assertEquals(1F,AmbienceRules.level(7F,false));assertEquals(0F,AmbienceRules.level(Float.NaN,false));
        assertEquals(AmbienceRules.CALM,AmbienceRules.level(1F,true),1e-6);assertTrue(AmbienceRules.CALM<.5F);
        assertFalse(AmbienceRules.night(6000));assertTrue(AmbienceRules.night(18000));assertTrue(AmbienceRules.night(24000L*5+13000));assertFalse(AmbienceRules.night(23500));
    }
    @Test void onlyBlowsWithWeightShakeTheCameraAndInProportion(){
        // Um meteoro treme mais que um trovão, que treme mais que um raio de uma tempestade que cai a cada segundo.
        assertTrue(AbilityMath.shake("meteor")>AbilityMath.shake("thunder"));assertTrue(AbilityMath.shake("thunder")>AbilityMath.shake("tempest"));
        assertTrue(AbilityMath.shake("bigbomb")>AbilityMath.shake("spearrain"));assertTrue(AbilityMath.shake("skydive")>=AbilityMath.shake("jumpslam"));
        // Canções, curas, acelerações e raios simples nunca tremem, nem um nome desconhecido.
        for(String calm:new String[]{"anthem","ballad","lullaby","elixir","haste","rewind","firebolt","strike","roots","heal","","nothing"})assertEquals(0F,AbilityMath.shake(calm),calm);
        assertEquals(0F,AbilityMath.shake(null));
        // As classes elementais marcam o tempo dos próprios tremores: a tabela não pode duplicá-los.
        for(String effect:AbilityMath.ELEMENTAL)assertEquals(0F,AbilityMath.shake(effect),effect);
        // Nada é violento: o mais forte fica abaixo da aterrissagem de um chefe.
        for(String effect:AbilityMath.EFFECTS){float k=AbilityMath.shake(effect);assertTrue(k>=0&&k<=.75F,effect);}
    }
}
