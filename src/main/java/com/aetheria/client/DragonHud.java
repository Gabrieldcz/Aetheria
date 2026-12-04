package com.aetheria.client;

import com.aetheria.client.config.ClientPreferences;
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
        int elColor = ELEMENT_COLORS[Math.floorMod(dragon.element(), ELEMENT_COLORS.length)];
        var font = mc.textRenderer;

        c.fill(x, y, x + WIDTH, y + HEIGHT, 0xB814110E);
        c.fill(x, y, x + 3, y + HEIGHT, elColor);
        c.drawBorder(x, y, WIDTH, HEIGHT, 0x906A563C);

        boolean synergy = DragonFlight.elementalSynergy(ClientCharacter.get().vocation(), dragon.elementId());
        String name = dragon.getName().getString() + (synergy ? " ✦" : "");
        String alt = (dragon.flying() ? "✈ " : "") + "Y:" + dragon.getBlockY();
        int aw = font.getWidth(alt);
        c.drawText(font, font.trimToWidth(name, WIDTH - aw - 16), x + 8, y + 5, elColor, true);
        c.drawText(font, alt, x + WIDTH - 6 - aw, y + 5, dragon.flying() ? 0xFFAEE8FF : 0xFFB0A695, false);

        // Barra de vida do dragão
        int bx = x + 8, bw = WIDTH - 14;
        int hpY = y + 18;
        float hpFrac = dragon.getMaxHealth() <= 0 ? 0 : Math.clamp(dragon.getHealth() / dragon.getMaxHealth(), 0F, 1F);
        c.fill(bx, hpY, bx + bw, hpY + 8, 0xFF1E1714);
        int hpw = Math.round(bw * hpFrac);
        if (hpw > 0) c.fillGradient(bx, hpY, bx + hpw, hpY + 8, 0xFFE85454, 0xFF9C2028);
        String hpText = (int) Math.ceil(dragon.getHealth()) + "/" + (int) Math.ceil(dragon.getMaxHealth());
        c.drawText(font, hpText, bx + bw - font.getWidth(hpText) - 2, hpY, 0xFFF7EFE2, true);

        // Barra de recarga do sopro
        int cdY = y + 31;
        int cd = dragon.breathCooldownLeft();
        int maxCd = Math.max(1, dragon.breathCooldownMax());
        float readyFrac = cd <= 0 ? 1F : Math.clamp(1F - (cd / (float) maxCd), 0F, 1F);
        c.fill(bx, cdY, bx + bw, cdY + 8, 0xFF161820);
        int cdw = Math.round(bw * readyFrac);
        if (cdw > 0) c.fill(bx, cdY, bx + cdw, cdY + 8, cd <= 0 ? elColor : (elColor & 0x00FFFFFF) | 0x88000000);
        String cdLabel = cd <= 0
                ? Text.translatable("hud.aetheria.dragon.breath_ready").getString()
                : Text.translatable("hud.aetheria.dragon.breath_cd", String.format(java.util.Locale.ROOT, "%.1fs", cd / 20.0)).getString();
        c.drawText(font, font.trimToWidth(cdLabel, bw - 4), bx + 3, cdY, cd <= 0 ? 0xFF14110E : 0xFFEAE2D2, false);
    }

    private DragonHud() {}
}
