package com.aetheria.client;

import com.aetheria.client.ui.AetheriaScreen;
import com.aetheria.client.ui.UiKit;
import com.aetheria.network.AllocateStatsPayload;
import com.aetheria.stats.StatMath;
import com.aetheria.stats.StatType;
import com.aetheria.util.LevelCurve;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import java.util.Arrays;
import java.util.Locale;

@Environment(EnvType.CLIENT)
public final class StatsScreen extends AetheriaScreen {
    private final int[] pending = new int[5];
    private int revision = ClientStats.revision();
    private boolean waiting;
    private int selected;
    private static final int[] COLORS = {0xFFDE9C75, 0xFFEA8192, 0xFF88D2B0, 0xFF85B9F5, 0xFFD4B5F5};
    public StatsScreen() { super("screen.aetheria.stats", 1); }

    private int value(int i) {
        var p = ClientStats.get();
        return switch (i) { case 0 -> p.strength(); case 1 -> p.vitality(); case 2 -> p.dexterity(); case 3 -> p.arcane(); default -> p.luck(); };
    }
    private int total() { return Arrays.stream(pending).sum(); }
    private void refresh() {
        if (revision != ClientStats.revision()) {
            Arrays.fill(pending, 0);
            waiting = false;
            revision = ClientStats.revision();
        }
    }

    @Override
    protected void renderPage(DrawContext c, int mx, int my, float delta) {
        refresh();
        var p = ClientStats.get();
        UiKit.card(c, 18, 55, 178, 263, UiKit.TEXT_GOLD);
        UiKit.centered(c, textRenderer, Text.translatable("ui.aetheria.character").getString(), 107, 68, UiKit.TEXT_MUTED);
        UiKit.diamond(c, 107, 114, 30, 0xFF554A37);
        UiKit.diamond(c, 107, 114, 28, 0xFF101E31);
        var m = c.getMatrices();
        m.push(); m.translate(91, 98, 0); m.scale(2, 2, 1);
        c.drawItem(new ItemStack(Items.NETHER_STAR), 0, 0); m.pop();
        String name = client != null && client.player != null ? client.player.getName().getString() : "Aetheria";
        UiKit.centered(c, textRenderer, textRenderer.trimToWidth(name, 150), 107, 152, UiKit.TEXT);
        UiKit.centered(c, textRenderer, Text.translatable("ui.aetheria.level", p.level()).getString(), 107, 169, UiKit.TEXT_GOLD);
        int base = LevelCurve.totalXpForLevel(p.level()), next = LevelCurve.xpToNextLevel(p.level());
        float xp = next == 0 ? 1 : Math.clamp((p.xp() - base) / (float) next, 0, 1);
        UiKit.bar(c, 34, 192, 146, 5, xp, UiKit.TEXT_GOLD, 0xFF8C6336);
        UiKit.centered(c, textRenderer, next == 0 ? Text.translatable("ui.aetheria.max_level").getString() : (p.xp() - base) + " / " + next + " XP", 107, 204, UiKit.TEXT_MUTED);
        UiKit.divider(c, 34, 226, 146);
        UiKit.centered(c, textRenderer, Text.translatable("ui.aetheria.free_points").getString(), 107, 242, UiKit.TEXT_MUTED);
        UiKit.centered(c, textRenderer, String.valueOf(Math.max(0, p.points() - total())), 107, 259, UiKit.TEXT_GOLD);
        var vocation=com.aetheria.character.CharacterCatalog.vocation(ClientCharacter.get().vocation());var ancestry=com.aetheria.character.CharacterCatalog.lineage(ClientCharacter.get().lineage());
        UiKit.wrapped(c,textRenderer,vocation==null?Text.translatable("ui.aetheria.stats_hint"):Text.literal(vocation.name()+" · "+ancestry.name()),32,283,150,UiKit.TEXT_MUTED);

        for (int i = 0; i < 5; i++) {
            int y = 55 + i * 44;
            UiKit.card(c, 208, y, 374, 39, COLORS[i]);
            boolean hover = UiKit.inside(mx, my, 208, y, 374, 39);
            if (selected == i || hover) c.drawBorder(208, y, 374, 39, 0xFF64758B);
            c.drawItem(new ItemStack(switch (i) {
                case 0 -> Items.IRON_SWORD; case 1 -> Items.APPLE; case 2 -> Items.FEATHER;
                case 3 -> Items.AMETHYST_SHARD; default -> Items.ENDER_EYE;
            }), 220, y + 10);
            UiKit.text(c, textRenderer, Text.translatable(StatType.values()[i].translationKey()).getString(), 245, y + 7, COLORS[i]);
            UiKit.text(c, textRenderer, bonus(i, value(i) + pending[i]), 245, y + 23, UiKit.TEXT_MUTED);
            String label = String.valueOf(value(i)) + (pending[i] > 0 ? " +" + pending[i] : "");
            UiKit.centered(c, textRenderer, label, 476, y + 10, pending[i] > 0 ? UiKit.TEXT_GREEN : UiKit.TEXT);
            UiKit.text(c, textRenderer, "/ " + StatMath.MAX, 463, y + 24, UiKit.TEXT_MUTED);
            UiKit.button(c, 510, y + 9, 25, 22, Text.literal("−"), UiKit.inside(mx, my, 510, y + 9, 25, 22), !waiting && pending[i] > 0);
            UiKit.button(c, 544, y + 9, 25, 22, Text.literal("+"), UiKit.inside(mx, my, 544, y + 9, 25, 22), canAdd(i));
        }
        UiKit.text(c, textRenderer, Text.translatable("ui.aetheria.preview").getString(), 210, 282, UiKit.TEXT_MUTED);
        UiKit.button(c, 208, 298, 124, 20, Text.translatable("ui.aetheria.cancel"), UiKit.inside(mx, my, 208, 298, 124, 20), !waiting && total() > 0);
        UiKit.button(c, 344, 298, 238, 20, Text.translatable(waiting ? "ui.aetheria.waiting" : "ui.aetheria.confirm", total()), UiKit.inside(mx, my, 344, 298, 238, 20), !waiting && total() > 0);
    }

