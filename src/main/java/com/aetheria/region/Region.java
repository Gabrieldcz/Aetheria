package com.aetheria.region;

/**
 * Regiões de conteúdo. Juntas cobrem todos os biomas jogáveis registrados.
 *
 * <p>Classe Java pura: a tag de bioma correspondente e montada em {@code BiomeValidator}
 * a partir de {@link #id()}, o que mantem esta enum testavel sem Minecraft.</p>
 */
public enum Region {
    FOREST("forest", "overworld", "dungeon_forest"),
    PLAINS("plains", "overworld", "dungeon_plains"),
    DESERT("desert", "overworld", "dungeon_desert"),
    FROZEN("frozen", "overworld", "dungeon_frozen"),
    MOUNTAIN("mountain", "overworld", "dungeon_mountain"),
    JUNGLE("jungle", "overworld", "dungeon_jungle"),
    SWAMP("swamp", "overworld", "dungeon_swamp"),
    CAVES("caves", "overworld", "dungeon_caves"),
    NETHER("nether", "the_nether", "dungeon_nether"),
    END("end", "the_end", "dungeon_end"),
    OCEAN("ocean", "overworld", "tidal_sanctum");

    private final String id;
    private final String dimension;
    private final String dungeonId;

    Region(String id, String dimension, String dungeonId) {
        this.id = id;
        this.dimension = dimension;
        this.dungeonId = dungeonId;
    }

    public String id() {
        return this.id;
    }

    public String dimension() {
        return this.dimension;
    }

    public String dungeonId() {
        return this.dungeonId;
    }

    /** Caminho da tag de bioma, sem namespace. */
    public String tagPath() {
        return "region_" + this.id;
    }

    public String displayKey() {
        return "region.aetheria." + this.id;
    }

    public static Region byId(String id) {
        for (Region region : values()) {
            if (region.id.equals(id)) {
                return region;
            }
        }
        return null;
    }
}
