package com.aetheria.client.journey;

import com.aetheria.client.ResourceHud;
import com.aetheria.client.ui.UiKit;
import com.aetheria.journey.DiaryItem;
import com.aetheria.network.DiaryPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.List;

/**
 * The quiet mark of a new page: the diary's own little book in the top left corner, with the sound of a page turning,
 * never a line of chat. Subtle: only for first times, cities, rumors, victories and great places, and without words.
 * Normal: for every new note, with its short name. Off: nothing at all.
 */
@Environment(EnvType.CLIENT)
public final class DiaryToast {
    private static final int IN = 6, HOLD = 70, OUT = 12;
    private static int age = -1, hold = HOLD;
    private static Text label = Text.empty();
    private static ItemStack icon;
    /** How many marks were shown since the game started (read by the automated QA). */
    private static int shown;

    public static void init() {
        HudRenderCallback.EVENT.register(DiaryToast::render);
        ClientTickEvents.END_CLIENT_TICK.register(c -> {
            if (age >= 0 && ++age > IN + hold + OUT) age = -1;
        });
    }

    /** New notes just arrived. */
    static void offer(List<DiaryPayload.Entry> fresh) {
        if (ClientDiary.hintsOff()) return;
        DiaryPayload.Entry major = null, any = null;
        for (var n : fresh) {
            if (DiaryText.major(n) && (major == null || !com.aetheria.journey.DiaryRules.kind(n.id()).equals("moment"))) major = n;
            if (any == null || !com.aetheria.journey.DiaryRules.kind(n.id()).equals("moment")) any = n;
        }
        boolean normal = ClientDiary.hintsNormal();
        if (major == null && !normal) return;
        var chosen = major != null ? major : any;
        show(normal ? DiaryText.title(chosen) : Text.empty(), HOLD, major != null);
    }

    /** The first time a world is joined: where the diary is, and its key. */
    public static void hint(Text text) {
        if (ClientDiary.hintsOff()) return;
        show(text, HOLD * 2, true);
    }

    private static void show(Text text, int duration, boolean sound) {
        label = text;
        hold = duration;
        age = age >= 0 && age <= IN + hold ? Math.min(age, IN) : 0;
        shown++;
        if (sound) MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.master(SoundEvents.ITEM_BOOK_PAGE_TURN, 1.0F, .8F));
    }

    public static int shown() {
        return shown;
    }

    public static boolean visible() {
        return age >= 0;
    }

    private static void render(DrawContext c, net.minecraft.client.render.RenderTickCounter counter) {
        var mc = MinecraftClient.getInstance();
        if (age < 0 || mc.options.hudHidden || mc.player == null) return;
        if (icon == null) icon = new ItemStack(DiaryItem.ITEM);
        float t = age + counter.getTickDelta(false);
        float alpha = t < IN ? t / IN : t > IN + hold ? 1 - (t - IN - hold) / OUT : 1;
        alpha = UiKit.clamp01(alpha);
        if (alpha <= .02F) return;
        int textW = label.getString().isEmpty() ? 0 : mc.textRenderer.getWidth(label) + 8;
        int w = 26 + textW, h = 24;
        int x = Math.round(-w * (1 - Math.min(1, t / IN)) * .4F) + 6;
        int y = ResourceHud.cornerBottom() > 0 ? ResourceHud.cornerBottom() + 6 : 6;
        c.getMatrices().push();
        c.getMatrices().translate(0, 0, 200);
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        c.setShaderColor(1, 1, 1, alpha);
        UiKit.framed(c, x, y, w, h);
        c.drawItem(icon, x + 4, y + 4);
        if (textW > 0) c.drawText(mc.textRenderer, label, x + 24, y + 8, (Math.round(alpha * 255) << 24) | 0xFFE9B0, true);
        c.setShaderColor(1, 1, 1, 1);
        c.getMatrices().pop();
    }

    private DiaryToast() {
    }
}
