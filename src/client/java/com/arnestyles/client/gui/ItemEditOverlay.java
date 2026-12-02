package com.arnestyles.client.gui;

import com.arnestyles.client.ArneKeybinds;
import com.arnestyles.client.config.ArneStylesConfig;
import com.arnestyles.client.config.ConfigManager;
import com.arnestyles.client.mixin.CreativeInventoryScreenAccessor;
import com.arnestyles.client.mixin.HandledScreenAccessor;
import com.arnestyles.client.mods.ItemStyle;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

/**
 * Kleines Fenster ueber dem Inventar: Item anfahren, Taste (Standard H) druecken,
 * dann Namensfarbe und Hervorhebung fuer diese Item-Sorte waehlen.
 * Wird ueber das Inventar gezeichnet statt als eigener Screen, damit Kisten auf Servern offen bleiben.
 */
public final class ItemEditOverlay {
    private static final int PW = 214;
    private static final int PH = 132;
    private static final int SW = 13;
    private static final int GAP = 2;
    private static final int[] RAINBOW_STRIPES = {0xFF4A4A, 0xFFB03B, 0xF5F05A, 0x5BFF6A, 0x3BB0FF, 0xB05CFF};

    private static @Nullable ItemStack stack;
    private static @Nullable Screen owner;
    private static int px;
    private static int py;

    private ItemEditOverlay() {
    }

    public static boolean isOpen() {
        return stack != null;
    }

    public static boolean isOpenOn(Screen screen) {
        return stack != null && owner == screen;
    }

    public static void open(Screen screen, ItemStack item) {
        stack = item.copyWithCount(1);
        owner = screen;
    }

