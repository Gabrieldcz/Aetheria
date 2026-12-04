package com.aetheria.client;

import com.aetheria.city.CityReputation;
import com.aetheria.client.ui.UiKit;
import com.aetheria.network.TravelRequestPayload;
import com.aetheria.network.TravelSyncPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.List;

/**
 * Tela limpa do mapa de viagem rápida, aberta ao clicar numa Pedra de Passagem de cidade já descoberta.
 * Mostra só os destinos desbloqueados pelo jogador, a distância, o nível de reputação e a tarifa em esmeraldas.
 */
@Environment(EnvType.CLIENT)
public final class TravelScreen extends Screen {
    private final TravelSyncPayload data;

    public TravelScreen(TravelSyncPayload data) {
        super(Text.translatable("screen.aetheria.travel"));
        this.data = data;
    }

    private int panelW() { return Math.min(width - 20, 400); }
    private int panelH() { return Math.min(height - 20, Math.max(150, 88 + Math.max(1, data.entries().size()) * 34)); }

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        renderBackground(c, mx, my, delta);
        int w = panelW(), h = panelH(), x = (width - w) / 2, y = (height - h) / 2;
        UiKit.panel(c, x, y, w, h);
        UiKit.banner(c, textRenderer, title, width / 2, y + 8, 0xFFFFE9B0);
        Text sub = Text.translatable("ui.aetheria.travel.subtitle", Text.translatable("city.aetheria." + data.origin()));
        UiKit.centered(c, textRenderer, sub.getString(), width / 2, y + 36, UiKit.TEXT_MUTED);

        List<TravelSyncPayload.Entry> entries = data.entries();
        if (entries.isEmpty()) {
            UiKit.centered(c, textRenderer, Text.translatable("ui.aetheria.travel.none").getString(), width / 2, y + 72, UiKit.TEXT_MUTED);
        }
        for (int i = 0; i < entries.size(); i++) {
            var e = entries.get(i);
            int ry = y + 54 + i * 34;
            int accent = e.current() ? 0xFF567462 : UiKit.TEXT_GOLD;
            UiKit.card(c, x + 14, ry, w - 28, 30, accent);
            Text cityName = Text.translatable("city.aetheria." + e.id());
            UiKit.text(c, textRenderer, cityName.getString(), x + 22, ry + 5, e.current() ? UiKit.TEXT_GREEN : UiKit.TEXT_GOLD);
            var ranks = CityReputation.Rank.values();
            var rank = ranks[Math.clamp(e.rankOrdinal(), 0, ranks.length - 1)];
            Text meta = e.current()
                    ? Text.translatable("ui.aetheria.travel.here", Text.translatable(rank.translationKey))
                    : Text.translatable("ui.aetheria.travel.meta", e.distance(), Text.translatable(rank.translationKey));
            UiKit.text(c, textRenderer, meta.getString(), x + 22, ry + 17, UiKit.TEXT_MUTED);

            int bx = x + w - 110, by = ry + 5, bw = 88, bh = 20;
            Text btn = e.current()
                    ? Text.translatable("ui.aetheria.travel.current_btn")
                    : e.cost() <= 0
                    ? Text.translatable("ui.aetheria.travel.go_free")
                    : Text.translatable("ui.aetheria.travel.go_cost", e.cost());
            UiKit.button(c, bx, by, bw, bh, btn, !e.current() && UiKit.inside(mx, my, bx, by, bw, bh), !e.current());
        }
        int cx = width / 2 - 48, cy = y + h - 26;
        UiKit.button(c, cx, cy, 96, 18, Text.translatable("gui.done"), UiKit.inside(mx, my, cx, cy, 96, 18), true);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return super.mouseClicked(mx, my, button);
        int w = panelW(), h = panelH(), x = (width - w) / 2, y = (height - h) / 2;
        if (UiKit.inside(mx, my, width / 2 - 48, y + h - 26, 96, 18)) {
            close();
            return true;
        }
        var entries = data.entries();
        for (int i = 0; i < entries.size(); i++) {
            var e = entries.get(i);
            int ry = y + 54 + i * 34;
            int bx = x + w - 110, by = ry + 5;
            if (!e.current() && UiKit.inside(mx, my, bx, by, 88, 20)) {
                ClientPlayNetworking.send(new TravelRequestPayload(e.id()));
                close();
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
