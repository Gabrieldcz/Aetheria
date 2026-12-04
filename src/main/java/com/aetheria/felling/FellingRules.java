package com.aetheria.felling;

import java.util.*;

/**
 * Geometria da derrubada de árvores sem tipos do Minecraft, para rodar numa grade falsa nos testes.
 *
 * <p>A árvore é cada tronco do mesmo bloco do tronco quebrado alcançado pela vizinhança de 26, nunca abaixo do
 * tronco quebrado, no máximo {@link #RADIUS} blocos para os lados e {@link #MAX_HEIGHT} para cima. Ela só cai quando parece crescida,
 * não construída: o tronco quebrado está em pé sobre algo que não é tronco, nenhum bloco de construção (tábuas, vidro, portas...)
 * encosta numa face da madeira, e ou folhas naturais (não persistentes, portanto nunca colocadas pelo jogador) encostam na madeira, ou,
 * no caso das árvores de Wildwood cujas copas do worldgen são persistentes, o toco está sobre solo com uma base em pé e
 * folhas suficientes da própria espécie em volta da madeira. Uma árvore maior que {@link #MAX_LOGS} é deixada em paz.</p>
 */
public final class FellingRules {
    public static final int MAX_LOGS=512,RADIUS=12,MAX_HEIGHT=48,MIN_NATURAL_LEAVES=4,MIN_GROWN_LEAVES=8,LEAF_REACH=10,LEAF_HOLD=6;
    /** O que uma célula contém, no que importa para a derrubada. LOG/LOG_LYING são o próprio bloco do tronco quebrado (em pé / deitado). */
    public enum Cell{LOG,LOG_LYING,OTHER_LOG,NATURAL_LEAF,GROWN_LEAF,LEAF,SOIL,OPEN,BUILT;
        public boolean wood(){return this==LOG||this==LOG_LYING;}
        public boolean anyLog(){return wood()||this==OTHER_LOG;}
        public boolean leaf(){return this==NATURAL_LEAF||this==GROWN_LEAF||this==LEAF;}}
    public interface Grid{Cell at(int x,int y,int z);}
    /** NATURAL e GROWN caem; os outros dizem por que não. */
    public enum Verdict{NATURAL,GROWN,NOT_UPRIGHT,NOT_BASE,NO_TRUNK,TOO_BIG,BUILT,NO_CROWN}
    public record Pos(int x,int y,int z){}
    public record Plan(Verdict verdict,List<Pos> logs){
        public boolean fells(){return verdict==Verdict.NATURAL||verdict==Verdict.GROWN;}
        static Plan no(Verdict v){return new Plan(v,List.of());}}
    private static final int[][] FACES={{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
    private static final int[][] AROUND=new int[26][];
    static{int i=0;for(int dx=-1;dx<=1;dx++)for(int dy=-1;dy<=1;dy++)for(int dz=-1;dz<=1;dz++)if(dx!=0||dy!=0||dz!=0)AROUND[i++]=new int[]{dx,dy,dz};}

    public static Plan plan(Grid g,int ox,int oy,int oz,boolean upright){return plan(g,ox,oy,oz,upright,MAX_LOGS);}
    /** Os troncos a derrubar (de baixo para cima, mais próximos primeiro, sem o quebrado) depois que o tronco em o foi quebrado. */
    public static Plan plan(Grid g,int ox,int oy,int oz,boolean upright,int cap){
        if(!upright)return Plan.no(Verdict.NOT_UPRIGHT);
        Cell below=g.at(ox,oy-1,oz);
        if(below.anyLog())return Plan.no(Verdict.NOT_BASE);
        var seen=new HashSet<Long>();var queue=new ArrayDeque<Pos>();var logs=new ArrayList<Pos>();
        var origin=new Pos(ox,oy,oz);seen.add(key(ox,oy,oz));queue.add(origin);
        while(!queue.isEmpty()){var p=queue.poll();
            for(var d:AROUND){int x=p.x()+d[0],y=p.y()+d[1],z=p.z()+d[2];
                if(y<oy||y-oy>MAX_HEIGHT||Math.abs(x-ox)>RADIUS||Math.abs(z-oz)>RADIUS||!seen.add(key(x,y,z))||!g.at(x,y,z).wood())continue;
                if(logs.size()>=cap)return Plan.no(Verdict.TOO_BIG);
                var n=new Pos(x,y,z);logs.add(n);queue.add(n);}}
        if(logs.isEmpty())return Plan.no(Verdict.NO_TRUNK);
        var natural=new HashSet<Long>();var grown=new HashSet<Long>();boolean baseUpright=true;
        var wood=new ArrayList<Pos>(logs);wood.add(origin);
        for(var p:wood){
            if(p.y()==oy&&g.at(p.x(),p.y(),p.z())==Cell.LOG_LYING)baseUpright=false;
            for(var d:FACES)if(g.at(p.x()+d[0],p.y()+d[1],p.z()+d[2])==Cell.BUILT)return Plan.no(Verdict.BUILT);
            for(var d:AROUND){int x=p.x()+d[0],y=p.y()+d[1],z=p.z()+d[2];var c=g.at(x,y,z);
                if(c==Cell.NATURAL_LEAF)natural.add(key(x,y,z));else if(c==Cell.GROWN_LEAF)grown.add(key(x,y,z));}}
        logs.sort(Comparator.comparingInt(Pos::y).thenComparingInt(p->Math.abs(p.x()-ox)+Math.abs(p.z()-oz)));
        if(natural.size()>=MIN_NATURAL_LEAVES)return new Plan(Verdict.NATURAL,logs);
        if(grown.size()>=MIN_GROWN_LEAVES&&below==Cell.SOIL&&baseUpright)return new Plan(Verdict.GROWN,logs);
        return Plan.no(Verdict.NO_CROWN);
    }

    /**
     * As folhas da copa que ficam penduradas quando {@code felled} (agora vazio) some: folhas alcançadas a partir da madeira derrubada por
     * folhas removíveis em até {@link #LEAF_REACH} passos (vizinhança de 26, para que as pontas irregulares da copa venham junto), que nenhum tronco em pé sustenta em até {@link #LEAF_HOLD} passos
     * e que estão mais perto da árvore derrubada do que de qualquer tronco em pé. Folhas naturais sempre se qualificam; folhas persistentes
     * da própria espécie da árvore só numa árvore GROWN. As distâncias seguem a regra vanilla das folhas (passos por face através das folhas).
     */
    public static List<Pos> orphanLeaves(Grid g,Collection<Pos> felled,boolean grown){
        var fromTree=new LinkedHashMap<Long,Integer>();var cells=new HashMap<Long,Pos>();var queue=new ArrayDeque<Pos>();
        for(var f:felled){fromTree.put(key(f.x(),f.y(),f.z()),0);queue.add(f);}
        while(!queue.isEmpty()){var p=queue.poll();int d=fromTree.get(key(p.x(),p.y(),p.z()));if(d>=LEAF_REACH)continue;
            for(var f:AROUND){int x=p.x()+f[0],y=p.y()+f[1],z=p.z()+f[2];long k=key(x,y,z);if(fromTree.containsKey(k))continue;
                var c=g.at(x,y,z);if(!(c==Cell.NATURAL_LEAF||grown&&c==Cell.GROWN_LEAF))continue;
                fromTree.put(k,d+1);var n=new Pos(x,y,z);cells.put(k,n);queue.add(n);}}
        if(cells.isEmpty())return List.of();
        // Troncos em pé perto das candidatas, achados através de quaisquer folhas, e depois a distância de folhas deles.
        var explored=new HashMap<Long,Integer>();var sources=new LinkedHashSet<Pos>();
        for(var e:cells.entrySet()){explored.put(e.getKey(),0);queue.add(e.getValue());}
        while(!queue.isEmpty()){var p=queue.poll();int d=explored.get(key(p.x(),p.y(),p.z()));if(d>=LEAF_REACH)continue;
            for(var f:FACES){int x=p.x()+f[0],y=p.y()+f[1],z=p.z()+f[2];long k=key(x,y,z);if(explored.containsKey(k))continue;
                var c=g.at(x,y,z);if(c.anyLog()){sources.add(new Pos(x,y,z));explored.put(k,-1);continue;}
                if(!c.leaf())continue;explored.put(k,d+1);queue.add(new Pos(x,y,z));}}
        var fromLogs=new HashMap<Long,Integer>();
        for(var s:sources){fromLogs.put(key(s.x(),s.y(),s.z()),0);queue.add(s);}
        while(!queue.isEmpty()){var p=queue.poll();int d=fromLogs.get(key(p.x(),p.y(),p.z()));if(d>=LEAF_REACH)continue;
            for(var f:FACES){int x=p.x()+f[0],y=p.y()+f[1],z=p.z()+f[2];long k=key(x,y,z);if(fromLogs.containsKey(k)||!g.at(x,y,z).leaf())continue;
                fromLogs.put(k,d+1);queue.add(new Pos(x,y,z));}}
        var out=new ArrayList<Pos>();
        for(var e:cells.entrySet()){int df=fromTree.get(e.getKey());int dr=fromLogs.getOrDefault(e.getKey(),Integer.MAX_VALUE);
            if(dr>LEAF_HOLD&&dr>df)out.add(e.getValue());}
        return out;
    }

    static long key(int x,int y,int z){return ((long)(x&0x3FFFFFF)<<38)|((long)(z&0x3FFFFFF)<<12)|(y&0xFFF);}
    private FellingRules(){}
}
