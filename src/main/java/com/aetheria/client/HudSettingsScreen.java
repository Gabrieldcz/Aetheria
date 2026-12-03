package com.aetheria.client;

import com.aetheria.client.config.ClientPreferences;
import com.aetheria.client.hud.HudLayout;
import com.aetheria.client.ui.Controls;
import com.aetheria.client.ui.UiKit;
import net.fabricmc.api.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/**
 * The HUD menu. The preview is the HUD itself: the menu stands in the room the chosen layout leaves free (between the
 * corner group of Cantos and the crest or row over the hotbar), over the world without the blur, so every change
 * shows at once on the real HUD below. On a window too small for both, the menu takes the screen as any other.
 *
 * <p>Three columns of six: how the HUD looks, what a fight shows, and the world and the help the game gives. The
 * controls are the game's widgets drawn in the mod's look (client/ui/Controls), so the keyboard and narration work.</p>
 */
@Environment(EnvType.CLIENT)
public final class HudSettingsScreen extends Screen {
    private static final int GAP = 6, ROWS = 6, PANEL_H = 214;
    private int px, py, pw;
    private boolean preview;
    /** The HUD plan the menu was laid out for: when the layout or the scale changes, the menu moves out of its way. */
    private String laidOutFor = "";

    public HudSettingsScreen() { super(Text.translatable("screen.aetheria.hud_settings")); }

    private String planKey() {
        var prefs = ClientPreferences.get();
        return prefs.hudLayout + "|" + prefs.hudScale + "|" + width + "x" + height + "|" + experienceBar();
    }

    private boolean experienceBar() { return client != null && client.interactionManager != null && client.interactionManager.hasExperienceBar(); }

    @Override
    protected void init() {
        var prefs = ClientPreferences.get();
        var plan = HudLayout.plan(HudLayout.preset(prefs.hudLayout), width, height, prefs.hudScale, experienceBar());
        int top = Math.round(plan.cornerBottom()) + 4, bottom = Math.round(plan.stackTop()) - 4;
        pw = Math.min(width - 12, 600);
        px = (width - pw) / 2;
        preview = prefs.enabled && bottom - top >= PANEL_H;
        py = preview ? top + Math.max(0, (bottom - top - PANEL_H) / 3) : Math.max(4, (height - PANEL_H) / 2);
        laidOutFor = planKey();

        int col = (pw - 36 - 2 * GAP) / 3, row = Controls.ROW + 2, y0 = py + 66;
        int[] x = {px + 18, px + 18 + col + GAP, px + 18 + 2 * (col + GAP)};
        var p = ClientPreferences.get();
        // ---- how the HUD looks
        add(new Controls.Toggle(x[0], y0, col, Text.translatable("options.aetheria.hud"), () -> p.enabled, v -> p.enabled = v));
        add(new Controls.Cycle(x[0], y0 + row, col, Text.translatable("options.aetheria.layout"),
                () -> Text.translatable("options.aetheria.layout." + p.hudLayout),
                () -> p.hudLayout = HudLayout.NAMES[(HudLayout.preset(p.hudLayout) + 1) % HudLayout.PRESETS]));
        add(new Controls.Slider(x[0], y0 + row * 2, col, Text.translatable("options.aetheria.scale"), .65, 1.25, () -> p.hudScale, v -> p.hudScale = v.floatValue()));
        add(new Controls.Slider(x[0], y0 + row * 3, col, Text.translatable("options.aetheria.opacity"), .4, 1, () -> p.opacity, v -> p.opacity = v.floatValue()));
        add(new Controls.Toggle(x[0], y0 + row * 4, col, Text.translatable("options.aetheria.numbers"), () -> p.numbers, v -> p.numbers = v));
        add(new Controls.Toggle(x[0], y0 + row * 5, col, Text.translatable("options.aetheria.reduced_motion"), () -> p.reducedMotion, v -> p.reducedMotion = v));
        // ---- what a fight shows
        add(new Controls.Toggle(x[1], y0, col, Text.translatable("options.aetheria.skill_bar"), () -> p.skillBar, v -> p.skillBar = v));
        add(new Controls.Toggle(x[1], y0 + row, col, Text.translatable("options.aetheria.damage_numbers"), () -> p.damageNumbers, v -> p.damageNumbers = v));
        add(new Controls.Toggle(x[1], y0 + row * 2, col, Text.translatable("options.aetheria.camera_shake"), () -> p.cameraShake, v -> p.cameraShake = v));
        add(new Controls.Toggle(x[1], y0 + row * 3, col, Text.translatable("options.aetheria.hit_stop"), () -> p.hitStop, v -> p.hitStop = v));
        add(new Controls.Toggle(x[1], y0 + row * 4, col, Text.translatable("options.aetheria.aim_assist"), () -> p.aimAssist, v -> p.aimAssist = v));
        add(new Controls.Toggle(x[1], y0 + row * 5, col, Text.translatable("options.aetheria.lock_on_flick"), () -> p.lockOnFlick, v -> p.lockOnFlick = v));
        // ---- the world and the help the game gives
        add(new Controls.Toggle(x[2], y0, col, Text.translatable("options.aetheria.vignette"), () -> p.lowHealthVignette, v -> p.lowHealthVignette = v));
        add(new Controls.Toggle(x[2], y0 + row, col, Text.translatable("options.aetheria.quest_tracker"), () -> p.questTracker, v -> p.questTracker = v));
        add(new Controls.Toggle(x[2], y0 + row * 2, col, Text.translatable("options.aetheria.party_hud"), () -> p.partyHud, v -> p.partyHud = v));
        add(new Controls.Toggle(x[2], y0 + row * 3, col, Text.translatable("options.aetheria.dragon_hud"), () -> p.dragonHud, v -> p.dragonHud = v));
        add(new Controls.Slider(x[2], y0 + row * 4, col, Text.translatable("options.aetheria.ambience"), 0, 1, () -> p.ambience, v -> p.ambience = v.floatValue()));
        // how much the game helps (the Traveler's Diary: marks in the corner, directions in rumors, quest hints)
        add(new Controls.Cycle(x[2], y0 + row * 5, col, Text.translatable("options.aetheria.hints"),
                () -> Text.translatable("options.aetheria.hints." + ClientPreferences.get().hints),
                com.aetheria.client.journey.TravelerDiaryScreen::cycleHints));
        // ---- last row: the controls (a page of the diary), the defaults, done
        int bw = Math.min(118, (pw - 60) / 3), by = py + PANEL_H - 32, bx = px + pw / 2 - (bw * 3 + 2 * GAP) / 2;
        add(new Controls.Button(bx, by, bw, 18, Text.translatable("ui.aetheria.diary.section.controls"), b -> {
            ClientPreferences.save();
            client.setScreen(new com.aetheria.client.journey.TravelerDiaryScreen(com.aetheria.journey.DiaryRules.Section.CONTROLS));
        }));
        add(new Controls.Button(bx + bw + GAP, by, bw, 18, Text.translatable("options.aetheria.defaults"), b -> {
            ClientPreferences.defaults();
            clearAndInit();
        }));
        add(new Controls.Button(bx + 2 * (bw + GAP), by, bw, 18, Text.translatable("gui.done"), b -> close()));
    }

