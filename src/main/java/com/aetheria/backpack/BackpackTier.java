package com.aetheria.backpack;

/**
 * As sete mochilas, cada uma mais espaçosa que a anterior: fileiras de nove espaços, e o material do qual oito unidades cercam a
 * mochila anterior na grade de criação para fazer esta. Dados puros (sem classes do jogo), então tem teste unitário.
 */
public enum BackpackTier {
    LEATHER("leather",1,null),COPPER("copper",2,"minecraft:copper_ingot"),IRON("iron",3,"minecraft:iron_ingot"),
    GOLD("gold",4,"minecraft:gold_ingot"),DIAMOND("diamond",5,"minecraft:diamond"),EMERALD("emerald",6,"minecraft:emerald"),
    OBSIDIAN("obsidian",8,"minecraft:obsidian");

    /** A tela da mochila mais alta: 8 fileiras ainda cabem numa GUI de 400 pixels de altura (1280x800 em escala 2). */
    public static final int MAX_ROWS=8,COLUMNS=9;
    private final String name;private final int rows;private final String material;
    BackpackTier(String name,int rows,String material){this.name=name;this.rows=rows;this.material=material;}

    public String key(){return name;}
    /** Item id path, e.g. "copper_backpack". */
    public String id(){return name+"_backpack";}
    public int rows(){return rows;}
    public int slots(){return rows*COLUMNS;}
    /** Id do item do material de melhoria, null para a mochila de couro (criada do zero). */
    public String material(){return material;}
    /** A mochila da qual esta é melhorada, null para a de couro. */
    public BackpackTier previous(){return ordinal()==0?null:values()[ordinal()-1];}

    public static BackpackTier byKey(String key){for(var t:values())if(t.name.equals(key)||t.id().equals(key))return t;return null;}
    /** Fileiras de uma tela de mochila com esta quantidade de espaços (no mínimo uma, no máximo MAX_ROWS). */
    public static int rowsFor(int slots){return Math.max(1,Math.min(MAX_ROWS,(slots+COLUMNS-1)/COLUMNS));}
    /** Altura do painel da tela da mochila: cabeçalho, as fileiras da mochila, depois o inventário do jogador, como num baú. */
    public static int screenHeight(int rows){return 114+rows*18;}
    /** Índice no inventário da mão de onde a mochila foi aberta: o espaço da barra rápida, 40 para a mão secundária, -1 para as costas. */
    public static boolean handSlot(int slot){return slot>=0&&slot<9||slot==40;}
}
