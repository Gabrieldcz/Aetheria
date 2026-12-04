package com.aetheria.mining;

import com.aetheria.mining.VeinRules.Pos;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** Geometria do veio numa grade falsa de tipos. O bloco quebrado já sumiu, como no jogo. */
class VeinRulesTest {
    private static final String IRON="minecraft:iron_ore",COAL="minecraft:coal_ore";
    private static final class Fake implements VeinRules.Grid {
        final Map<Pos,String> cells=new HashMap<>();
        Fake set(int x,int y,int z,String k){cells.put(new Pos(x,y,z),k);return this;}
        Fake box(int x0,int y0,int z0,int x1,int y1,int z1,String k){for(int x=x0;x<=x1;x++)for(int y=y0;y<=y1;y++)for(int z=z0;z<=z1;z++)set(x,y,z,k);return this;}
        public String kindAt(int x,int y,int z){return cells.get(new Pos(x,y,z));}
    }

    @Test @DisplayName("minério de pedra e de ardósia são o mesmo veio; o do mod também")
    void kinds(){
        assertEquals(IRON,VeinRules.kind("minecraft:deepslate_iron_ore"));
        assertEquals(IRON,VeinRules.kind("minecraft:iron_ore"));
        assertEquals("aetheria:ruby_ore",VeinRules.kind("aetheria:deepslate_ruby_ore"));
        assertNotEquals(VeinRules.kind("minecraft:nether_gold_ore"),VeinRules.kind("minecraft:gold_ore"));
        assertTrue(VeinRules.ore("aetherite_ore",false));
        assertTrue(VeinRules.ore("ancient_debris",false));
        assertTrue(VeinRules.ore("something",true));
        assertFalse(VeinRules.ore("stone",false));
        assertFalse(VeinRules.ore("raw_iron_block",false));
    }

    @Test @DisplayName("o veio inteiro vem junto, pela diagonal também, e outro minério encostado fica")
    void wholeVein(){
        var g=new Fake().box(0,0,0,2,1,2,IRON).set(3,0,0,COAL).set(4,2,4,IRON).set(3,2,3,IRON);
        g.cells.remove(new Pos(0,0,0));
        var plan=VeinRules.plan(g,0,0,0,IRON,64);
        assertEquals(17+2,plan.size(),"3x2x3 minus the broken one, plus the two diagonal ones");
        assertFalse(plan.contains(new Pos(3,0,0)),"coal stays");
        assertFalse(plan.contains(new Pos(0,0,0)),"the broken block is not planned");
        assertTrue(plan.contains(new Pos(4,2,4)));
    }

    @Test @DisplayName("veio separado por um bloco não é o mesmo")
    void separate(){
        var g=new Fake().set(1,0,0,IRON).set(3,0,0,IRON);
        assertEquals(List.of(new Pos(1,0,0)),VeinRules.plan(g,0,0,0,IRON,64));
    }

    @Test @DisplayName("no máximo 64 blocos contando o quebrado, os mais perto primeiro")
    void capped(){
        var g=new Fake().box(-5,-5,-5,5,5,5,IRON);g.cells.remove(new Pos(0,0,0));
        var plan=VeinRules.plan(g,0,0,0,IRON,VeinRules.MAX_BLOCKS);
        assertEquals(63,plan.size());
        for(int i=0;i<26;i++){var p=plan.get(i);assertTrue(Math.max(Math.abs(p.x()),Math.max(Math.abs(p.y()),Math.abs(p.z())))==1,"first ring first: "+p);}
    }

    @Test @DisplayName("um veio comprido para no alcance")
    void reach(){
        var g=new Fake();for(int x=1;x<=40;x++)g.set(x,0,0,IRON);
        assertEquals(VeinRules.REACH,VeinRules.plan(g,0,0,0,IRON,64).size());
    }

    @Test @DisplayName("a picareta gasta 1 por bloco e para antes de quebrar, guardando o desgaste do primeiro")
    void wear(){
        assertEquals(30,VeinRules.affordable(30,true,0,250));
        assertEquals(3,VeinRules.affordable(30,true,245,250));
        assertEquals(0,VeinRules.affordable(30,true,248,250));
        assertEquals(0,VeinRules.affordable(30,true,249,250));
        assertEquals(30,VeinRules.affordable(30,false,0,0));
        // Depois do veio e do desgaste do próprio bloco quebrado, a ferramenta fica em max-1, nunca quebrada.
        int damage=245,extra=VeinRules.affordable(30,true,damage,250);assertEquals(249,damage+extra+1);
    }
}
