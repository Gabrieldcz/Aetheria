package com.aetheria.expansion;

import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.util.Identifier;
import net.minecraft.world.biome.Biome;

/**
 * F12: what kind of land a biome is, by tag. The world features asked by name ("desert", "badlands", "snow"...),
 * so the realm's own deserts and peaks (dunas_de_ossos, cume_glacial, pico_das_tempestades) got moss and logs.
 * The lists live in data/aetheria/tags/worldgen/biome/land/{sandy_land,snowy_land,marsh_land,peak_land}.json.
 */
public final class BiomeKinds {
    private BiomeKinds(){}
    public static final TagKey<Biome> SANDY=TagKey.of(RegistryKeys.BIOME,Identifier.of("aetheria","land/sandy_land"));
    public static final TagKey<Biome> SNOWY=TagKey.of(RegistryKeys.BIOME,Identifier.of("aetheria","land/snowy_land"));
    public static final TagKey<Biome> MARSH=TagKey.of(RegistryKeys.BIOME,Identifier.of("aetheria","land/marsh_land"));
    public static final TagKey<Biome> PEAK=TagKey.of(RegistryKeys.BIOME,Identifier.of("aetheria","land/peak_land"));
    /** Desert, badlands and the realm's two dry biomes. */
    public static boolean sandy(RegistryEntry<Biome> b){return b.isIn(SANDY);}
    /** Snow, ice and the high peaks, the realm's two included. */
    public static boolean snowy(RegistryEntry<Biome> b){return b.isIn(SNOWY);}
    /** Swamps, mangroves and the Charco Profundo. */
    public static boolean marsh(RegistryEntry<Biome> b){return b.isIn(MARSH);}
    /** The high mountains: peaks, slopes, groves and the realm's two summits. */
    public static boolean peak(RegistryEntry<Biome> b){return b.isIn(PEAK);}
    /** Sand on the ground: the sandy lands and the beaches. */
    public static boolean sandOrBeach(RegistryEntry<Biome> b){return sandy(b)||b.isIn(BiomeTags.IS_BEACH);}
}
