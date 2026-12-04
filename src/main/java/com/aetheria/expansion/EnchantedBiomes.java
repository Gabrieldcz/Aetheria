package com.aetheria.expansion;

import com.mojang.datafixers.util.Pair;
import net.minecraft.registry.*;
import net.minecraft.util.Identifier;
import net.minecraft.world.biome.*;
import net.minecraft.world.biome.source.util.MultiNoiseUtil;
import terrablender.api.*;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * One moderate-weight region that swaps vanilla biomes for the realm's own on the vanilla climate points, so each
 * realm biome is exactly as large as the biome it replaces and borders the same neighbours. BiomeScaleTest measures it.
 */
public final class EnchantedBiomes implements TerraBlenderApi {
    /** Region weight against TerraBlender's vanilla weight of 10: about a fifth of the overworld is realm land. */
    public static final int WEIGHT=3;
    /** Vanilla biome -> realm biome (path under aetheria:) inside the realm region. */
    public static final Map<RegistryKey<Biome>,String> REPLACEMENTS=new LinkedHashMap<>();
    static{
        REPLACEMENTS.put(BiomeKeys.FLOWER_FOREST,"prism_forest");
        REPLACEMENTS.put(BiomeKeys.BIRCH_FOREST,"prism_forest");
        REPLACEMENTS.put(BiomeKeys.DARK_FOREST,"moonlit_forest");
        REPLACEMENTS.put(BiomeKeys.SAVANNA,"cinder_forest");
        // Lands of the elemental dragons and of the forest bosses.
        REPLACEMENTS.put(BiomeKeys.FROZEN_PEAKS,"cume_glacial");
        REPLACEMENTS.put(BiomeKeys.DESERT,"dunas_de_ossos");
        REPLACEMENTS.put(BiomeKeys.SWAMP,"charco_profundo");
        REPLACEMENTS.put(BiomeKeys.JAGGED_PEAKS,"pico_das_tempestades");
        REPLACEMENTS.put(BiomeKeys.FOREST,"mata_fechada");
        REPLACEMENTS.put(BiomeKeys.SPARSE_JUNGLE,"bosque_da_serpente");
        REPLACEMENTS.put(BiomeKeys.JUNGLE,"selva_esmeralda");
        REPLACEMENTS.put(BiomeKeys.BADLANDS,"desfiladeiro_rubro");
    }
    private static RegistryKey<Biome> biome(String id){return RegistryKey.of(RegistryKeys.BIOME,Identifier.of("aetheria",id));}
    @Override public void onTerraBlenderInitialized(){
        Regions.register(new Region(Identifier.of("aetheria","enchanted_realms"),RegionType.OVERWORLD,WEIGHT){
            @Override public void addBiomes(Registry<Biome> registry,Consumer<Pair<MultiNoiseUtil.NoiseHypercube,RegistryKey<Biome>>> mapper){
                addModifiedVanillaOverworldBiomes(mapper,builder->REPLACEMENTS.forEach((vanilla,realm)->builder.replaceBiome(vanilla,biome(realm))));
            }
        });
    }
}
