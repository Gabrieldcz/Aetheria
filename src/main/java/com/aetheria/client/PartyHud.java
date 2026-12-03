package com.aetheria.client;

import com.aetheria.client.config.ClientPreferences;
import com.aetheria.client.hud.HudAtlas;
import com.aetheria.client.hud.HudBatch;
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
    private static final int WIDTH = 148, ROW_H = 20;
    private static final HudAtlas.Sprite PANEL = HudAtlas.get("panel"), GEM = HudAtlas.get("gem"), BAR_TRACK = HudAtlas.get("bar_track"), BAR_FILL = HudAtlas.get("bar_fill");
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
        int y = Math.max(6, ResourceHud.cornerBottom() + 8);
        int rows = Math.min(5, state.allies().size());
        int h = 20 + rows * ROW_H;
        float alpha = Math.clamp(prefs.opacity, .4F, 1);
        int tone = HudBatch.alpha(0xFFFFFFFF, alpha), clanColor = 0xFF000000 | (state.clanColor() & 0xFFFFFF);
        var font = mc.textRenderer;
        var b = HudBatch.shared();
        b.begin(c);
        b.panel(PANEL, x, y, x + WIDTH, y + h, 8, tone);
        b.text(font, font.trimToWidth(state.clanName(), WIDTH - 18), x + 9, y + 6, 1, 0, HudBatch.alpha(clanColor, alpha), true);
        for (int i = 0; i < rows; i++) {
            var a = state.allies().get(i);
            int ry = y + 18 + i * ROW_H;
            // a gem in the colour of the ally's class, the name, the distance, and the life under them
            b.draw(GEM, x + 12, ry + 4, .8F, HudBatch.alpha(0xFF000000 | (a.classColor() & 0xFFFFFF), alpha));
            String dist = a.distance() + "m";
            int dw = font.getWidth(dist);
            b.text(font, font.trimToWidth(a.name(), WIDTH - dw - 32), x + 18, ry, 1, 0, HudBatch.alpha(0xFFEDE2CE, alpha), false);
            b.text(font, dist, x + WIDTH - 9, ry, 1, 2, HudBatch.alpha(0xFFA69B86, alpha), false);
            float frac = a.maxHp() <= 0 ? 0 : Math.clamp(a.hp() / a.maxHp(), 0F, 1F);
            int barCol = frac > 0.5F ? 0xFF56C96E : frac > 0.25F ? 0xFFE6A83A : 0xFFE04848;
            b.bar(BAR_TRACK, BAR_FILL, x + WIDTH / 2F, ry + 13, WIDTH - 18, 1, frac, 0, HudBatch.alpha(barCol, alpha), 0, tone);
        }
        b.finish();
    }

    private PartyHud() {}
}
