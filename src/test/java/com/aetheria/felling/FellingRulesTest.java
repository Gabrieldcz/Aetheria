package com.aetheria.felling;

import com.aetheria.felling.FellingRules.Cell;
import com.aetheria.felling.FellingRules.Pos;
import com.aetheria.felling.FellingRules.Verdict;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** Geometria do corte de árvores numa grade falsa: solo em y=-1, ar acima a menos que definido. O tronco quebrado já é ar, como no jogo. */
class FellingRulesTest {
    private static final class Fake implements FellingRules.Grid {
        final Map<Pos,Cell> cells=new HashMap<>();
        Fake(){for(int x=-20;x<=20;x++)for(int z=-20;z<=20;z++)set(x,-1,z,Cell.SOIL);}
        Fake set(int x,int y,int z,Cell c){cells.put(new Pos(x,y,z),c);return this;}
        public Cell at(int x,int y,int z){return cells.getOrDefault(new Pos(x,y,z),Cell.OPEN);}
        /** Um tronco de altura h em (x,z) com uma copa 5x5x2 + 3x3x2 da folha indicada em volta do topo. */
        Fake oak(int x,int z,int h,Cell leaf){
            for(int y=0;y<h;y++)set(x,y,z,Cell.LOG);
            for(int y=h-2;y<=h+1;y++){int r=y<h?2:1;for(int dx=-r;dx<=r;dx++)for(int dz=-r;dz<=r;dz++)if(at(x+dx,y,z+dz)==Cell.OPEN)set(x+dx,y,z+dz,leaf);}
            return this;
        }
        long count(Cell c){return cells.values().stream().filter(c::equals).count();}
    }
    private static FellingRules.Plan breakAt(Fake g,int x,int y,int z){g.set(x,y,z,Cell.OPEN);return FellingRules.plan(g,x,y,z,true);}

    @Test @DisplayName("um carvalho natural cai inteiro a partir da base")
    void oakFalls(){
        var g=new Fake().oak(0,0,5,Cell.NATURAL_LEAF);
        var plan=breakAt(g,0,0,0);
        assertEquals(Verdict.NATURAL,plan.verdict());
        assertEquals(List.of(new Pos(0,1,0),new Pos(0,2,0),new Pos(0,3,0),new Pos(0,4,0)),plan.logs());
    }

    @Test @DisplayName("cabana de toras sem folhas naturais nao cai")
    void logHouseStays(){
        var g=new Fake();
        for(int y=0;y<4;y++)for(int i=0;i<5;i++){g.set(i,y,0,Cell.LOG);g.set(i,y,4,Cell.LOG);g.set(0,y,i,Cell.LOG);g.set(4,y,i,Cell.LOG);}
        assertEquals(Verdict.NO_CROWN,breakAt(g,0,0,0).verdict());
        // Folhas de cerca viva do jogador (persistentes, de outra espécie) no telhado não mudam nada.
        for(int i=0;i<5;i++)for(int j=0;j<5;j++)g.set(i,4,j,Cell.LEAF);
        assertEquals(Verdict.NO_CROWN,breakAt(g,0,0,0).verdict());
    }

    @Test @DisplayName("madeira encostada em bloco construido nunca cai, mesmo com folhas naturais")
    void builtNeighbourRefuses(){
        var g=new Fake().oak(0,0,6,Cell.NATURAL_LEAF).set(1,2,0,Cell.BUILT);
        assertEquals(Verdict.BUILT,breakAt(g,0,0,0).verdict());
    }

    @Test @DisplayName("tronco 2x2 cai inteiro quebrando uma tora da base")
    void twoByTwoFalls(){
        var g=new Fake();
        for(int y=0;y<8;y++)for(int x=0;x<2;x++)for(int z=0;z<2;z++)g.set(x,y,z,Cell.LOG);
        for(int y=6;y<=9;y++)for(int x=-2;x<=3;x++)for(int z=-2;z<=3;z++)if(g.at(x,y,z)==Cell.OPEN)g.set(x,y,z,Cell.NATURAL_LEAF);
        var plan=breakAt(g,0,0,0);
        assertEquals(Verdict.NATURAL,plan.verdict());
        assertEquals(31,plan.logs().size());
        assertTrue(plan.logs().containsAll(List.of(new Pos(1,0,0),new Pos(0,0,1),new Pos(1,0,1),new Pos(1,7,1))));
        // De baixo para cima: a camada da base vem primeiro.
        assertEquals(0,plan.logs().get(0).y());
    }