    public static void close() {
        stack = null;
        owner = null;
    }

    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof HandledScreen<?>)) {
                return;
            }
            ScreenKeyboardEvents.allowKeyPress(screen).register(ItemEditOverlay::allowKey);
            ScreenMouseEvents.allowMouseClick(screen).register((s, click) -> {
                if (!isOpenOn(s)) {
                    return true;
                }
                click(click.x(), click.y(), click.button());
                return false;
            });
            // Solange das Fenster offen ist, nichts im Inventar verschieben
            ScreenMouseEvents.allowMouseRelease(screen).register((s, click) -> !isOpenOn(s));
            ScreenMouseEvents.allowMouseDrag(screen).register((s, click, dx, dy) -> !isOpenOn(s));
            ScreenMouseEvents.allowMouseScroll(screen).register((s, mx, my, h, v) -> !isOpenOn(s));
            ScreenEvents.afterRender(screen).register((s, context, mouseX, mouseY, delta) -> {
                if (isOpenOn(s)) {
                    render(context, s.width, s.height, mouseX, mouseY);
                }
            });
            ScreenEvents.remove(screen).register(s -> {
                if (owner == s) {
                    close();
                }
            });
        });
    }

    private static boolean allowKey(Screen screen, KeyInput input) {
        if (isOpenOn(screen)) {
            key(input);
            return false;
        }
        if (!ConfigManager.get().modEnabled || !ArneKeybinds.ITEM_EDIT.matchesKey(input)) {
            return true;
        }
        // Beim Tippen (Kreativ-Suche, Amboss-Name) bleibt die Taste normal
        if (screen.getFocused() instanceof TextFieldWidget field && field.isFocused()) {
            return true;
        }
        if (screen instanceof CreativeInventoryScreen
            && CreativeInventoryScreenAccessor.arnestyles$getSelectedTab().getType() == ItemGroup.Type.SEARCH) {
            return true;
        }
        Slot slot = ((HandledScreenAccessor) screen).arnestyles$getFocusedSlot();
        if (slot == null || !slot.hasStack()) {
            return true;
        }
        open(screen, slot.getStack());
        return false;
    }

    /** Taste im offenen Fenster: Esc oder die Item-Taste schliesst es. */
    public static boolean key(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ESCAPE || ArneKeybinds.ITEM_EDIT.matchesKey(input)
            || input.key() == GLFW.GLFW_KEY_ENTER) {
            close();
        }
        return true;
    }

    // ------------------------------------------------------------------ Zeichnen

    public static void render(DrawContext context, int width, int height, int mouseX, int mouseY) {
        if (stack == null) {
            return;
        }
        TextRenderer tr = MinecraftClient.getInstance().textRenderer;
        var theme = GuiTheme.active();
        int accent = theme.argb(GuiTheme.Slot.ACCENT);
        int text = theme.argb(GuiTheme.Slot.TEXT);
        int muted = theme.argb(GuiTheme.Slot.MUTED);
        int card = theme.argb(GuiTheme.Slot.CARD);
        int edge = theme.argb(GuiTheme.Slot.EDGE);
        int panel = (theme.argb(GuiTheme.Slot.PANEL) & 0xFFFFFF) | 0xF0000000;

        px = (width - PW) / 2;
        py = (height - PH) / 2;
        context.fill(0, 0, width, height, 0x80000000);
        round(context, px + 2, py + 3, px + PW + 2, py + PH + 3, 0x50000000);
        round(context, px - 1, py - 1, px + PW + 1, py + PH + 1, GuiTheme.mix(edge, accent, 0.35f));
        round(context, px, py, px + PW, py + PH, panel);

        ArneStylesConfig.ItemRule rule = ItemStyle.rule(stack.getItem());
        int nameValue = rule == null ? ItemStyle.STANDARD : rule.name;
        int highlightValue = rule == null ? ItemStyle.STANDARD : rule.highlight;

        // Kopf: Item mit Vorschau der Hervorhebung, Name in der gewaehlten Farbe
        int ix = px + 10;
        int iy = py + 9;
        context.fill(ix - 2, iy - 2, ix + 18, iy + 18, GuiTheme.mix(card, 0xFF000000, 0.25f));
        if (highlightValue != ItemStyle.STANDARD) {
            ItemStyle.drawHighlight(context, ItemStyle.resolve(highlightValue, 0.0f), ix, iy);
        }
        context.drawItem(stack, ix, iy);
        Text name = stack.getFormattedName();
        int nx = ix + 24;
        if (nameValue != ItemStyle.STANDARD) {
            context.drawText(tr, Text.literal(name.getString()), nx, py + 9, 0xFF000000 | ItemStyle.resolve(nameValue, 0.0f), true);
        } else {
            context.drawText(tr, name, nx, py + 9, 0xFFFFFFFF, true);
        }
        context.drawText(tr, Text.translatable("arnestyles.itemedit.hint"), nx, py + 20, muted, false);
        context.fill(px + 10, py + 33, px + PW - 10, py + 34, GuiTheme.mix(edge, 0x00000000, 0.4f));

        drawRow(context, tr, Text.translatable("arnestyles.itemedit.name"), py + 39, nameValue, false, mouseX, mouseY, text, muted);
        drawRow(context, tr, Text.translatable("arnestyles.itemedit.highlight"), py + 70, highlightValue, true, mouseX, mouseY, text, muted);

        // Fuss: Zuruecksetzen und Fertig
        int fy = py + PH - 24;
        Text reset = Text.translatable("arnestyles.itemedit.reset");
        int rw = tr.getWidth(reset);
        boolean overReset = inside(mouseX, mouseY, px + 10, fy + 2, px + 10 + rw, fy + 14);
        context.drawText(tr, reset, px + 10, fy + 5, overReset ? text : muted, false);
        if (overReset) {
            context.fill(px + 10, fy + 14, px + 10 + rw, fy + 15, text);
        }
        Text done = Text.translatable("arnestyles.itemedit.done");
        int bx = px + PW - 70;
        boolean overDone = inside(mouseX, mouseY, bx, fy, bx + 60, fy + 18);
        int fill = GuiTheme.mix(card, accent, 0.6f);
        round(context, bx, fy, bx + 60, fy + 18, overDone ? GuiTheme.mix(fill, 0xFFFFFFFF, 0.15f) : fill);
        context.drawText(tr, done, bx + (60 - tr.getWidth(done)) / 2, fy + 5, text, false);

        String keyName = ArneKeybinds.ITEM_EDIT.getBoundKeyLocalizedText().getString().toUpperCase(Locale.ROOT);
        Text closeHint = Text.translatable("arnestyles.itemedit.close_hint", keyName);
        context.drawText(tr, closeHint, px + (PW - tr.getWidth(closeHint)) / 2, py + PH + 6, 0xB0FFFFFF, true);
    }

    /** Zeile mit Ueberschrift und Farbfeldern. */
    private static void drawRow(DrawContext context, TextRenderer tr, Text title, int y, int current, boolean highlight,
                               int mouseX, int mouseY, int text, int muted) {
        int x0 = px + 10;
        int hovered = Integer.MIN_VALUE;
        for (int i = 0; i < ItemStyle.PALETTE.length; i++) {
            int sx = x0 + i * (SW + GAP);
            int sy = y + 12;
            int value = ItemStyle.PALETTE[i];
            boolean over = inside(mouseX, mouseY, sx - 1, sy - 1, sx + SW + 1, sy + SW + 1);
            if (over) {
                hovered = value;
            }
            if (value == current) {
                context.fill(sx - 2, sy - 2, sx + SW + 2, sy + SW + 2, 0xFFFFFFFF);
                context.fill(sx - 1, sy - 1, sx + SW + 1, sy + SW + 1, 0xFF000000);
            } else if (over) {
                context.fill(sx - 1, sy - 1, sx + SW + 1, sy + SW + 1, 0xFFB0B0B0);
            }
            drawSwatch(context, value, sx, sy);
        }
        int shown = hovered != Integer.MIN_VALUE ? hovered : current;
        context.drawText(tr, title, x0, y, text, false);
        Text label = colorLabel(shown, highlight);
        context.drawText(tr, label, px + PW - 10 - tr.getWidth(label), y, muted, false);
    }

    private static Text colorLabel(int value, boolean highlight) {
        if (value == ItemStyle.STANDARD) {
            return Text.translatable(highlight ? "arnestyles.itemedit.off" : "arnestyles.itemedit.standard");
        }
        if (value == ItemStyle.RAINBOW) {
            return Text.translatable("arnestyles.itemedit.rainbow");
        }
        return Text.literal(String.format(Locale.ROOT, "#%06X", value));
    }

    private static void drawSwatch(DrawContext context, int value, int x, int y) {
        if (value == ItemStyle.STANDARD) {
            // Standard/Aus: dunkles Feld mit Schraegstrich
            context.fill(x, y, x + SW, y + SW, 0xFF2A2A33);
            for (int i = 1; i < SW - 1; i++) {
                context.fill(x + SW - 1 - i, y + i, x + SW - i, y + i + 1, 0xFFE05555);
            }
        } else if (value == ItemStyle.RAINBOW) {
            int stripe = SW / RAINBOW_STRIPES.length + 1;
            for (int s = 0; s < RAINBOW_STRIPES.length; s++) {
                context.fill(x + s * stripe, y, Math.min(x + SW, x + (s + 1) * stripe), y + SW, 0xFF000000 | RAINBOW_STRIPES[s]);
            }
        } else {
            context.fill(x, y, x + SW, y + SW, 0xFF000000 | value);
        }
    }

    // ------------------------------------------------------------------ Klicks

    /** Klick im offenen Fenster. Ausserhalb des Panels schliesst es. */
    public static void click(double mouseX, double mouseY, int button) {
        if (stack == null) {
            return;
        }
        if (button != 0) {
            return;
        }
        if (!inside(mouseX, mouseY, px, py, px + PW, py + PH)) {
            close();
            return;
        }
        int x0 = px + 10;
        for (int row = 0; row < 2; row++) {
            int sy = py + (row == 0 ? 39 : 70) + 12;
            for (int i = 0; i < ItemStyle.PALETTE.length; i++) {
                int sx = x0 + i * (SW + GAP);
                if (inside(mouseX, mouseY, sx - 1, sy - 1, sx + SW + 1, sy + SW + 1)) {
                    ArneStylesConfig.ItemRule rule = ItemStyle.edit(stack.getItem());
                    if (row == 0) {
                        rule.name = ItemStyle.PALETTE[i];
                    } else {
                        rule.highlight = ItemStyle.PALETTE[i];
                    }
                    ItemStyle.changed();
                    return;
                }
            }
        }
        int fy = py + PH - 24;
        TextRenderer tr = MinecraftClient.getInstance().textRenderer;
        int rw = tr.getWidth(Text.translatable("arnestyles.itemedit.reset"));
        if (inside(mouseX, mouseY, px + 10, fy + 2, px + 10 + rw, fy + 14)) {
            ItemStyle.remove(ItemStyle.key(stack.getItem()));
            return;
        }
        int bx = px + PW - 70;
        if (inside(mouseX, mouseY, bx, fy, bx + 60, fy + 18)) {
            close();
        }
    }

    // ------------------------------------------------------------------ Positionen (fuer die Showcase-Aufnahme)

    public static int swatchCenterX(int index) {
        return px + 10 + index * (SW + GAP) + SW / 2;
    }

    public static int swatchCenterY(int row) {
        return py + (row == 0 ? 39 : 70) + 12 + SW / 2;
    }

    public static int doneCenterX() {
        return px + PW - 40;
    }

    public static int doneCenterY() {
        return py + PH - 15;
    }

    private static boolean inside(double mx, double my, int x1, int y1, int x2, int y2) {
        return mx >= x1 && mx < x2 && my >= y1 && my < y2;
    }

    private static void round(DrawContext context, int x1, int y1, int x2, int y2, int color) {
        context.fill(x1 + 2, y1, x2 - 2, y2, color);
        context.fill(x1 + 1, y1 + 1, x1 + 2, y2 - 1, color);
        context.fill(x2 - 2, y1 + 1, x2 - 1, y2 - 1, color);
        context.fill(x1, y1 + 2, x1 + 1, y2 - 2, color);
        context.fill(x2 - 1, y1 + 2, x2, y2 - 2, color);
    }
}
