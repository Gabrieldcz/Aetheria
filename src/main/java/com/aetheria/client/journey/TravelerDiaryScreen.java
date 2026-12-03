package com.aetheria.client.journey;

import com.aetheria.client.ClientFieldNotes;
import com.aetheria.client.config.ClientPreferences;
import com.aetheria.client.ui.AetheriaScreen;
import com.aetheria.client.ui.UiKit;
import com.aetheria.journey.DiaryRules;
import com.aetheria.journey.DiaryRules.Section;
import com.aetheria.network.DiaryPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The Traveler's Diary: an open book in the mod's screen (the fifth tab, the Y key and the book item all open it). Ten
 * ribbons on the left choose the section; each section flows over as many pages as it needs, two at a time. The diary
 * writes itself (com.aetheria.journey.TravelerDiary); this only reads it, in the first person, and never gives orders.
 */
@Environment(EnvType.CLIENT)
public final class TravelerDiaryScreen extends AetheriaScreen {
    public static final int TAB = 4;
    static final Identifier BOOK = Identifier.of("aetheria", "textures/gui/diary/book.png");
    static final Identifier PARTS = Identifier.of("aetheria", "textures/gui/diary/parts.png");
    /** The book in the 600 x 350 canvas, and the text area of its two pages. */
    static final int BX = 128, BY = 48, BW = 456, BH = 272;
    static final int PAGE_W = 184, LEFT_X = BX + 28, RIGHT_X = BX + 244, TOP = BY + 20, BOTTOM = BY + BH - 28;
    static final int INK = 0xFF3B2A1A, INK_SOFT = 0xFF7A6046, INK_RED = 0xFF7C2E20, INK_GREEN = 0xFF2F5E36;
    /** Ribbons of the sections, down the left of the book. */
    static final int RX = 14, RY = 52, RW = 108, RH = 26;

    private static Section remembered = Section.COVER;
    private Section section;
    private int spread;
    private List<List<Line>> pages = List.of();
    private long builtFor = -1;
    private Section builtSection;
    private String builtHints;

    /** One drawn line of a page: text (or a key cap and its action), its colour, and its indent. */
    record Line(OrderedText text, int color, int indent, String cap, boolean heading, boolean gap) {
    }

    public TravelerDiaryScreen() {
        this(remembered);
    }

    public TravelerDiaryScreen(Section section) {
        super("screen.aetheria.diary", TAB);
        this.section = section;
    }

    public Section section() {
        return section;
    }

    /** QA and the key guide button: go straight to a section. */
    public void show(Section next) {
        section = next;
        remembered = next;
        spread = 0;
        builtFor = -1;
    }

    public int spreads() {
        rebuild();
        return Math.max(1, (pages.size() + 1) / 2);
    }

    public int spread() {
        return spread;
    }

    public void turn(int by) {
        int next = Math.clamp(spread + by, 0, spreads() - 1);
        if (next != spread) {
            spread = next;
            page();
        }
    }

