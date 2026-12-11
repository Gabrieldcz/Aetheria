package com.aetheria.client.ui;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * Kit visual do mod: painel, barra, botao e textos.
 *
 * <p>Centralizar aqui e o que mantem HUD, arvore, missoes e atributos com a mesma
 * linguagem visual. Se a paleta mudar, muda em um lugar so.</p>
 */
public final class UiKit {

    // Painel
    public static final int PANEL_TOP = 0xFC172334;
    public static final int PANEL_BOTTOM = 0xFC080E1A;
    public static final int PANEL_SHADOW = 0x70000000;
    public static final int BORDER = 0xFF907647;
    public static final int BORDER_SOFT = 0x454F6A85;
    public static final int HEADER_STRIP = 0x50000000;

    // Texto
    public static final int TEXT = 0xFFEBE5D8;
    public static final int TEXT_MUTED = 0xFF93A3B9;
    public static final int TEXT_GOLD = 0xFFE8C46A;
    public static final int TEXT_GREEN = 0xFF6EE8B8;
    public static final int TEXT_RED = 0xFFE86A6A;

    // Barras: as mesmas cores dos vasos do HUD (tools/generate_hud_textures.py), vigor âmbar e mana azul.
    public static final int BAR_TRACK = 0xFF0B1210;
    public static final int BAR_FRAME = 0xFF040806;
    public static final int VIGOR_A = 0xFFFFC850;
    public static final int VIGOR_B = 0xFFD07A16;
    public static final int MANA_A = 0xFF78B8FF;
    public static final int MANA_B = 0xFF2F58D8;
    /** O verde-água das gemas: o que está ligado, escolhido ou em foco. */
    public static final int TEAL = 0xFF5CDECE;
    public static final int TEAL_DARK = 0xFF16606A;

    // Sprites pintados por tools/generate_gui_textures.py: pedra noturna entalhada, filigrana de ouro e gemas de éter.
    private static Identifier sprite(String name) { return Identifier.of("aetheria", name); }
    public static final Identifier FRAME = sprite("frame"), FRAME_SMALL = sprite("frame_small"), BANNER = sprite("banner"),
            BUTTON = sprite("button"), BUTTON_HOVER = sprite("button_hover"), BUTTON_DISABLED = sprite("button_disabled"),
            CARD = sprite("card"), CARD_SELECTED = sprite("card_selected"), TAB = sprite("tab"), TAB_ACTIVE = sprite("tab_active"),
            SLOT = sprite("slot"), BAR_FRAME_SPRITE = sprite("bar_frame");

    /** Painel: moldura de pedra com filigrana dourada e gemas nos cantos, página escura e um ornamento sob o título. */
    public static void panel(DrawContext context, int x, int y, int width, int height) {
        context.fill(x + 4, y + 5, x + width + 4, y + height + 5, PANEL_SHADOW);
        context.drawGuiTexture(FRAME, x, y, width, height);
        context.fillGradient(x + 13, y + 13, x + width - 13, y + 46, 0x40000000, 0x00000000);
        flourish(context, x + 16, y + 46, width - 32);
    }

    /** Moldura mais leve, para caixas de diálogo e dicas. */
    public static void framed(DrawContext context, int x, int y, int width, int height) {
        context.fill(x + 3, y + 4, x + width + 3, y + height + 4, PANEL_SHADOW);
        context.drawGuiTexture(FRAME_SMALL, x, y, width, height);
    }

    /** Fita de título com pontas em cauda de andorinha. */
    public static void banner(DrawContext context, TextRenderer renderer, Text label, int centerX, int y, int color) {
        int width = renderer.getWidth(label) + 44;
        context.drawGuiTexture(BANNER, centerX - width / 2, y, width, 24);
        context.drawCenteredTextWithShadow(renderer, label, centerX, y + 8, color);
    }

    /** Divisor ornamental: linha dourada que se afina nas pontas, com um losango de éter no meio. */
    public static void flourish(DrawContext c, int x, int y, int width) {
        int mid = x + width / 2;
        for (int i = 0; i < width / 2; i += 2) {
            int alpha = Math.min(255, 30 + i * 450 / Math.max(1, width));
            c.fill(x + i, y, x + i + 2, y + 1, alpha << 24 | 0xE8C46A);
            c.fill(x + width - i - 2, y, x + width - i, y + 1, alpha << 24 | 0xE8C46A);
        }
        diamond(c, mid, y, 3, 0xFF8F7440);
        diamond(c, mid, y, 2, 0xFF5CDECE);
    }

