package com.aetheria.mining;

import java.util.*;

/**
 * Geometria da mineração de veios sem tipos do Minecraft, para rodar numa grade falsa nos testes.
 *
 * <p>Um minério é qualquer coisa na tag {@code c:ores} ou cujo id termina em {@code _ore} (detritos ancestrais também), o que cobre
 * os próprios minérios do mod de aetherita, embersteel e gemas. O tipo dele é o id sem o prefixo {@code deepslate_}, então minério de ferro
 * e minério de ferro de deepslate são um só veio. O veio é cada bloco do tipo do bloco quebrado alcançado pela
 * vizinhança de 26, mais próximos primeiro, no máximo {@link #MAX_BLOCKS} blocos contando o quebrado e no máximo
 * {@link #REACH} blocos dele em qualquer eixo.</p>
 */
public final class VeinRules {
    public static final int MAX_BLOCKS=64,REACH=16;
    /** O tipo de veio do bloco numa célula, ou null quando não é minério (ou não está carregado). */
    public interface Grid{String kindAt(int x,int y,int z);}
    public record Pos(int x,int y,int z){}
    private static final int[][] AROUND=new int[26][];
    static{int i=0;for(int dx=-1;dx<=1;dx++)for(int dy=-1;dy<=1;dy++)for(int dz=-1;dz<=1;dz++)if(dx!=0||dy!=0||dz!=0)AROUND[i++]=new int[]{dx,dy,dz};}

    /** Verdadeiro para um bloco de minério: com a tag {@code c:ores}, ou com nome de minério. */
    public static boolean ore(String path,boolean tagged){return tagged||path.endsWith("_ore")||path.equals("ancient_debris");}
    /** "minecraft:deepslate_iron_ore" e "minecraft:iron_ore" são ambos "minecraft:iron_ore". */
    public static String kind(String id){
        int c=id.indexOf(':');String ns=c<0?"minecraft":id.substring(0,c),path=c<0?id:id.substring(c+1);
        if(path.startsWith("deepslate_"))path=path.substring("deepslate_".length());
        return ns+":"+path;
    }

    /** Os outros blocos do veio cujo bloco em o (de {@code kind}) acabou de ser quebrado, mais próximos primeiro; no máximo cap-1. */
    public static List<Pos> plan(Grid g,int ox,int oy,int oz,String kind,int cap){
        var out=new ArrayList<Pos>();if(kind==null||cap<=1)return out;
        var seen=new HashSet<Long>();var queue=new ArrayDeque<Pos>();
        seen.add(key(ox,oy,oz));queue.add(new Pos(ox,oy,oz));
        while(!queue.isEmpty()){var p=queue.poll();
            for(var d:AROUND){int x=p.x()+d[0],y=p.y()+d[1],z=p.z()+d[2];
                if(Math.abs(x-ox)>REACH||Math.abs(y-oy)>REACH||Math.abs(z-oz)>REACH||!seen.add(key(x,y,z))||!kind.equals(g.kindAt(x,y,z)))continue;
                var n=new Pos(x,y,z);out.add(n);if(out.size()>=cap-1)return out;queue.add(n);}}
        return out;
    }

    /**
     * Quantos dos {@code planned} blocos extras a ferramenta ainda aguenta a 1 de durabilidade cada, guardando um uso para o
     * desgaste do próprio bloco quebrado (aplicado depois do veio) e parando um antes de quebrar.
     */
    public static int affordable(int planned,boolean damageable,int damage,int maxDamage){
        if(!damageable)return planned;
        return Math.max(0,Math.min(planned,maxDamage-damage-2));
    }

    static long key(int x,int y,int z){return ((long)(x&0x3FFFFFF)<<38)|((long)(z&0x3FFFFFF)<<12)|(y&0xFFF);}
    private VeinRules(){}
}
