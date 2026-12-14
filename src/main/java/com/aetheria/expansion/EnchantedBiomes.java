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
 * Uma região de peso moderado que troca biomas vanilla pelos do próprio reino nos pontos climáticos vanilla, de modo que cada
 * bioma do reino tenha exatamente o tamanho do bioma que substitui e faça divisa com os mesmos vizinhos. BiomeScaleTest mede isso.
 */
public final class EnchantedBiomes implements TerraBlenderApi {
    /** Peso da região contra o peso vanilla 10 do TerraBlender: cerca de um quinto do overworld é terra do reino. */
    public static final int WEIGHT=3;
    /** Bioma vanilla -> bioma do reino (caminho sob aetheria:) dentro da região do reino. */
    public static final Map<RegistryKey<Biome>,String> REPLACEMENTS=new LinkedHashMap<>();
    static{
        REPLACEMENTS.put(BiomeKeys.FLOWER_FOREST,"prism_forest");
        REPLACEMENTS.put(BiomeKeys.BIRCH_FOREST,"prism_forest");
        REPLACEMENTS.put(BiomeKeys.DARK_FOREST,"moonlit_forest");
        REPLACEMENTS.put(BiomeKeys.SAVANNA,"cinder_forest");
        // Decision 14/12: the plateau too, or the ash forest only came in patches of 4 chunks or fewer (the savanna alone is thin).
        REPLACEMENTS.put(BiomeKeys.SAVANNA_PLATEAU,"cinder_forest");
        REPLACEMENTS.put(BiomeKeys.WINDSWEPT_SAVANNA,"cinder_forest");
        // Terras dos dragões elementais e dos bosses da floresta.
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
        RealmSurface.register();
        Regions.register(new Region(Identifier.of("aetheria","enchanted_realms"),RegionType.OVERWORLD,WEIGHT){
            @Override public void addBiomes(Registry<Biome> registry,Consumer<Pair<MultiNoiseUtil.NoiseHypercube,RegistryKey<Biome>>> mapper){
                addModifiedVanillaOverworldBiomes(mapper,builder->REPLACEMENTS.forEach((vanilla,realm)->builder.replaceBiome(vanilla,biome(realm))));
            }
        });
    }
}
