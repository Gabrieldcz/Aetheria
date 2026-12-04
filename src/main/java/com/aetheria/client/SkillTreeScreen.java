package com.aetheria.client;

import com.aetheria.client.ui.AetheriaScreen;
import com.aetheria.client.ui.UiKit;
import com.aetheria.network.UnlockNodePayload;
import com.aetheria.skills.SkillPath;
import com.aetheria.tree.SkillTree;
import com.aetheria.tree.TreeNode;
import com.aetheria.tree.TreeRules;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import java.util.List;
import java.util.Set;

@Environment(EnvType.CLIENT)
public final class SkillTreeScreen extends AetheriaScreen {
    private TreeNode selected = SkillTree.byId("iron_edge").orElseThrow();
    public SkillTreeScreen() { super("screen.aetheria.tree", 0); }

    private int cx(TreeNode n) {
        if (n.path() == SkillPath.CORE) return 200;
        int column = switch (n.path()) { case IRON -> 0; case ETHER -> 1; default -> 2; };
        List<TreeNode> siblings = SkillTree.byPath(n.path()).stream().filter(p -> p.tier() == n.tier()).toList();
        return 79 + column * 121 + (int) ((siblings.indexOf(n) - (siblings.size() - 1) / 2.0) * 48);
    }
    private int cy(TreeNode n) { return n.tier() == 0 ? 103 : 119 + n.tier() * 42; }
    private int accent(TreeNode n) {
        return switch (n.path()) {
            case IRON -> 0xFFDBAD6B; case ETHER -> 0xFF74C6F5; case VEIL -> 0xFFC294EE; case CORE -> UiKit.TEXT_GOLD;
        };
    }

    @Override
    protected void renderPage(DrawContext c, int mx, int my, float delta) {
        var data = ClientTree.get();
        Set<String> unlocked = Set.copyOf(data.unlocked());
        UiKit.text(c, textRenderer, Text.translatable("ui.aetheria.skill_points", data.skillPoints()).getString(), 20, 57, UiKit.TEXT_GOLD);
        UiKit.text(c, textRenderer, Text.translatable("ui.aetheria.level", data.level()).getString(), 313, 57, UiKit.TEXT_MUTED);
        String[] paths = {"iron", "ether", "veil"};
        int[] colors = {0xFFDBAD6B, 0xFF74C6F5, 0xFFC294EE};
        for (int col = 0; col < 3; col++) {
            int x = 22 + col * 121;
            c.fillGradient(x, 130, x + 114, 316, 0x382D3B52, 0x082D3B52);
            c.fill(x, 130, x + 114, 131, colors[col]);
            UiKit.centered(c, textRenderer, Text.translatable("ui.aetheria.path." + paths[col]).getString(), x + 57, 138, colors[col]);
        }
        for (TreeNode n : SkillTree.all()) {
            for (String id : n.prerequisites()) {
                TreeNode p = SkillTree.byId(id).orElseThrow();
                int x1 = cx(p), y1 = cy(p) + 13, x2 = cx(n), y2 = cy(n) - 13, mid = (y1 + y2) / 2;
                int color = unlocked.contains(n.id()) ? accent(n) : 0xFF39485E;
                c.fill(x1, y1, x1 + 1, mid + 1, color);
                c.fill(Math.min(x1, x2), mid, Math.max(x1, x2) + 1, mid + 1, color);
                c.fill(x2, mid, x2 + 1, y2 + 1, color);
            }
        }
        TreeNode hovered = null;
        for (TreeNode n : SkillTree.all()) {
            int x = cx(n), y = cy(n);
            var state = TreeRules.visualState(n, unlocked, data.skillPoints(), data.level());
            boolean locked = state == TreeRules.VisualState.LOCKED;
            boolean hover = UiKit.inside(mx, my, x - 15, y - 15, 31, 31);
            if (hover) hovered = n;
            if (n == selected || hover) UiKit.diamond(c, x, y, 19, 0x553B506C);
            UiKit.diamond(c, x, y, 15, locked ? 0xFF435064 : accent(n));
            UiKit.diamond(c, x, y, 13, unlocked.contains(n.id()) ? 0xFF32494E : 0xFF101B2B);
            c.drawItem(icon(n), x - 8, y - 8);
            if (locked) c.fill(x - 8, y - 8, x + 8, y + 8, 0x88070D17);
            if (unlocked.contains(n.id())) UiKit.diamond(c, x + 11, y + 11, 3, UiKit.TEXT_GREEN);
            if (n.tier() == 0) UiKit.centered(c, textRenderer, Text.translatable(n.nameKey()).getString(), x, 80, UiKit.TEXT_GOLD);
        }
        if (hovered != null) UiKit.text(c, textRenderer, Text.translatable(hovered.nameKey()).getString(), 20, 73, accent(hovered));
        drawDetails(c, selected, unlocked, mx, my);
    }