    private void add(net.minecraft.client.gui.widget.ClickableWidget widget) { addDrawableChild(widget); }

    /** A new layout, a new scale or "HUD off" moves the HUD: lay the menu out again, keeping the control in focus. */
    @Override
    public void tick() {
        if (laidOutFor.equals(planKey()) || isDragging()) return;
        int focused = children().indexOf(getFocused());
        clearAndInit();
        if (focused >= 0 && focused < children().size()) {
            Element e = children().get(focused);
            setFocused(e);
            e.setFocused(true);
        }
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        if (preview) c.fillGradient(0, 0, width, py + PANEL_H + 10, 0xA0040911, 0x10040911);
        else renderBackground(c, mouseX, mouseY, delta);
        UiKit.panel(c, px, py, pw, PANEL_H);
        UiKit.banner(c, textRenderer, title, width / 2, py + 8, 0xFFFFE9B0);
        UiKit.centered(c, textRenderer, Text.translatable(preview ? "ui.aetheria.hud_settings.preview" : "ui.aetheria.hud_settings.no_preview").getString(), width / 2, py + 33, UiKit.TEXT_MUTED);
        int col = (pw - 36 - 2 * GAP) / 3;
        String[] sections = {"options.aetheria.section.look", "options.aetheria.section.fight", "options.aetheria.section.world"};
        for (int i = 0; i < 3; i++) {
            int x = px + 18 + i * (col + GAP);
            UiKit.text(c, textRenderer, Text.translatable(sections[i]).getString(), x + 2, py + 54, UiKit.TEXT_GOLD);
            c.fill(x, py + 63, x + col, py + 64, 0x60907647);
        }
        for (var child : children()) if (child instanceof net.minecraft.client.gui.Drawable d) d.render(c, mouseX, mouseY, delta);
    }

    @Override public void close() { ClientPreferences.save(); super.close(); }
    @Override public boolean shouldPause() { return false; }
}
