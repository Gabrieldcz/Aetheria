package com.aetheria.comfort;

/**
 * Recursos de qualidade de vida: mineração de veio (mining/VeinMining, gamerule aetheriaVeinMining), colheita rápida,
 * organização da mochila e coleta para a mochila equipada (backpack/BackpackSorting), e o ponto de morte.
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
