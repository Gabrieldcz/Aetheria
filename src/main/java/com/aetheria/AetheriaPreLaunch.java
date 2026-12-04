package com.aetheria;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Define uma vez o tamanho de região do overworld do TerraBlender, antes de o TerraBlender ler sua config. Tamanho 2 (células de região de 256 blocos
 * em vez das 512 padrão) intercala os biomas do reino com os vanilla: um bioma do reino fica com poucas centenas de blocos
 * de largura e até os raros (badlands, desertos, picos) ganham um trecho do reino a poucos quilômetros. Uma build anterior alargava
 * o ruído climático e usava 4, o que fazia os biomas se estenderem por quilômetros; o marcador v2 sobrescreve esse valor uma vez, e o jogador
 * que o editar depois mantém sua escolha.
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