    /** Barra de recurso com moldura, trilho, gradiente e brilho superior. */
    public static void bar(DrawContext context, int x, int y, int width, int height,
                           float fraction, int colorA, int colorB) {
        context.drawGuiTexture(BAR_FRAME_SPRITE, x - 2, y - 2, width + 4, height + 4);
        int filled = Math.round(width * clamp01(fraction));
        if (filled > 0) {
            context.fillGradient(x, y, x + filled, y + height, colorA, colorB);
            context.fill(x, y, x + filled, y + 1, 0x66FFFFFF);
        }
    }

    public static void button(DrawContext context, int x, int y, int width, int height,
                              Text label, boolean hovered, boolean enabled) {
        context.drawGuiTexture(!enabled ? BUTTON_DISABLED : hovered ? BUTTON_HOVER : BUTTON, x, y, width, height);
        int color = !enabled ? TEXT_MUTED : hovered ? 0xFFFFF4D2 : TEXT;
        context.drawCenteredTextWithShadow(net.minecraft.client.MinecraftClient.getInstance().textRenderer,
                label, x + width / 2, y + (height - 8) / 2, color);
    }

    /** Turn arrow, 8x8 pixel art drawn at twice the size (16x16): a ring open on the right with the head at its top end.
     *  The font's arrow glyph was too small to read. */
    private static final String[] TURN = {"..####..", ".#....##", "#....###", "#.......", "#.......", "#......#", ".#....#.", "..####.."};
    public static void turnArrow(DrawContext c, int x, int y, int color) {
        // Shadow first, then the arrow, so no shadow pixel lands on the arrow itself.
        for (int pass = 0; pass < 2; pass++) for (int row = 0; row < TURN.length; row++) for (int col = 0; col < TURN[row].length(); col++)
            if (TURN[row].charAt(col) == '#') { int px = x + col * 2 + (pass == 0 ? 1 : 0), py = y + row * 2 + (pass == 0 ? 1 : 0);
                c.fill(px, py, px + 2, py + 2, pass == 0 ? 0xFF2A2116 : color); }
    }
    public static boolean inside(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    public static void text(DrawContext context, TextRenderer renderer, String value, int x, int y, int color) {
        context.drawText(renderer, Text.literal(value), x, y, color, false);
    }

    public static void textShadow(DrawContext context, TextRenderer renderer, String value, int x, int y, int color) {
        context.drawText(renderer, Text.literal(value), x, y, color, true);
    }

    public static void centered(DrawContext context, TextRenderer renderer, String value, int centerX, int y, int color) {
        context.drawCenteredTextWithShadow(renderer, Text.literal(value), centerX, y, color);
    }

    /** Barra horizontal fina, usada como divisor. */
    public static void divider(DrawContext context, int x, int y, int width) {
        flourish(context, x, y, width);
    }

    /** Aba em forma de flâmula; a ativa é turquesa com bainha dourada e um pouco mais alta. */
    public static void tab(DrawContext context, int x, int y, int width, int height, Text label, boolean hovered, boolean active) {
        context.drawGuiTexture(active ? TAB_ACTIVE : TAB, x, y - (active ? 2 : 0), width, height + (active ? 2 : 0));
        if (hovered && !active) context.fill(x + 2, y + 2, x + width - 2, y + height - 2, 0x205CDECE);
        context.drawCenteredTextWithShadow(net.minecraft.client.MinecraftClient.getInstance().textRenderer, label, x + width / 2, y + (height - 8) / 2, active ? 0xFFFFF4D2 : TEXT);
    }

    /** Encaixe para itens e nós de talento. */
    public static void slot(DrawContext context, int x, int y, int size) {
        context.drawGuiTexture(SLOT, x, y, size, size);
    }

    public static void card(DrawContext c, int x, int y, int width, int height, int accent) {
        c.drawGuiTexture(CARD, x, y, width, height);
        if ((accent & 0xFFFFFF) != 0x344258) c.fill(x + 2, y + 3, x + 4, y + height - 3, accent);
    }

    public static void diamond(DrawContext c, int cx, int cy, int radius, int color) {
        for (int row = -radius; row <= radius; row++) {
            int half = radius - Math.abs(row);
            c.fill(cx - half, cy + row, cx + half + 1, cy + row + 1, color);
        }
    }

    public static void wrapped(DrawContext c, TextRenderer r, Text text, int x, int y, int width, int color) {
        for (var line : r.wrapLines(text, width)) {
            c.drawText(r, line, x, y, color, false);
            y += 12;
        }
    }

    /** Linha de controle: fundo de pedra que acende com o mouse e um contorno dourado no foco do teclado. */
    public static void row(DrawContext c, int x, int y, int width, int height, boolean hovered, boolean focused) {
        c.fill(x, y, x + width, y + height, hovered ? 0x285CDECE : 0x30000000);
        c.fill(x, y + height - 1, x + width, y + height, 0x30907647);
        if (focused) focus(c, x, y, width, height);
    }

    /** Contorno de foco do teclado: um fio dourado em volta do controle. */
    public static void focus(DrawContext c, int x, int y, int width, int height) {
        c.drawBorder(x - 1, y - 1, width + 2, height + 2, 0xFFE8C46A);
    }

    /** Chave liga/desliga: trilho de pedra, pino que corre para a direita e acende em verde-água quando ligada. */
    public static void toggleSwitch(DrawContext c, int x, int y, boolean on) {
        int w = 22, h = 10;
        c.fill(x, y, x + w, y + h, 0xFF040806);
        c.fill(x + 1, y + 1, x + w - 1, y + h - 1, on ? TEAL_DARK : 0xFF1A2130);
        if (on) c.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF2A8F94, TEAL_DARK);
        int kx = on ? x + w - 10 : x + 1;
        c.fill(kx, y + 1, kx + 9, y + h - 1, on ? 0xFFE8C46A : 0xFF6B7280);
        c.fill(kx, y + 1, kx + 9, y + 2, on ? 0xFFFFF0C0 : 0xFF9AA2B0);
        c.fill(kx + 4, y + 3, kx + 5, y + h - 3, on ? 0xFF8F7440 : 0xFF3A4050);
    }

