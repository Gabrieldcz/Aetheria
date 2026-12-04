package com.aetheria.region;

import com.aetheria.Aetheria;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;

/** Descobre a regiao de uma posicao do mundo pela tag de bioma. */
public final class RegionService {

    public static Region regionAt(ServerWorld world, BlockPos pos) {
        RegistryEntry<Biome> biome = world.getBiome(pos);
        for (Region region : Region.values()) {
            TagKey<Biome> tag = TagKey.of(RegistryKeys.BIOME,
                    Identifier.of(Aetheria.MOD_ID, region.tagPath()));
            if (biome.isIn(tag)) {
                return region;
            }
        }
        return null;
    }

    private RegionService() {
    }
}