    @Override
    protected Text footerText() {
        return Text.translatable("ui.aetheria.diary.footer", com.aetheria.client.KeyGuideClient.keyName());
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void renderPage(DrawContext c, int mx, int my, float delta) {
        rebuild();
        // ribbons
        for (Section s : Section.values()) {
            int i = s.ordinal(), y = RY + i * RH;
            boolean on = s == section, over = UiKit.inside(mx, my, RX, y, RW, RH - 2);
            c.fillGradient(RX + (on ? 0 : 6), y, RX + RW, y + RH - 3, on ? 0xFF7E2A24 : over ? 0xFF5A2620 : 0xFF3E1C18, on ? 0xFF5C1C18 : 0xFF2A1210);
            c.fill(RX + (on ? 0 : 6), y + RH - 3, RX + RW, y + RH - 2, 0xFF1A0A08);
            c.fill(RX + (on ? 0 : 6), y, RX + (on ? 2 : 8), y + RH - 3, 0xFFC49646);
            drawMark(c, i, true, RX + (on ? 6 : 12), y + 3, 18);
            UiKit.text(c, textRenderer, Text.translatable("ui.aetheria.diary.section." + s.name().toLowerCase(Locale.ROOT)).getString(), RX + (on ? 28 : 34), y + 8, on ? 0xFFFFF4D2 : 0xFFD8C8A8);
        }
        c.drawTexture(BOOK, BX, BY, BW, BH, 0, 0, 1368, 816, 1368, 816);
        if (section == Section.ATLAS) {
            Atlas.draw(c, textRenderer, mx, my);
            return;
        }
        int first = spread * 2;
        for (int side = 0; side < 2; side++) {
            int index = first + side;
            if (index >= pages.size()) break;
            drawLines(c, pages.get(index), side == 0 ? LEFT_X : RIGHT_X);
            String number = Integer.toString(index + 1);
            UiKit.centered(c, textRenderer, number, (side == 0 ? LEFT_X : RIGHT_X) + PAGE_W / 2, BOTTOM + 10, INK_SOFT);
        }
        if (section == Section.COVER && spread == 0) cover(c, mx, my);
        if (section == Section.CREATURES && spread == 0) bestiaryButton(c, mx, my);
        // corners to turn the page
        if (spread > 0) corner(c, false, mx, my);
        if (spread < spreads() - 1) corner(c, true, mx, my);
    }

    private void drawLines(DrawContext c, List<Line> lines, int x) {
        int y = TOP;
        for (Line line : lines) {
            if (line.gap()) { y += 5; continue; }
            if (line.cap() != null) {
                int capW = Math.min(52, Math.max(18, textRenderer.getWidth(line.cap()) + 8));
                c.fill(x, y - 1, x + capW, y + 9, 0x30402A10);
                c.drawBorder(x, y - 1, capW, 11, 0xFF8A6A40);
                c.drawText(textRenderer, textRenderer.trimToWidth(line.cap(), capW - 4), x + (capW - Math.min(capW - 4, textRenderer.getWidth(line.cap()))) / 2, y + 1, INK_RED, false);
                c.drawText(textRenderer, line.text(), x + capW + 5, y + 1, line.color(), false);
                y += 12;
                continue;
            }
            c.drawText(textRenderer, line.text(), x + line.indent(), y, line.color(), false);
            y += line.heading() ? 12 : 10;
        }
    }

    /** One of the ten marks of the sections (gold on the ribbons, ink on the pages). */
    static void drawMark(DrawContext c, int index, boolean gold, int x, int y, int size) {
        c.drawTexture(PARTS, x, y, size, size, (index % 8) * 32, (index / 8) * 32 + (gold ? 0 : 64), 32, 32, 256, 256);
    }

    private void corner(DrawContext c, boolean right, int mx, int my) {
        int x = right ? BX + BW - 34 : BX + 18, y = BY + BH - 34;
        boolean over = UiKit.inside(mx, my, x - 4, y - 4, 24, 24);
        c.drawTexture(PARTS, x, y, 16, 16, right ? 64 : 80, 128, 16, 16, 256, 256);
        UiKit.text(c, textRenderer, right ? "›" : "‹", x + (right ? 4 : 8), y + 6, over ? INK_RED : INK_SOFT);
    }

    private void cover(DrawContext c, int mx, int my) {
        // the hint level, changed here as well as in the HUD menu (H)
        Text label = Text.translatable("options.aetheria.hints").append(": ").append(Text.translatable("options.aetheria.hints." + ClientDiary.hints()));
        int w = textRenderer.getWidth(label) + 16, x = RIGHT_X + PAGE_W - w, y = BOTTOM - 16;
        boolean over = UiKit.inside(mx, my, x, y, w, 14);
        c.fill(x, y, x + w, y + 14, over ? 0x40A0502A : 0x20402A10);
        c.drawBorder(x, y, w, 14, over ? INK_RED : 0xFF8A6A40);
        c.drawText(textRenderer, label, x + 8, y + 3, over ? INK_RED : INK, false);
        // the rose under the title
        c.drawTexture(PARTS, LEFT_X + PAGE_W / 2 - 16, BOTTOM - 44, 32, 32, 32, 128, 32, 32, 256, 256);
    }

    private int[] hintButton() {
        Text label = Text.translatable("options.aetheria.hints").append(": ").append(Text.translatable("options.aetheria.hints." + ClientDiary.hints()));
        int w = textRenderer.getWidth(label) + 16;
        return new int[]{RIGHT_X + PAGE_W - w, BOTTOM - 16, w, 14};
    }

    private void bestiaryButton(DrawContext c, int mx, int my) {
        Text label = Text.translatable("ui.aetheria.diary.open_bestiary");
        int w = textRenderer.getWidth(label) + 16, x = LEFT_X + PAGE_W - w, y = BOTTOM - 16;
        boolean over = UiKit.inside(mx, my, x, y, w, 14);
        c.fill(x, y, x + w, y + 14, over ? 0x40A0502A : 0x20402A10);
        c.drawBorder(x, y, w, 14, over ? INK_RED : 0xFF8A6A40);
        c.drawText(textRenderer, label, x + 8, y + 3, over ? INK_RED : INK, false);
    }

    private int[] bestiaryBox() {
        int w = textRenderer.getWidth(Text.translatable("ui.aetheria.diary.open_bestiary")) + 16;
        return new int[]{LEFT_X + PAGE_W - w, BOTTOM - 16, w, 14};
    }

    // ------------------------------------------------------------------ the pages of a section

    private void rebuild() {
        if (builtFor == ClientDiary.revision() + ClientFieldNotes.revision() * 31 && builtSection == section && ClientDiary.hints().equals(builtHints)) return;
        builtFor = ClientDiary.revision() + ClientFieldNotes.revision() * 31;
        builtSection = section;
        builtHints = ClientDiary.hints();
        var flow = new Flow();
        switch (section) {
            case COVER -> coverPages(flow);
            case DAYS -> days(flow);
            case PLACES -> places(flow);
            case ATLAS -> flow.heading(Text.translatable("ui.aetheria.diary.section.atlas"));
            case CREATURES -> creatures(flow);
            case ELEMENTS -> elements(flow);
            case CRAFTS -> simple(flow, Section.CRAFTS, "crafts");
            case PEOPLE -> simple(flow, Section.PEOPLE, "people");
            case RUMORS -> rumors(flow);
            case CONTROLS -> controls(flow);
        }
        pages = flow.pages;
        spread = Math.clamp(spread, 0, Math.max(0, (pages.size() + 1) / 2 - 1));
    }

    /** Fills pages from top to bottom, starting a new one when a paragraph would not fit. */
    private final class Flow {
        final List<List<Line>> pages = new ArrayList<>();
        List<Line> page = new ArrayList<>();
        int used;
        final int room = BOTTOM - TOP - 4;

        Flow() {
            pages.add(page);
        }

        void newPage() {
            page = new ArrayList<>();
            pages.add(page);
            used = 0;
        }

        /** Room left on this page (the cover and the first creature page keep a button at the bottom). */
        int room() {
            boolean button = (section == Section.COVER || section == Section.CREATURES) && pages.size() <= 2;
            return room - (button ? 20 : 0);
        }

        void heading(Text text) {
            if (used + 26 > room()) newPage();
            for (var l : textRenderer.wrapLines(text.copy().styled(s -> s.withBold(true)), PAGE_W)) { page.add(new Line(l, INK_RED, 0, null, true, false)); used += 12; }
            page.add(new Line(null, 0, 0, null, false, true));
            used += 5;
        }

        /** A small heading: never alone at the foot of a page, it goes over with (at least) its first two-line entry. */
        void sub(Text text) {
            if (used + 10 + 25 > room()) newPage();
            for (var l : textRenderer.wrapLines(text, PAGE_W)) { page.add(new Line(l, INK_SOFT, 0, null, false, false)); used += 10; }
        }

        void paragraph(Text text, int color) {
            var wrapped = textRenderer.wrapLines(text, PAGE_W - 6);
            int height = wrapped.size() * 10 + 5;
            if (used + height > room() && used > 0) newPage();
            for (var l : wrapped) {
                if (used + 10 > room()) newPage();
                page.add(new Line(l, color, 6, null, false, false));
                used += 10;
            }
            page.add(new Line(null, 0, 0, null, false, true));
            used += 5;
        }

        /** A key on its cap and what it does; a long name goes on to the next lines, under itself. */
        void key(String cap, Text name) {
            int capW = Math.min(52, Math.max(18, textRenderer.getWidth(cap) + 8));
            var lines = textRenderer.wrapLines(name, PAGE_W - capW - 5);
            if (lines.isEmpty()) lines = List.of(OrderedText.EMPTY);
            if (used + 12 + (lines.size() - 1) * 10 > room()) newPage();
            page.add(new Line(lines.getFirst(), INK, 0, cap, false, false));
            used += 12;
            for (int i = 1; i < lines.size(); i++) {
                page.add(new Line(lines.get(i), INK, capW + 5, null, false, false));
                used += 10;
            }
        }

        OrderedText trim(Text t, int width) {
            var lines = textRenderer.wrapLines(t, width);
            return lines.isEmpty() ? OrderedText.EMPTY : lines.getFirst();
        }

        void gap() {
            page.add(new Line(null, 0, 0, null, false, true));
            used += 5;
        }

        /** The right page starts a new spread's second half: used to put the cover's summary on the right. */
        void toRightPage() {
            if (pages.size() % 2 == 1) newPage();
        }
    }

    private void coverPages(Flow f) {
        var mc = MinecraftClient.getInstance();
        String name = mc.player == null ? "" : mc.player.getName().getString();
        long day = mc.world == null ? 1 : DiaryRules.day(mc.world.getTimeOfDay());
        f.heading(Text.translatable("ui.aetheria.diary.title"));
        f.sub(Text.translatable("ui.aetheria.diary.owner", name));
        f.gap();
        f.paragraph(Text.translatable("ui.aetheria.diary.today", day), INK);
        f.paragraph(Text.translatable("ui.aetheria.diary.epigraph"), INK_SOFT);
        f.toRightPage();
        f.heading(Text.translatable("ui.aetheria.diary.so_far"));
        int places = ClientDiary.count(DiaryRules.CITY) + ClientDiary.count(DiaryRules.PLACE), biomes = ClientDiary.count(DiaryRules.BIOME);
        int rumors = ClientDiary.count(DiaryRules.RUMOR), rumorsTrue = 0;
        for (var n : ClientDiary.of(Section.RUMORS)) if (DiaryText.rumorTrue(n)) rumorsTrue++;
        f.paragraph(Text.translatable("ui.aetheria.diary.count.places", places, biomes), INK);
        f.paragraph(Text.translatable("ui.aetheria.diary.count.creatures", ClientDiary.count(DiaryRules.CREATURE), ClientDiary.count(DiaryRules.BEAT)), INK);
        f.paragraph(Text.translatable("ui.aetheria.diary.count.people", ClientDiary.count(DiaryRules.PERSON)), INK);
        f.paragraph(Text.translatable("ui.aetheria.diary.count.rumors", rumors, rumorsTrue), INK);
        f.paragraph(Text.translatable("ui.aetheria.diary.count.reactions", ClientDiary.count(DiaryRules.REACTION)), INK);
        var notes = ClientDiary.notes();
        if (!notes.isEmpty()) {
            f.sub(Text.translatable("ui.aetheria.diary.latest"));
            for (int i = notes.size() - 1, shown = 0; i >= 0 && shown < 3; i--, shown++)
                f.paragraph(Text.literal("· ").append(DiaryText.title(notes.get(i))), INK);
        }
    }

    private void days(Flow f) {
        f.heading(Text.translatable("ui.aetheria.diary.section.days"));
        var notes = ClientDiary.notes();
        if (notes.isEmpty()) { f.paragraph(Text.translatable("ui.aetheria.diary.empty.days"), INK_SOFT); return; }
        long day = -1;
        for (var n : notes) {
            if (n.day() != day) {
                day = n.day();
                f.sub(Text.translatable("ui.aetheria.diary.day", day).styled(s -> s.withItalic(true)));
            }
            f.paragraph(DiaryText.line(n), DiaryRules.kind(n.id()).equals(DiaryRules.MOMENT) ? INK_RED : INK);
        }
    }

    private void places(Flow f) {
        f.heading(Text.translatable("ui.aetheria.diary.section.places"));
        var notes = ClientDiary.of(Section.PLACES);
        if (notes.isEmpty()) { f.paragraph(Text.translatable("ui.aetheria.diary.empty.places"), INK_SOFT); return; }
        for (String kind : List.of(DiaryRules.CITY, DiaryRules.PLACE, DiaryRules.BIOME)) {
            boolean first = true;
            for (var n : notes) {
                if (!DiaryRules.kind(n.id()).equals(kind)) continue;
                if (first) { f.sub(Text.translatable("ui.aetheria.diary.places." + kind).styled(s -> s.withItalic(true))); first = false; }
                f.paragraph(DiaryText.line(n), INK);
            }
        }
    }

    private void creatures(Flow f) {
        f.heading(Text.translatable("ui.aetheria.diary.section.creatures"));
        int seen = ClientDiary.count(DiaryRules.CREATURE), beaten = ClientDiary.count(DiaryRules.BEAT);
        f.paragraph(Text.translatable("ui.aetheria.diary.creatures.summary", seen, beaten), INK_SOFT);
        var notes = ClientDiary.of(Section.CREATURES);
        if (notes.isEmpty()) { f.paragraph(Text.translatable("ui.aetheria.diary.empty.creatures"), INK_SOFT); return; }
        for (var n : notes) f.paragraph(DiaryText.line(n), DiaryRules.kind(n.id()).equals(DiaryRules.BEAT) ? INK_RED : INK);
    }

    private void elements(Flow f) {
        f.heading(Text.translatable("ui.aetheria.diary.section.elements"));
        var notes = ClientDiary.of(Section.ELEMENTS);
        if (notes.isEmpty()) f.paragraph(Text.translatable("ui.aetheria.diary.empty.elements"), INK_SOFT);
        for (var n : notes) f.paragraph(DiaryText.line(n), INK);
        int unseen = com.aetheria.util.ComboRules.Kind.values().length - notes.size();
        // A reminder that there is more, never which: subtle and normal only.
        if (unseen > 0 && !notes.isEmpty() && !ClientDiary.hintsOff()) f.paragraph(Text.translatable("ui.aetheria.diary.elements.more"), INK_SOFT);
    }

    private void simple(Flow f, Section s, String key) {
        f.heading(Text.translatable("ui.aetheria.diary.section." + key));
        var notes = ClientDiary.of(s);
        if (notes.isEmpty()) { f.paragraph(Text.translatable("ui.aetheria.diary.empty." + key), INK_SOFT); return; }
        for (var n : notes) f.paragraph(DiaryText.line(n), INK);
    }

    private void rumors(Flow f) {
        f.heading(Text.translatable("ui.aetheria.diary.section.rumors"));
        var notes = ClientDiary.of(Section.RUMORS);
        if (notes.isEmpty()) { f.paragraph(Text.translatable("ui.aetheria.diary.empty.rumors"), INK_SOFT); return; }
        // the ones still to be seen first, the true ones after
        for (boolean done : new boolean[]{false, true})
            for (var n : notes) if (DiaryText.rumorTrue(n) == done) f.paragraph(DiaryText.line(n), done ? INK_GREEN : INK);
    }

    /** The keys as bound now, then the actions with no key of their own (what the old key guide showed). */
    private void controls(Flow f) {
        f.heading(Text.translatable("ui.aetheria.diary.section.controls"));
        for (KeyBinding k : bindings()) {
            String cap = k.isUnbound() ? "—" : k.getBoundKeyLocalizedText().getString();
            f.key(cap, Text.translatable(k.getTranslationKey()));
        }
        f.gap();
        f.sub(Text.translatable("guide.aetheria.tips").styled(s -> s.withItalic(true)));
        for (String tip : TIPS) f.paragraph(Text.translatable(tip), INK);
        f.paragraph(Text.translatable("guide.aetheria.tip.remap"), INK_SOFT);
    }

    /** Ações de mouse e de modificador que o menu de controles não consegue mostrar. */
    public static final String[] TIPS = {"guide.aetheria.tip.backpack", "guide.aetheria.tip.trees", "guide.aetheria.tip.veins", "guide.aetheria.tip.harvest",
            "guide.aetheria.tip.accessories", "guide.aetheria.tip.dodge", "guide.aetheria.tip.lock_switch", "guide.aetheria.tip.sets", "guide.aetheria.tip.clan",
            "guide.aetheria.tip.waystones", "guide.aetheria.tip.services", "guide.aetheria.tip.dummy", "guide.aetheria.tip.horn"};

    static List<KeyBinding> bindings() {
        var list = new ArrayList<KeyBinding>();
        for (var k : MinecraftClient.getInstance().options.allKeys) if ("category.aetheria".equals(k.getCategory())) list.add(k);
        return list;
    }

    // ------------------------------------------------------------------ input

    @Override
    protected boolean clickPage(double x, double y, int button) {
        if (button != 0) return false;
        for (Section s : Section.values())
            if (UiKit.inside(x, y, RX, RY + s.ordinal() * RH, RW, RH - 2)) {
                if (s != section) { show(s); page(); }
                return true;
            }
        if (section == Section.COVER && spread == 0) {
            var b = hintButton();
            if (UiKit.inside(x, y, b[0], b[1], b[2], b[3])) { cycleHints(); return true; }
        }
        if (section == Section.CREATURES && spread == 0) {
            var b = bestiaryBox();
            if (UiKit.inside(x, y, b[0], b[1], b[2], b[3]) && client != null) { client.setScreen(new com.aetheria.client.BestiaryScreen()); return true; }
        }
        if (UiKit.inside(x, y, BX + BW - 40, BY + BH - 40, 30, 30)) { turn(1); return true; }
        if (UiKit.inside(x, y, BX + 12, BY + BH - 40, 30, 30)) { turn(-1); return true; }
        return false;
    }

    public static void cycleHints() {
        var prefs = ClientPreferences.get();
        var levels = ClientPreferences.HINT_LEVELS;
        prefs.hints = levels.get((levels.indexOf(prefs.hints) + 1) % levels.size());
        ClientPreferences.save();
    }

    private void page() {
        if (client != null) client.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.ITEM_BOOK_PAGE_TURN, 1.1F, .5F));
    }

    @Override
    public boolean mouseScrolled(double x, double y, double h, double v) {
        if (v != 0) { turn(v < 0 ? 1 : -1); return true; }
        return super.mouseScrolled(x, y, h, v);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_PAGE_DOWN) { turn(1); return true; }
        if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_PAGE_UP) { turn(-1); return true; }
        if (key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_UP) {
            int n = Section.values().length;
            show(Section.values()[Math.floorMod(section.ordinal() + (key == GLFW.GLFW_KEY_DOWN ? 1 : -1), n)]);
            page();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    // ------------------------------------------------------------------ the atlas

    /** The places the traveler stood, drawn over both pages around where they stand now. */
    static final class Atlas {
        static void draw(DrawContext c, net.minecraft.client.font.TextRenderer tr, int mx, int my) {
            var mc = MinecraftClient.getInstance();
            int x0 = LEFT_X - 6, y0 = TOP + 14, x1 = RIGHT_X + PAGE_W + 6, y1 = BOTTOM - 4;
            c.drawText(tr, Text.translatable("ui.aetheria.diary.section.atlas").styled(st -> st.withBold(true)), LEFT_X, TOP, INK_RED, false);
            var points = new ArrayList<DiaryPayload.Entry>();
            String overworld = World.OVERWORLD.getValue().toString();
            for (var n : ClientDiary.notes()) if (DiaryRules.onAtlas(n.id()) && overworld.equals(n.dimension())) points.add(n);
            boolean here = mc.player != null && mc.world != null && mc.world.getRegistryKey() == World.OVERWORLD;
            if (points.isEmpty()) {
                int ty = TOP + 20;
                for (var l : tr.wrapLines(Text.translatable("ui.aetheria.diary.empty.atlas"), PAGE_W)) { c.drawText(tr, l, LEFT_X, ty, INK_SOFT, false); ty += 10; }
                if (!here) return;
            }
            double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, minZ = Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
            for (var n : points) { minX = Math.min(minX, n.x()); maxX = Math.max(maxX, n.x()); minZ = Math.min(minZ, n.z()); maxZ = Math.max(maxZ, n.z()); }
            if (here) { minX = Math.min(minX, mc.player.getX()); maxX = Math.max(maxX, mc.player.getX()); minZ = Math.min(minZ, mc.player.getZ()); maxZ = Math.max(maxZ, mc.player.getZ()); }
            double span = Math.max(256, Math.max(maxX - minX, (maxZ - minZ) * (x1 - x0) / (double) (y1 - y0))) * 1.15;
            double cx = (minX + maxX) / 2, cz = (minZ + maxZ) / 2, perBlock = (x1 - x0) / span;
            // the traveler never stands in the fold of the book: if the cross would fall on the spine, the chart slides a little
            if (here && Math.abs((x0 + x1) / 2.0 + (mc.player.getX() - cx) * perBlock - (BX + BW / 2.0)) < 12) cx = mc.player.getX() + 40 / perBlock;
            // a faint grid every so many blocks, like a hand-drawn chart
            int step = span > 6000 ? 1000 : span > 2500 ? 500 : span > 1000 ? 250 : 100;
            for (double gx = Math.ceil((cx - span / 2) / step) * step; gx < cx + span / 2; gx += step) {
                int sx = (int) Math.round((x0 + x1) / 2.0 + (gx - cx) * perBlock);
                if (sx > x0 && sx < x1 && Math.abs(sx - (BX + BW / 2)) > 8) c.fill(sx, y0, sx + 1, y1, 0x18402A10);
            }
            for (double gz = cz - (y1 - y0) / 2.0 / perBlock; gz < cz + (y1 - y0) / 2.0 / perBlock; gz += step) {
                int sy = (int) Math.round((y0 + y1) / 2.0 + (Math.floor(gz / step) * step - cz) * perBlock);
                if (sy > y0 && sy < y1) c.fill(x0, sy, x1, sy + 1, 0x18402A10);
            }
            c.drawTexture(PARTS, x1 - 34, y0, 32, 32, 32, 128, 32, 32, 256, 256);
            Text hover = null;
            for (var n : points) {
                int sx = (int) Math.round((x0 + x1) / 2.0 + (n.x() - cx) * perBlock), sy = (int) Math.round((y0 + y1) / 2.0 + (n.z() - cz) * perBlock);
                boolean city = DiaryRules.kind(n.id()).equals(DiaryRules.CITY);
                int r = city ? 3 : 2;
                c.fill(sx - r, sy - r, sx + r + 1, sy + r + 1, city ? INK_RED : INK);
                if (city) {
                    // the name goes to the left of its dot when, on the right, it would cross the fold of the book or run off the page
                    var label = DiaryText.title(n);
                    int lw = tr.getWidth(label), spine = BX + BW / 2, lx = sx + 5;
                    if ((lx < spine + 6 && lx + lw > spine - 6) || lx + lw > x1) lx = sx - 5 - lw;
                    c.drawText(tr, label, lx, sy - 4, INK_RED, false);
                }
                if (Math.abs(mx - sx) <= 4 && Math.abs(my - sy) <= 4) hover = DiaryText.title(n);
            }
            if (here) {
                int sx = (int) Math.round((x0 + x1) / 2.0 + (mc.player.getX() - cx) * perBlock), sy = (int) Math.round((y0 + y1) / 2.0 + (mc.player.getZ() - cz) * perBlock);
                c.fill(sx - 1, sy - 4, sx + 2, sy + 5, INK_GREEN);
                c.fill(sx - 4, sy - 1, sx + 5, sy + 2, INK_GREEN);
                if (Math.abs(mx - sx) <= 4 && Math.abs(my - sy) <= 4) hover = Text.translatable("ui.aetheria.diary.atlas.here");
            }
            UiKit.text(c, tr, Text.translatable("ui.aetheria.diary.atlas.scale", step).getString(), LEFT_X, BOTTOM + 8, INK_SOFT);
            if (hover != null) c.drawTooltip(tr, hover, mx, my);
        }

        private Atlas() {
        }
    }
}
