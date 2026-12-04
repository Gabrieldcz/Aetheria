package com.aetheria.comfort;

/**
 * Quality-of-life features: vein mining (mining/VeinMining, gamerule aetheriaVeinMining), quick crop harvest,
 * backpack sorting and pickup into the worn pack (backpack/BackpackSorting), and the death point.
 */
public final class Comforts {
    public static void init(){
        com.aetheria.mining.VeinMining.init();
        QuickHarvest.init();
        com.aetheria.backpack.BackpackSorting.init();
        DeathPoint.init();
        if(net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment())ComfortTestCommands.init();
    }
    private Comforts(){}
}
