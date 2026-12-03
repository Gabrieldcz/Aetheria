package com.aetheria.client;

import com.aetheria.client.config.ClientPreferences;
import com.aetheria.client.hud.HudAtlas;
import com.aetheria.client.hud.HudBatch;
import com.aetheria.client.hud.HudLayout;
import com.aetheria.dragon.ElementalDragonEntity;
import com.aetheria.util.DragonFlight;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;

/**
 * HUD discreto no canto inferior direito, exibido enquanto se monta um {@link ElementalDragonEntity} aliado.
 * Mostra a vida do dragão, o emblema elemental, a barra de recarga do sopro (com estrela de sinergia) e o estado de altitude/voo,
 * mantido totalmente longe de {@link ResourceHud}, {@link PartyHud}, {@link QuestTracker} e da hotbar.
 */
@Environment(EnvType.CLIENT)
public final class DragonHud {
    private static final int WIDTH = 172, HEIGHT = 46;
    private static final HudAtlas.Sprite PANEL = HudAtlas.get("panel"), GEM = HudAtlas.get("gem"), BAR_TRACK = HudAtlas.get("bar_track"), BAR_FILL = HudAtlas.get("bar_fill"),
            ICON_HEALTH = HudAtlas.get("icon_health"), ICON_BREATH = HudAtlas.get("state_burn");
    private static final int[] ELEMENT_COLORS = {
            0xFF7AD7F0, 0xFFFF6E2E, 0xFFD9D4C8, 0xFF6BA84F, 0xFFF2D64B,
            0xFF3F9BFF, 0xFFD88CFF, 0xFF8A5CF5, 0xFF58C46B, 0xFFE2B45A
    };

    public static void render(DrawContext c, RenderTickCounter ticks) {
        var mc = MinecraftClient.getInstance();
        var prefs = ClientPreferences.get();
        if (!prefs.enabled || !prefs.dragonHud || mc.player == null || mc.player.isSpectator()
                || mc.options.hudHidden || mc.currentScreen != null) {
            return;
        }
        if (!(mc.player.getVehicle() instanceof ElementalDragonEntity dragon) || !dragon.ally()) {
            return;
        }
        int sw = c.getScaledWindowWidth(), sh = c.getScaledWindowHeight();
        int x = sw - WIDTH - 6;
        int y = sh - HEIGHT - 8;
        // On a narrow window the corner is taken by the hotbar and the vitals: the card goes above them.
        if (ResourceHud.active()) {
            var plan = ResourceHud.plan();
            if (x < plan.centre() + HudLayout.halfWidth(plan) + 4) y = Math.round(plan.stackTop()) - HEIGHT - 14;
        } else if (x < sw / 2 + 95) y = sh - HEIGHT - 44;
        int elColor = ELEMENT_COLORS[Math.floorMod(dragon.element(), ELEMENT_COLORS.length)];
        var font = mc.textRenderer;
        float alpha = Math.clamp(prefs.opacity, .4F, 1);
        int tone = HudBatch.alpha(0xFFFFFFFF, alpha);
        var b = HudBatch.shared();
        b.begin(c);
        b.panel(PANEL, x, y, x + WIDTH, y + HEIGHT, 8, tone);

        boolean synergy = DragonFlight.elementalSynergy(ClientCharacter.get().vocation(), dragon.elementId());
        String name = dragon.getName().getString() + (synergy ? " ✦" : "");
        String alt = (dragon.flying() ? "✈ " : "") + "Y:" + dragon.getBlockY();
        int aw = font.getWidth(alt);
        b.draw(GEM, x + 12, y + 10, 1, HudBatch.alpha(elColor, alpha));
        b.text(font, font.trimToWidth(name, WIDTH - aw - 34), x + 19, y + 6, 1, 0, HudBatch.alpha(elColor, alpha), true);
        b.text(font, alt, x + WIDTH - 9, y + 6, 1, 2, HudBatch.alpha(dragon.flying() ? 0xFFAEE8FF : 0xFFB0A695, alpha), false);

        // the dragon's life, then its breath filling back
        float length = WIDTH - 76, mid = x + 20 + length / 2;
        float hpFrac = dragon.getMaxHealth() <= 0 ? 0 : Math.clamp(dragon.getHealth() / dragon.getMaxHealth(), 0F, 1F);
        b.draw(ICON_HEALTH, x + 12, y + 23, .6F, tone);
        b.bar(BAR_TRACK, BAR_FILL, mid, y + 23, length, 1, hpFrac, 0, HudBatch.alpha(0xFFE8544C, alpha), 0, tone);
        b.text(font, (int) Math.ceil(dragon.getHealth()) + "/" + (int) Math.ceil(dragon.getMaxHealth()), x + WIDTH - 9, y + 20, .75F, 2, HudBatch.alpha(0xFFF7EFE2, alpha), true);

        int cd = dragon.breathCooldownLeft();
        int maxCd = Math.max(1, dragon.breathCooldownMax());
        float readyFrac = cd <= 0 ? 1F : Math.clamp(1F - (cd / (float) maxCd), 0F, 1F);
        b.draw(ICON_BREATH, x + 12, y + 36, .6F, tone);
        b.bar(BAR_TRACK, BAR_FILL, mid, y + 36, length, 1, readyFrac, 0, HudBatch.alpha(cd <= 0 ? elColor : HudBatch.mix(elColor, 0xFF30343C, .5F), alpha), 0, tone);
        String cdLabel = cd <= 0
                ? Text.translatable("hud.aetheria.dragon.breath_ready_short").getString()
                : String.format(java.util.Locale.ROOT, "%.1fs", cd / 20.0);
        b.text(font, cdLabel, x + WIDTH - 9, y + 33, .75F, 2, HudBatch.alpha(cd <= 0 ? elColor : 0xFFEAE2D2, alpha), true);
        b.finish();
    }

    private DragonHud() {}
}
