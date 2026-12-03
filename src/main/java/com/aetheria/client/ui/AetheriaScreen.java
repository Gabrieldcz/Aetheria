package com.aetheria.client.ui;

import com.aetheria.client.QuestScreen;
import com.aetheria.client.SkillTreeScreen;
import com.aetheria.client.StatsScreen;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Canvas responsivo compartilhado. A renderização e o teste de clique usam a mesma transformação. */
@Environment(EnvType.CLIENT)
public abstract class AetheriaScreen extends Screen {
    protected static final int W = 600, H = 350;
    private float scale;
    private int originX, originY;
    private final int tab;

    protected AetheriaScreen(String title, int tab) {
        super(Text.translatable(title));
        this.tab = tab;
    }

    @Override
    protected void init() {
        scale = Math.min(1.5F, Math.min((width - 12F) / W, (height - 12F) / H));
        originX = Math.round((width - W * scale) / 2);
        originY = Math.round((height - H * scale) / 2);
    }

    @Override
    public final void render(DrawContext c, int mouseX, int mouseY, float delta) {
        renderBackground(c, mouseX, mouseY, delta);
        c.fillGradient(0, 0, width, height, 0x90040911, 0xB0020407);
        var matrix = c.getMatrices();
        matrix.push();
        matrix.translate(originX, originY, 0);
        matrix.scale(scale, scale, 1);
        UiKit.panel(c, 0, 0, W, H);
        UiKit.banner(c, textRenderer, title, 140, 12, 0xFFFFE9B0);
        UiKit.centered(c, textRenderer, "✦ " + Text.translatable("category.aetheria").getString() + " ✦", 140, 36, 0xB0C9B98C);
        int mx = Math.round((mouseX - originX) / scale);
        int my = Math.round((mouseY - originY) / scale);
        for (int i = 0; i < TABS.length; i++) {
            int x = tabX(i);
            boolean hover = UiKit.inside(mx, my, x, 13, TAB_W, 23);
            UiKit.tab(c, x, 13, TAB_W, 23, Text.translatable(TABS[i]), hover, tab == i);
        }
        renderPage(c, mx, my, delta);
        UiKit.divider(c, 30, 326, W - 60);
        UiKit.text(c, textRenderer, footerText().getString(), 34, 333, UiKit.TEXT_MUTED);
        matrix.pop();
    }

    /** Skills, stats, quests, bestiary and the Traveler's Diary, along the top right of the canvas. */
    private static final String[] TABS = {"ui.aetheria.skills", "ui.aetheria.stats", "ui.aetheria.quests", "ui.aetheria.bestiary", "ui.aetheria.diary"};
    private static final int TAB_W = 62;
    private static int tabX(int i){return 258 + i * 66;}

    protected double uiX(double x){return (x-originX)/scale;}
    protected double uiY(double y){return (y-originY)/scale;}
    protected float uiScale(){return scale;}

    protected abstract void renderPage(DrawContext c, int mouseX, int mouseY, float delta);
    protected Text footerText(){return Text.translatable(tab == 1 ? "ui.aetheria.footer_stats" : "ui.aetheria.footer");}
    protected abstract boolean clickPage(double x, double y, int button);

    @Override
    public final boolean mouseClicked(double x, double y, int button) {
        double mx = (x - originX) / scale, my = (y - originY) / scale;
        if (button == 0 && my >= 13 && my < 37) {
            for (int i = 0; i < TABS.length; i++) {
                if (UiKit.inside(mx, my, tabX(i), 13, TAB_W, 23)) {
                    openTab(i);
                    return true;
                }
            }
        }
        return clickPage(mx, my, button) || super.mouseClicked(x, y, button);
    }

    private void openTab(int target) {
        if (client == null || target == tab) return;
        client.setScreen(switch (target) {
            case 0 -> new com.aetheria.client.ClassTreeScreen();
            case 1 -> new StatsScreen();
            case 3 -> new com.aetheria.client.BestiaryScreen();
            case 4 -> new com.aetheria.client.journey.TravelerDiaryScreen();
            default -> new QuestScreen();
        });
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_TAB) {
            openTab((tab + (hasShiftDown() ? TABS.length - 1 : 1)) % TABS.length);
            return true;
        }
        if ((tab == 0 && key == GLFW.GLFW_KEY_K) || (tab == 1 && key == GLFW.GLFW_KEY_O)
                || (tab == 2 && key == GLFW.GLFW_KEY_J) || (tab==3 && key==GLFW.GLFW_KEY_B)
                || (tab == 4 && com.aetheria.client.KeyGuideClient.closes(key, scan))) {
            close();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean shouldPause() { return false; }
}
