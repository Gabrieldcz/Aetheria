package com.aetheria.client.ui;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

/**
 * The mod's own controls for screens built from the game's widgets. Underneath they are the game's button, slider and
 * text field, so focus, the keyboard (Tab, arrows, Enter) and narration keep working; only the drawing is the
 * mod's: stone tablets, gold filigree and the aether-teal of the HUD.
 */
@Environment(EnvType.CLIENT)
public final class Controls {
    /** Height of a settings row. */
    public static final int ROW = 16;

    /** A stone-tablet button, the same one UiKit.button draws on the mod's canvas screens. */
    public static class Button extends ButtonWidget {
        public Button(int x, int y, int width, int height, Text label, PressAction press) {
            super(x, y, width, height, label, press, DEFAULT_NARRATION_SUPPLIER);
        }

        @Override
        protected void renderWidget(DrawContext c, int mouseX, int mouseY, float delta) {
            UiKit.button(c, getX(), getY(), width, height, trimmed(getMessage(), width - 8), isHovered(), active);
            if (isFocused() && !isHovered()) UiKit.focus(c, getX(), getY(), width, height);
        }
    }

    /** A row with a label on the left and a switch on the right; Enter or a click flips it. */
    public static final class Toggle extends ButtonWidget {
        private final Text label;
        private final BooleanSupplier read;

        public Toggle(int x, int y, int width, Text label, BooleanSupplier read, Consumer<Boolean> write) {
            super(x, y, width, ROW, said(label, read.getAsBoolean()), b -> {
                write.accept(!read.getAsBoolean());
                ((Toggle) b).sync();
            }, DEFAULT_NARRATION_SUPPLIER);
            this.label = label;
            this.read = read;
        }

        private static Text said(Text label, boolean on) {
            return label.copy().append(": ").append(Text.translatable(on ? "options.on" : "options.off"));
        }

        /** Shows the value again (after the defaults are restored, for one). */
        public void sync() { setMessage(said(label, read.getAsBoolean())); }

        @Override
        protected void renderWidget(DrawContext c, int mouseX, int mouseY, float delta) {
            boolean on = read.getAsBoolean();
            UiKit.row(c, getX(), getY(), width, height, isHovered(), isFocused());
            var font = MinecraftClient.getInstance().textRenderer;
            c.drawText(font, trimmed(label, width - 34), getX() + 4, getY() + 4, on ? UiKit.TEXT : UiKit.TEXT_MUTED, false);
            UiKit.toggleSwitch(c, getX() + width - 26, getY() + 3, on);
        }
    }

    /** A row whose value steps through a list: the value in gold on the right, between two small arrows. */
    public static final class Cycle extends ButtonWidget {
        private final Text label;
        private final Supplier<Text> value;

        public Cycle(int x, int y, int width, Text label, Supplier<Text> value, Runnable next) {
            super(x, y, width, ROW, label.copy().append(": ").append(value.get()), b -> {
                next.run();
                ((Cycle) b).sync();
            }, DEFAULT_NARRATION_SUPPLIER);
            this.label = label;
            this.value = value;
        }

        public void sync() { setMessage(label.copy().append(": ").append(value.get())); }

        @Override
        protected void renderWidget(DrawContext c, int mouseX, int mouseY, float delta) {
            UiKit.row(c, getX(), getY(), width, height, isHovered(), isFocused());
            var font = MinecraftClient.getInstance().textRenderer;
            Text shown = value.get();
            int vw = Math.min(font.getWidth(shown), width / 2);
            int right = getX() + width - 4;
            c.drawText(font, "›", right - font.getWidth("›"), getY() + 4, isHovered() ? UiKit.TEXT_GOLD : 0xFF8F7440, false);
            int vx = right - 6 - vw;
            c.drawText(font, trimmed(shown, width / 2), vx, getY() + 4, UiKit.TEXT_GOLD, false);
            c.drawText(font, "‹", vx - 2 - font.getWidth("‹"), getY() + 4, isHovered() ? UiKit.TEXT_GOLD : 0xFF8F7440, false);
            c.drawText(font, trimmed(label, vx - getX() - 14), getX() + 4, getY() + 4, UiKit.TEXT, false);
        }
    }

    /** A row with a label, its percentage and a short track; drag, click or the arrow keys move it. */
    public static final class Slider extends SliderWidget {
        public static final int TRACK = 52;
        private final Text label;
        private final double min, max;
        private final Consumer<Double> setter;

        public Slider(int x, int y, int width, Text label, double min, double max, DoubleSupplier getter, Consumer<Double> setter) {
            super(x, y, width, ROW, Text.empty(), (getter.getAsDouble() - min) / (max - min));
            this.label = label;
            this.min = min;
            this.max = max;
            this.setter = setter;
            updateMessage();
        }

        private String percent() { return Math.round((min + value * (max - min)) * 100) + "%"; }

        @Override
        protected void updateMessage() { setMessage(label.copy().append(": " + percent())); }

        @Override
        protected void applyValue() { setter.accept(min + value * (max - min)); }

        @Override
        public void renderWidget(DrawContext c, int mouseX, int mouseY, float delta) {
            UiKit.row(c, getX(), getY(), width, height, isHovered(), isFocused());
            var font = MinecraftClient.getInstance().textRenderer;
            int tx = getX() + width - TRACK - 5;
            String pct = percent();
            c.drawText(font, pct, tx - 4 - font.getWidth(pct), getY() + 4, UiKit.TEXT_GOLD, false);
            c.drawText(font, trimmed(label, tx - 10 - font.getWidth(pct) - getX()), getX() + 4, getY() + 4, UiKit.TEXT, false);
            UiKit.sliderTrack(c, tx, getY() + 3, TRACK, (float) value, isHovered() || isFocused());
        }
    }

    /** A text field drawn inside the mod's carved box: the game's field, without its own black-and-white frame. */
    public static TextFieldWidget field(net.minecraft.client.font.TextRenderer font, int boxX, int boxY, int boxWidth, int boxHeight, Text hint) {
        var field = new TextFieldWidget(font, boxX + 5, boxY + (boxHeight - 8) / 2, boxWidth - 10, 9, hint) {
            @Override
            public void renderWidget(DrawContext c, int mouseX, int mouseY, float delta) {
                UiKit.field(c, boxX, boxY, boxWidth, boxHeight, isFocused());
                super.renderWidget(c, mouseX, mouseY, delta);
            }
        };
        field.setDrawsBackground(false);
        field.setEditableColor(UiKit.TEXT);
        field.setPlaceholder(hint.copy().withColor(UiKit.TEXT_MUTED & 0xFFFFFF));
        return field;
    }

    /** The text cut to a width, with an ellipsis when it had to be cut. */
    static Text trimmed(Text text, int width) {
        var font = MinecraftClient.getInstance().textRenderer;
        if (width <= 0 || font.getWidth(text) <= width) return text;
        return Text.literal(font.trimToWidth(text.getString(), Math.max(0, width - font.getWidth("…"))) + "…").setStyle(text.getStyle());
    }

    private Controls() {
    }
}
