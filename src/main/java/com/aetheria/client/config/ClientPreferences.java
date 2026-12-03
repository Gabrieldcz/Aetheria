package com.aetheria.client.config;

import com.aetheria.Aetheria;
import com.google.gson.GsonBuilder;
import net.fabricmc.api.*;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

/** Opções visuais locais. A jogabilidade e as quantidades de recursos continuam sob autoridade do servidor. */
@Environment(EnvType.CLIENT)
public final class ClientPreferences {
    public String _comment = "Aetheria client visuals. HUD scale 0.65..1.25; opacity 0.4..1.0; hudLayout brasao, cantos or minimo. H opens settings; keys are remappable.";
    public boolean enabled = true;
    public float hudScale = 1;
    public float opacity = 1;
    /** Which of the layouts of client/hud/HudLayout is drawn: "brasao" (the crest over the hotbar), "cantos" or "minimo". */
    public String hudLayout = "brasao";
    /** The dark corners and the beat of the orb when life runs low. */
    public boolean lowHealthVignette = true;
    public boolean numbers = true;
    /** Revisão do layout; configurações salvas antes do HUD de vitais segmentado ganham os valores nas barras ligados uma vez. */
    /** Which HUD these settings were written for. New settings are born current; a file that does not say is from before the field existed. */
    public int hudVersion = 3;
    public boolean portrait = false;
    public boolean reducedMotion = false;
    public boolean skillBar = true;
    public boolean questTracker = true;
    public boolean partyHud = true;
    public boolean dragonHud = true;
    /** Números flutuantes sobre o que o jogador acerta. */
    public boolean damageNumbers = true;
    /** O solavanco de câmera dos golpes pesados e das aterrissagens (o movimento reduzido também o desliga). */
    public boolean cameraShake = true;
    /** Com a trava de mira ativa, um movimento lateral rápido do mouse passa a trava para o inimigo daquele lado. */
    public boolean lockOnFlick = true;
    /** A thrown spell let go within four degrees of a foe goes to that foe (and leads it if it is walking). */
    public boolean aimAssist = true;
    /** A heavy blow of your own holds the picture still for a beat (see HitStop). */
    public boolean hitStop = true;
    /** Quanto das folhas, esporos, brasas e névoa que flutuam nos biomas é desenhado: 0 nada, 1 tudo. */
    public float ambience = 1;
    /** The one-time hint about the Traveler's Diary (Y) was shown. */
    public boolean keyGuideHinted = false;
    /**
     * How much the game helps: "off" (the diary only records: no mark in the corner, no directions in rumors, no hint
     * of how a quest begins), "subtle" (a mark and the sound of a page for first times; rumors say which way) or
     * "normal" (each new note is named in the corner; rumors also say how far; quests say their first step).
     */
    public String hints = "subtle";
    public static final java.util.List<String> HINT_LEVELS = java.util.List.of("off", "subtle", "normal");
    private static ClientPreferences current = new ClientPreferences();
    private static Path path() { return FabricLoader.getInstance().getConfigDir().resolve("aetheria-client.json"); }
    public static ClientPreferences get() { return current; }
    public static void defaults() { current = new ClientPreferences(); }
    public static void load() {
        if (!Files.exists(path())) return;
        try {
            var json = com.google.gson.JsonParser.parseString(Files.readString(path(), StandardCharsets.UTF_8));
            var loaded = new com.google.gson.Gson().fromJson(json, ClientPreferences.class);
            if (loaded != null) {
                if (!json.isJsonObject() || !json.getAsJsonObject().has("hudVersion")) loaded.hudVersion = 0;
                loaded.validate(); current = loaded;
            }
        } catch (Exception error) {
            Aetheria.LOGGER.warn("[Aetheria] Invalid client visual settings; using defaults: {}", error.getMessage());
        }
    }
    public void validate() {
        hudScale = Float.isFinite(hudScale) ? Math.clamp(hudScale, .65F, 1.25F) : 1;
        opacity = Float.isFinite(opacity) ? Math.clamp(opacity, .4F, 1F) : 1F;
        if (hudLayout == null || !java.util.List.of(com.aetheria.client.hud.HudLayout.NAMES).contains(hudLayout)) hudLayout = "brasao";
        ambience = Float.isFinite(ambience) ? Math.clamp(ambience, 0F, 1F) : 1F;
        if (hints == null || !HINT_LEVELS.contains(hints)) hints = "subtle";
        if (hudVersion < 2) { numbers = true; hudVersion = 2; }
        // The Renascimento HUD: the old panel's see-through setting was for its background; the new art starts opaque.
        if (hudVersion < 3) { opacity = 1; hudLayout = "brasao"; hudVersion = 3; }
    }
    public static void save() {
        current.validate();
        try {
            Files.createDirectories(path().getParent());
            var temporary = path().resolveSibling("aetheria-client.json.tmp");
            Files.writeString(temporary, new GsonBuilder().setPrettyPrinting().create().toJson(current), StandardCharsets.UTF_8);
            try { Files.move(temporary, path(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException ignored) { Files.move(temporary, path(), StandardCopyOption.REPLACE_EXISTING); }
        } catch (Exception error) { Aetheria.LOGGER.error("[Aetheria] Could not save client visual settings", error); }
    }
}
