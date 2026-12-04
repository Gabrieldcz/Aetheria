package com.aetheria.backpack;

/**
 * The seven backpacks, each roomier than the last: rows of nine slots, and the material eight of which surround the
 * previous pack in the crafting grid to make this one. Pure data (no game classes), so it is unit-tested.
 */
public enum BackpackTier {
    LEATHER("leather",1,null),COPPER("copper",2,"minecraft:copper_ingot"),IRON("iron",3,"minecraft:iron_ingot"),
    GOLD("gold",4,"minecraft:gold_ingot"),DIAMOND("diamond",5,"minecraft:diamond"),EMERALD("emerald",6,"minecraft:emerald"),
    OBSIDIAN("obsidian",8,"minecraft:obsidian");

    /** The tallest pack's screen: 8 rows still fit a 400-pixel-high GUI (1280x800 at scale 2). */
    public static final int MAX_ROWS=8,COLUMNS=9;
    private final String name;private final int rows;private final String material;
    BackpackTier(String name,int rows,String material){this.name=name;this.rows=rows;this.material=material;}

    public String key(){return name;}
    /** Item id path, e.g. "copper_backpack". */
    public String id(){return name+"_backpack";}
    public int rows(){return rows;}
    public int slots(){return rows*COLUMNS;}
    /** Item id of the upgrade material, null for the leather pack (crafted from scratch). */
    public String material(){return material;}
    /** The pack this one is upgraded from, null for leather. */
    public BackpackTier previous(){return ordinal()==0?null:values()[ordinal()-1];}

    public static BackpackTier byKey(String key){for(var t:values())if(t.name.equals(key)||t.id().equals(key))return t;return null;}
    /** Rows of a backpack screen holding this many slots (at least one, at most MAX_ROWS). */
    public static int rowsFor(int slots){return Math.max(1,Math.min(MAX_ROWS,(slots+COLUMNS-1)/COLUMNS));}
    /** Height of the backpack screen panel: header, the pack's rows, then the player inventory, as a chest. */
    public static int screenHeight(int rows){return 114+rows*18;}
    /** Inventory index of the hand a pack was opened from: the hotbar slot, 40 for the offhand, -1 for the back. */
    public static boolean handSlot(int slot){return slot>=0&&slot<9||slot==40;}
}