    private String bonus(int i, int value) {
        double amount = switch (i) {
            case 0 -> StatMath.bonusAttackDamage(value); case 1 -> StatMath.bonusHealth(value);
            case 2 -> StatMath.bonusMovementSpeed(value) * 1000; case 3 -> {var v=com.aetheria.character.CharacterCatalog.vocation(ClientCharacter.get().vocation());var l=com.aetheria.character.CharacterCatalog.lineage(ClientCharacter.get().lineage());yield v==null?StatMath.maxMana(value):com.aetheria.character.CharacterRules.mana(v,l,value,0);}
            default -> StatMath.bonusLuck(value);
        };
        return Text.translatable("ui.aetheria.bonus." + StatType.values()[i].id(), String.format(Locale.ROOT, "%.1f", amount)).getString();
    }
    private boolean canAdd(int i) { return !waiting && total() < ClientStats.get().points() && value(i) + pending[i] < StatMath.MAX; }
    private void confirm() {
        refresh();
        if (!waiting && total() > 0) {
            waiting = true;
            ClientPlayNetworking.send(new AllocateStatsPayload(pending[0], pending[1], pending[2], pending[3], pending[4]));
        }
    }
    @Override
    protected boolean clickPage(double x, double y, int button) {
        refresh();
        if (button != 0 || waiting) return false;
        for (int i = 0; i < 5; i++) {
            int row = 55 + i * 44;
            if (UiKit.inside(x, y, 208, row, 374, 39)) {
                selected = i;
                if (UiKit.inside(x, y, 510, row + 9, 25, 22) && pending[i] > 0) pending[i]--;
                if (UiKit.inside(x, y, 544, row + 9, 25, 22) && canAdd(i)) pending[i]++;
                return true;
            }
        }
        if (UiKit.inside(x, y, 208, 298, 124, 20)) { Arrays.fill(pending, 0); return true; }
        if (UiKit.inside(x, y, 344, 298, 238, 20)) { confirm(); return true; }
        return false;
    }
    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        refresh();
        if (key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_UP) {
            selected = Math.floorMod(selected + (key == GLFW.GLFW_KEY_DOWN ? 1 : -1), 5); return true;
        }
        if (key == GLFW.GLFW_KEY_RIGHT) { if (canAdd(selected)) pending[selected]++; return true; }
        if (key == GLFW.GLFW_KEY_LEFT) { if (!waiting && pending[selected] > 0) pending[selected]--; return true; }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) { confirm(); return true; }
        return super.keyPressed(key, scan, modifiers);
    }
}
