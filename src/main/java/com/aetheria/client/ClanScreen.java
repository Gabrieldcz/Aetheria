package com.aetheria.client;

import com.aetheria.character.CharacterCatalog;
import com.aetheria.client.ui.UiKit;
import com.aetheria.network.ClanActionPayload;
import com.aetheria.network.ClanSyncPayload;
import com.aetheria.social.Clans;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

/**
 * Tela de gestão de Clãs 2.0: criar um clã, aceitar/recusar convites, personalizar lema e cor do brasão,
 * ver classe/nível/dimensão/status online dos membros, convidar jogadores online, promover, expulsar ou sair.
 */
@Environment(EnvType.CLIENT)
public final class ClanScreen extends Screen {
    private ClanSyncPayload data;
    private TextFieldWidget inputField;
    private int scroll;

    public ClanScreen(ClanSyncPayload data) {
        super(Text.translatable("screen.aetheria.clan"));
        this.data = data;
    }

    public static void receive(ClanSyncPayload payload) {
        var mc = MinecraftClient.getInstance();
        if (mc.currentScreen instanceof ClanScreen screen) {
            screen.data = payload;
            screen.clearAndInit();
        } else {
            mc.setScreen(new ClanScreen(payload));
        }
    }

    private int pw() { return Math.min(width - 20, 420); }
    private int ph() { return Math.min(height - 20, 290); }
    private int px() { return (width - pw()) / 2; }
    private int py() { return (height - ph()) / 2; }

