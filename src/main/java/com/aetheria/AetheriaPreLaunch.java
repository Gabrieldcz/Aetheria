package com.aetheria;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Sets TerraBlender's overworld region size once, before TerraBlender reads its config. Size 2 (256-block region cells
 * instead of the default 512) interleaves the realm biomes with vanilla ones: a realm biome stays a few hundred blocks
 * across and even rare ones (badlands, deserts, peaks) get a realm patch within a few kilometres. An earlier build widened
 * the climate noise and set 4, which made biomes run for kilometres; the v2 marker overwrites that value once, and a player
 * who edits it afterwards keeps their choice.
 */
public final class AetheriaPreLaunch implements PreLaunchEntrypoint {
    public static final int REGION_SIZE = 2;

    @Override public void onPreLaunch() {
        Path dir = FabricLoader.getInstance().getConfigDir();
        Path marker = dir.resolve("aetheria").resolve("terrablender-tuned-v2");
        Path config = dir.resolve("terrablender.toml");
        try {
            if (Files.exists(marker)) return;
            Files.createDirectories(marker.getParent());
            if (Files.exists(config)) {
                String text = Files.readString(config);
                String tuned = text.replaceAll("overworld_region_size\\s*=\\s*\\d+", "overworld_region_size = " + REGION_SIZE);
                if (!tuned.equals(text)) Files.writeString(config, tuned);
            } else {
                Files.writeString(config, "[general]\n\toverworld_region_size = " + REGION_SIZE + "\n");
            }
            Files.writeString(marker, "overworld_region_size=" + REGION_SIZE + "\n");
        } catch (Exception e) {
            System.err.println("[Aetheria] Could not tune TerraBlender region size: " + e);
        }
    }
}