    private void drawDetails(DrawContext c, TreeNode n, Set<String> unlocked, int mx, int my) {
        var data = ClientTree.get();
        var result = TreeRules.check(n, unlocked, data.skillPoints(), data.level());
        UiKit.card(c, 398, 54, 184, 264, accent(n));
        UiKit.text(c, textRenderer, Text.translatable("ui.aetheria.inscription").getString(), 410, 67, UiKit.TEXT_MUTED);
        UiKit.diamond(c, 490, 107, 22, accent(n));
        UiKit.diamond(c, 490, 107, 20, 0xFF152234);
        c.drawItem(icon(n), 482, 99);
        UiKit.wrapped(c, textRenderer, Text.translatable(n.nameKey()), 412, 140, 158, UiKit.TEXT_GOLD);
        UiKit.wrapped(c, textRenderer, Text.translatable("tree.aetheria." + n.id() + ".description"), 412, 170, 156, UiKit.TEXT);
        UiKit.divider(c, 412, 224, 156);
        UiKit.text(c, textRenderer, Text.translatable("ui.aetheria.node_cost", n.cost(), n.requiredLevel()).getString(), 412, 234, UiKit.TEXT_MUTED);
        UiKit.wrapped(c, textRenderer, Text.translatable("ui.aetheria.tree." + result.name().toLowerCase(java.util.Locale.ROOT)), 412, 251, 156,
                result == TreeRules.Result.OK ? UiKit.TEXT_GREEN : UiKit.TEXT_MUTED);
        UiKit.button(c, 412, 283, 156, 23, Text.translatable(unlocked.contains(n.id()) ? "ui.aetheria.learned" : "ui.aetheria.learn"),
                UiKit.inside(mx, my, 412, 283, 156, 23), result == TreeRules.Result.OK);
    }

    private ItemStack icon(TreeNode n) {
        if (n.effect().grantsSkill()) return new ItemStack(switch (n.effect().skillId()) {
            case "echo_strike" -> Items.IRON_SWORD; case "stone_skin" -> Items.SHIELD;
            case "charge" -> Items.IRON_BOOTS; case "arcane_bolt" -> Items.AMETHYST_SHARD;
            case "mist_veil" -> Items.ENDER_PEARL; default -> Items.ECHO_SHARD;
        });
        return new ItemStack(switch (n.effect().kind()) {
            case MAX_HEALTH -> Items.GLISTERING_MELON_SLICE; case ATTACK_DAMAGE -> Items.IRON_AXE;
            case MOVEMENT_SPEED -> Items.FEATHER; case LUCK -> Items.ENDER_EYE; default -> Items.NETHER_STAR;
        });
    }

    @Override
    protected boolean clickPage(double x, double y, int button) {
        if (button != 0) return false;
        for (TreeNode n : SkillTree.all()) {
            if (UiKit.inside(x, y, cx(n) - 16, cy(n) - 16, 32, 32)) { selected = n; return true; }
        }
        if (UiKit.inside(x, y, 412, 283, 156, 23)) { learn(); return true; }
        return false;
    }
    private void learn() {
        var data = ClientTree.get();
        if (TreeRules.check(selected, Set.copyOf(data.unlocked()), data.skillPoints(), data.level()) == TreeRules.Result.OK)
            ClientPlayNetworking.send(new UnlockNodePayload(selected.id()));
    }
    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) { learn(); return true; }
        if (key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_LEFT) {
            List<TreeNode> nodes = nodesInDrawOrder();
            selected = nodes.get(Math.floorMod(nodes.indexOf(selected) + (key == GLFW.GLFW_KEY_RIGHT ? 1 : -1), nodes.size()));
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }
    public static List<TreeNode> nodesInDrawOrder() { return List.copyOf(SkillTree.all()); }
}