    @Override
    protected void init() {
        int x = px(), y = py(), w = pw(), h = ph();
        if (data.clanName().isEmpty()) {
            // Ainda sem clã: mostra aceitar/recusar convite se houver um pendente + caixa de criação de clã.
            if (!data.pendingClan().isEmpty()) {
                addDrawableChild(ButtonWidget.builder(Text.translatable("ui.aetheria.clan.accept"),
                        b -> ClientPlayNetworking.send(new ClanActionPayload("accept", "")))
                        .dimensions(x + w - 166, y + 54, 72, 20).build());
                addDrawableChild(ButtonWidget.builder(Text.translatable("ui.aetheria.clan.decline"),
                        b -> ClientPlayNetworking.send(new ClanActionPayload("decline", "")))
                        .dimensions(x + w - 88, y + 54, 72, 20).build());
            }
            int formY = data.pendingClan().isEmpty() ? y + 76 : y + 114;
            inputField = new TextFieldWidget(textRenderer, x + 22, formY, w - 146, 20, Text.translatable("ui.aetheria.clan.name_hint"));
            inputField.setMaxLength(16);
            inputField.setPlaceholder(Text.translatable("ui.aetheria.clan.name_hint"));
            addDrawableChild(inputField);
            addDrawableChild(ButtonWidget.builder(Text.translatable("ui.aetheria.clan.create"), b -> {
                String name = inputField.getText().trim();
                if (!name.isEmpty()) ClientPlayNetworking.send(new ClanActionPayload("create", name));
            }).dimensions(x + w - 118, formY, 96, 20).build());
        } else {
            // Clã ativo: controles do líder (lema + cor), lista de membros, barra de convite, botão de sair.
            if (data.leader()) {
                inputField = new TextFieldWidget(textRenderer, x + 16, y + 72, w - 196, 18, Text.translatable("ui.aetheria.clan.motto_hint"));
                inputField.setMaxLength(Clans.MAX_MOTTO_LEN);
                inputField.setText(data.motto());
                inputField.setPlaceholder(Text.translatable("ui.aetheria.clan.motto_hint"));
                addDrawableChild(inputField);
                addDrawableChild(ButtonWidget.builder(Text.translatable("ui.aetheria.clan.save_motto"), b ->
                        ClientPlayNetworking.send(new ClanActionPayload("motto", inputField.getText())))
                        .dimensions(x + w - 174, y + 71, 76, 20).build());
                addDrawableChild(ButtonWidget.builder(Text.translatable("ui.aetheria.clan.color_btn"), b ->
                        ClientPlayNetworking.send(new ClanActionPayload("color", "")))
                        .dimensions(x + w - 92, y + 71, 76, 20).build());

                // Pílulas de convite com 1 clique para até 3 jogadores online sem clã
                int ix = x + 16, iy = y + h - 54;
                int shown = 0;
                for (String cand : data.inviteCandidates()) {
                    if (shown >= 3) break;
                    int bw = Math.min(116, textRenderer.getWidth(cand) + 34);
                    if (ix + bw > x + w - 16) break;
                    String target = cand;
                    addDrawableChild(ButtonWidget.builder(Text.translatable("ui.aetheria.clan.invite_btn", target), b ->
                            ClientPlayNetworking.send(new ClanActionPayload("invite", target)))
                            .dimensions(ix, iy, bw, 18).build());
                    ix += bw + 6;
                    shown++;
                }
            }
            addDrawableChild(ButtonWidget.builder(Text.translatable("ui.aetheria.clan.leave"), b ->
                    ClientPlayNetworking.send(new ClanActionPayload("leave", "")))
                    .dimensions(x + 16, y + h - 28, 86, 20).build());
        }
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.done"), b -> close())
                .dimensions(x + w - 96, y + h - 28, 80, 20).build());
    }

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        renderBackground(c, mx, my, delta);
        int x = px(), y = py(), w = pw(), h = ph();
        UiKit.panel(c, x, y, w, h);
        UiKit.banner(c, textRenderer, title, width / 2, y + 8, 0xFFFFE9B0);

        if (data.clanName().isEmpty()) {
            if (!data.pendingClan().isEmpty()) {
                UiKit.card(c, x + 16, y + 44, w - 32, 38, UiKit.TEXT_GOLD);
                UiKit.text(c, textRenderer, Text.translatable("ui.aetheria.clan.pending", data.pendingFrom(), data.pendingClan()).getString(), x + 24, y + 58, UiKit.TEXT_GOLD);
            }
            int promptY = data.pendingClan().isEmpty() ? y + 56 : y + 96;
            UiKit.text(c, textRenderer, Text.translatable("ui.aetheria.clan.empty_prompt").getString(), x + 22, promptY, UiKit.TEXT_MUTED);
            UiKit.text(c, textRenderer, Text.translatable("ui.aetheria.clan.chat_tip").getString(), x + 22, promptY + 52, UiKit.TEXT_MUTED);
        } else {
            int accent = 0xFF000000 | (data.color() & 0xFFFFFF);
            c.fill(x + 16, y + 46, x + 32, y + 62, accent);
            c.drawBorder(x + 16, y + 46, 16, 16, UiKit.BORDER);
            UiKit.text(c, textRenderer, data.clanName() + " (" + data.members().size() + "/" + Clans.MAX_MEMBERS + ")", x + 38, y + 47, accent);
            String mottoLine = data.motto().isEmpty()
                    ? Text.translatable("ui.aetheria.clan.no_motto").getString()
                    : data.motto();
            UiKit.text(c, textRenderer, textRenderer.trimToWidth(mottoLine, w - 60), x + 38, y + 58, UiKit.TEXT_MUTED);

            int listTop = data.leader() ? y + 98 : y + 72;
            int listBottom = data.leader() ? y + h - 62 : y + h - 34;
            c.enableScissor(x + 12, listTop, x + w - 12, listBottom);
            var members = data.members();
            for (int i = 0; i < members.size(); i++) {
                var m = members.get(i);
                int ry = listTop + i * 28 - scroll;
                if (ry + 26 < listTop || ry > listBottom) continue;
                var voc = CharacterCatalog.vocation(m.vocation());
                int stripe = voc != null ? (0xFF000000 | (voc.color() & 0xFFFFFF)) : accent;
                UiKit.card(c, x + 16, ry, w - 32, 24, stripe);
                int dot = m.online() ? 0xFF5CE07B : 0xFF707070;
                c.fill(x + 22, ry + 9, x + 27, ry + 14, dot);
                String label = m.leader() ? "★ " + m.name() : m.name();
                UiKit.text(c, textRenderer, label, x + 32, ry + 4, m.online() ? UiKit.TEXT : UiKit.TEXT_MUTED);
                String roleInfo = m.online()
                        ? Text.translatable("ui.aetheria.clan.member_online",
                        voc != null ? voc.name() : Text.translatable("ui.aetheria.clan.no_class").getString(),
                        m.level(), m.dimension()).getString()
                        : Text.translatable("ui.aetheria.clan.member_offline").getString();
                UiKit.text(c, textRenderer, textRenderer.trimToWidth(roleInfo, w - 186), x + 32, ry + 14, UiKit.TEXT_MUTED);

                if (data.leader() && !m.leader()) {
                    int pxBtn = x + w - 140, kxBtn = x + w - 76;
                    UiKit.button(c, pxBtn, ry + 4, 58, 16, Text.translatable("ui.aetheria.clan.promote"),
                            UiKit.inside(mx, my, pxBtn, ry + 4, 58, 16) && my >= listTop && my <= listBottom, true);
                    UiKit.button(c, kxBtn, ry + 4, 54, 16, Text.translatable("ui.aetheria.clan.kick"),
                            UiKit.inside(mx, my, kxBtn, ry + 4, 54, 16) && my >= listTop && my <= listBottom, true);
                }
            }
            c.disableScissor();
            if (data.leader() && data.inviteCandidates().isEmpty()) {
                UiKit.text(c, textRenderer, Text.translatable("ui.aetheria.clan.no_candidates").getString(), x + 16, y + h - 50, UiKit.TEXT_MUTED);
            }
        }
        for (var child : children()) {
            if (child instanceof net.minecraft.client.gui.Drawable d) {
                d.render(c, mx, my, delta);
            }
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && !data.clanName().isEmpty() && data.leader()) {
            int x = px(), y = py(), w = pw(), h = ph();
            int listTop = y + 98, listBottom = y + h - 62;
            if (my >= listTop && my <= listBottom) {
                var members = data.members();
                for (int i = 0; i < members.size(); i++) {
                    var m = members.get(i);
                    if (m.leader()) continue;
                    int ry = listTop + i * 28 - scroll;
                    if (UiKit.inside(mx, my, x + w - 140, ry + 4, 58, 16)) {
                        ClientPlayNetworking.send(new ClanActionPayload("promote", m.name()));
                        return true;
                    }
                    if (UiKit.inside(mx, my, x + w - 76, ry + 4, 54, 16)) {
                        ClientPlayNetworking.send(new ClanActionPayload("kick", m.name()));
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double hAmt, double vAmt) {
        int maxScroll = Math.max(0, data.members().size() * 28 - 110);
        scroll = Math.clamp(scroll - (int) (vAmt * 14), 0, maxScroll);
        return true;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
