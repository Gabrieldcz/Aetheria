package com.aetheria.client;

import com.aetheria.client.config.ClientPreferences;
import com.aetheria.network.PartyHudPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;

import java.util.List;

/**
 * HUD compacto de Clã / Grupo da mesma dimensão, renderizado abaixo de {@link ResourceHud} quando há companheiros de clã aliados online.
 * Mostra até 5 aliados com faixa da cor da classe, barra de vida em tempo real e distância em blocos.
 */
@Environment(EnvType.CLIENT)
public final class PartyHud {
    private static final int WIDTH = 148, ROW_H = 19;
    private static PartyHudPayload state = new PartyHudPayload("", 0xE8C46A, List.of());

    public static void receive(PartyHudPayload payload) {
        state = payload;
    }

    public static void reset() {
        state = new PartyHudPayload("", 0xE8C46A, List.of());
    }

    public static void render(DrawContext c, RenderTickCounter ticks) {
        var mc = MinecraftClient.getInstance();
        var prefs = ClientPreferences.get();
        if (!prefs.enabled || !prefs.partyHud || mc.player == null || mc.player.isSpectator()
                || mc.options.hudHidden || mc.currentScreen != null || state.allies().isEmpty()) {
            return;
        }
        int x = 6;
        int y = Math.round(6 + (ResourceHud.HEIGHT + 16) * prefs.hudScale);
        int rows = Math.min(5, state.allies().size());
        int h = 16 + rows * ROW_H;
        int clanColor = 0xFF000000 | (state.clanColor() & 0xFFFFFF);

        c.fill(x, y, x + WIDTH, y + h, 0xA8161310);
        c.fill(x, y, x + WIDTH, y + 1, clanColor);
        c.drawBorder(x, y, WIDTH, h, 0x805A4A36);
        var font = mc.textRenderer;
        c.drawText(font, font.trimToWidth(state.clanName(), WIDTH - 10), x + 5, y + 4, clanColor, true);

        for (int i = 0; i < rows; i++) {
            var a = state.allies().get(i);
            int ry = y + 15 + i * ROW_H;
            int accent = 0xFF000000 | (a.classColor() & 0xFFFFFF);
            c.fill(x + 3, ry + 1, x + 5, ry + ROW_H - 2, accent);
            String dist = a.distance() + "m";
            int dw = font.getWidth(dist);
            c.drawText(font, font.trimToWidth(a.name(), WIDTH - dw - 16), x + 8, ry + 1, 0xFFEDE2CE, false);
            c.drawText(font, dist, x + WIDTH - 5 - dw, ry + 1, 0xFFA69B86, false);

            int bx = x + 8, by = ry + 11, bw = WIDTH - 13, bh = 5;
            c.fill(bx, by, bx + bw, by + bh, 0xFF14110E);
            float frac = a.maxHp() <= 0 ? 0 : Math.clamp(a.hp() / a.maxHp(), 0F, 1F);
            int fw = Math.round(bw * frac);
            int barCol = frac > 0.5F ? 0xFF56C96E : frac > 0.25F ? 0xFFE6A83A : 0xFFE04848;
            if (fw > 0) c.fill(bx, by, bx + fw, by + bh, barCol);
        }
    }

    private PartyHud() {}
}