    @Test @DisplayName("nunca desce abaixo da tora quebrada")
    void neverBelow(){
        var g=new Fake().oak(0,0,6,Cell.NATURAL_LEAF);
        // Uma coluna vizinha numa encosta que desce um bloco a mais.
        for(int y=-1;y<6;y++)g.set(1,y,0,Cell.LOG);g.set(1,-2,0,Cell.SOIL);
        var plan=breakAt(g,0,0,0);
        assertEquals(Verdict.NATURAL,plan.verdict());
        assertTrue(plan.logs().stream().allMatch(p->p.y()>=0));
        assertFalse(plan.logs().contains(new Pos(1,-1,0)));
        assertTrue(plan.logs().contains(new Pos(1,0,0)));
    }

    @Test @DisplayName("so a base derruba: quebrar no meio do tronco nao")
    void onlyBase(){
        var g=new Fake().oak(0,0,6,Cell.NATURAL_LEAF);
        assertEquals(Verdict.NOT_BASE,breakAt(g,0,2,0).verdict());
        assertEquals(Verdict.NOT_UPRIGHT,FellingRules.plan(g,0,0,0,false).verdict());
    }

    @Test @DisplayName("limite de toras e raio sao respeitados")
    void limits(){
        var g=new Fake().oak(0,0,6,Cell.NATURAL_LEAF);
        assertEquals(Verdict.TOO_BIG,FellingRules.plan(g,0,0,0,true,3).verdict());
        assertEquals(Verdict.NATURAL,FellingRules.plan(g,0,0,0,true,5).verdict());
        // Um galho comprido: nada além de RADIUS para os lados é levado.
        for(int x=1;x<=FellingRules.RADIUS+3;x++)g.set(x,4,0,Cell.LOG_LYING);
        var plan=breakAt(g,0,0,0);
        assertTrue(plan.logs().contains(new Pos(FellingRules.RADIUS,4,0)));
        assertFalse(plan.logs().contains(new Pos(FellingRules.RADIUS+1,4,0)));
    }

    @Test @DisplayName("arvore vizinha que so encosta pelas folhas fica de pe")
    void neighbourThroughLeavesStays(){
        var g=new Fake().oak(0,0,5,Cell.NATURAL_LEAF).oak(4,0,5,Cell.NATURAL_LEAF);
        var plan=breakAt(g,0,0,0);
        assertEquals(Verdict.NATURAL,plan.verdict());
        assertTrue(plan.logs().stream().allMatch(p->p.x()==0&&p.z()==0));
    }

    @Test @DisplayName("arvore Wildwood (copa persistente da mesma especie) cai; sobre tabuas nao")
    void grownCrown(){
        var g=new Fake().oak(0,0,6,Cell.GROWN_LEAF);
        assertEquals(Verdict.GROWN,breakAt(g,0,0,0).verdict());
        var wall=new Fake().oak(0,0,6,Cell.GROWN_LEAF);wall.set(1,0,0,Cell.LOG_LYING);
        assertEquals(Verdict.NO_CROWN,breakAt(wall,0,0,0).verdict());
        var raised=new Fake().oak(0,0,6,Cell.GROWN_LEAF);raised.set(0,-1,0,Cell.OPEN);
        assertEquals(Verdict.NO_CROWN,breakAt(raised,0,0,0).verdict());
    }

    @Test @DisplayName("a copa orfa se solta; folhas presas a outra arvore ficam")
    void orphanLeaves(){
        var g=new Fake().oak(0,0,5,Cell.NATURAL_LEAF).oak(6,0,5,Cell.NATURAL_LEAF);
        var plan=breakAt(g,0,0,0);
        for(var p:plan.logs())g.set(p.x(),p.y(),p.z(),Cell.OPEN);
        var felled=new ArrayList<>(plan.logs());felled.add(new Pos(0,0,0));
        var orphans=FellingRules.orphanLeaves(g,felled,false);
        assertFalse(orphans.isEmpty());
        assertTrue(orphans.stream().allMatch(p->p.x()<=2),"only the felled crown sheds");
        assertTrue(orphans.containsAll(List.of(new Pos(0,5,0),new Pos(-2,3,-2))));
        // Copas persistentes só caem para uma árvore CRESCIDA.
        var grown=new Fake().oak(0,0,5,Cell.GROWN_LEAF);var gp=breakAt(grown,0,0,0);
        for(var p:gp.logs())grown.set(p.x(),p.y(),p.z(),Cell.OPEN);
        assertTrue(FellingRules.orphanLeaves(grown,gp.logs(),false).isEmpty());
        assertEquals(grown.count(Cell.GROWN_LEAF),FellingRules.orphanLeaves(grown,gp.logs(),true).size());
    }
}