    /** Trilho de controle deslizante com a parte cheia em verde-água e um losango dourado no ponto. */
    public static void sliderTrack(DrawContext c, int x, int y, int width, float fraction, boolean hot) {
        c.fill(x, y + 3, x + width, y + 7, 0xFF040806);
        int filled = Math.round((width - 2) * clamp01(fraction));
        c.fillGradient(x + 1, y + 4, x + 1 + filled, y + 6, 0xFF8CF0E2, 0xFF2A8F94);
        int kx = x + 1 + filled;
        diamond(c, kx, y + 5, 4, hot ? 0xFFFFF0C0 : 0xFF8F7440);
        diamond(c, kx, y + 5, 3, hot ? 0xFFE8C46A : 0xFFC9A55A);
    }

    /** Caixa de texto entalhada, para campos de busca e de nome (o campo do jogo é desenhado sem o próprio fundo). */
    public static void field(DrawContext c, int x, int y, int width, int height, boolean focused) {
        c.fill(x, y, x + width, y + height, focused ? 0xFFB8964E : 0xFF5A4A2E);
        c.fill(x + 1, y + 1, x + width - 1, y + height - 1, 0xFF070B14);
        c.fill(x + 1, y + 1, x + width - 1, y + 2, 0xFF02040A);
    }

    /** Um número com {@code places} casas no idioma do jogo: vírgula em português, ponto nos outros. */
    public static String decimal(double value, int places) {
        String s = String.format(java.util.Locale.ROOT, "%." + places + "f", value);
        return comma() ? s.replace('.', ',') : s;
    }

    private static boolean comma() {
        var client = net.minecraft.client.MinecraftClient.getInstance();
        return client != null && client.options != null && client.options.language != null && client.options.language.startsWith("pt");
    }

    /** O nome de uma dimensão (o id que o servidor manda), como o rastreador de missões já fala dela. */
    public static Text dimension(String id) {
        String key = switch (id) {
            case "minecraft:the_end" -> "end";
            case "minecraft:the_nether" -> "nether";
            case "aetheria:olympus" -> "olympus";
            default -> "overworld";
        };
        return Text.translatable("ui.aetheria.quest.nav.dim." + key);
    }

    public static float clamp01(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    public static float approach(float current, float target, float speed) {
        float delta = target - current;
        if (Math.abs(delta) < 0.001F) {
            return target;
        }
        return current + delta * speed;
    }

    private UiKit() {
    }
}
