package com.arnestyles.client.gui;

import com.arnestyles.client.config.ArneStylesConfig;
import com.arnestyles.client.config.ConfigManager;
import com.arnestyles.client.mods.KillStyle;
import com.arnestyles.client.mods.PvpVisuals;
import com.arnestyles.client.mods.ScreenFx;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * Kill-Effekte waehlen und anpassen. Ein schmales Panel links mit vier Tabs (Welt, Bildschirm, Sound, Anpassen);
 * die Effekte sind Kacheln mit Symbol. Ein Klick waehlt aus und spielt sofort eine Vorschau ab, rechts in der Welt
 * bzw. ueber dem Bild. Der Rest des Bildschirms bleibt frei und hell, damit man die Vorschau sieht.
 */
public final class KillEffectsScreen extends Screen {
    public static final int WORLD = 0;
    public static final int SCREEN = 1;
    public static final int SOUND = 2;
    public static final int STYLE = 3;

    private static final String[] PREFIX = {"arnestyles.killfx.world.", "arnestyles.killfx.screen.", "arnestyles.killfx.sound."};
    private static final String[] TAB_KEYS = {"arnestyles.killfx.tab.world", "arnestyles.killfx.tab.screen", "arnestyles.killfx.tab.sound",
        "arnestyles.killfx.tab.style"};
    private static final String[] SLIDER_KEYS = {"arnestyles.killfx.style.size", "arnestyles.killfx.style.volume",
        "arnestyles.killfx.style.screen_size", "arnestyles.killfx.style.screen_opacity"};
    private static final float[] SLIDER_MIN = {0.5f, 0.0f, 0.6f, 0.2f};
    private static final float[] SLIDER_MAX = {2.0f, 1.0f, 1.6f, 1.0f};
    private static final String[] COLOR_KEYS = {"standard", "white", "red", "orange", "gold", "green", "cyan", "blue", "purple", "pink",
        "black", "rainbow"};
    private static final int[] RAINBOW_STRIPES = {0xFF4A4A, 0xFFB03B, 0xF5F05A, 0x5BFF6A, 0x3BB0FF, 0xB05CFF};

    private static final int TILE_H = 22;
    private static final int TILE_GAP = 4;
    private static final int SWATCH = 16;

    private final @Nullable Screen parent;
    private final String[][] keys = {PvpVisuals.WORLD_CHOICES, PvpVisuals.SCREEN_CHOICES, PvpVisuals.SOUND_CHOICES};
    /** Alles, was gezeichnet wird, einmal anlegen, nicht pro Bild. */
    private final Text[][] labels = new Text[3][];
    private final OrderedText[][] shortLabels = new OrderedText[3][];
    private final ItemStack[][] icons = new ItemStack[3][];
    private final Text[] tabs = new Text[4];
    private final Text[] sliderLabels = new Text[4];
    private final String[] sliderValues = new String[4];
    private final Text[] colorNames = new Text[COLOR_KEYS.length];
    private final String[] selected = new String[3];
    private final Text hint;
    private final Text noWorld;
    private final Text colorTitle;
    private final Text testAll;
    private final Text done;
    private final Text reset;

    private int tab = WORLD;
    /** Scroll-Stand pro Tab (Welt, Bildschirm, Sound, Anpassen). */
    private final float[] scroll = new float[4];
    private int dragging = -1;

    // Aufteilung (in init berechnet)
    private int px;
    private int py;
    private int pw;
    private int ph;
    private int contentTop;
    private int contentBottom;
    private int tileW;
    private int footerY;

    public KillEffectsScreen(@Nullable Screen parent) {
        super(Text.translatable("arnestyles.killfx.title"));
        this.parent = parent;
        for (int c = 0; c < 3; c++) {
            labels[c] = new Text[keys[c].length];
            icons[c] = new ItemStack[keys[c].length];
            for (int i = 0; i < keys[c].length; i++) {
                labels[c][i] = Text.translatable(PREFIX[c] + keys[c][i]);
                icons[c][i] = new ItemStack(icon(c, keys[c][i]));
            }
        }
        for (int i = 0; i < 4; i++) {
            tabs[i] = Text.translatable(TAB_KEYS[i]);
            sliderLabels[i] = Text.translatable(SLIDER_KEYS[i]);
        }
        for (int i = 0; i < COLOR_KEYS.length; i++) {
            colorNames[i] = Text.translatable("arnestyles.killfx.color." + COLOR_KEYS[i]);
        }
        selected[WORLD] = PvpVisuals.worldChoice();
        selected[SCREEN] = PvpVisuals.screenChoice();
        selected[SOUND] = PvpVisuals.soundChoice();
        hint = Text.translatable("arnestyles.killfx.hint");
        noWorld = Text.translatable("arnestyles.killfx.no_world");
        colorTitle = Text.translatable("arnestyles.killfx.style.color");
        testAll = Text.translatable("arnestyles.killfx.test_all");
        done = Text.translatable("arnestyles.killfx.done");
        reset = Text.translatable("arnestyles.killfx.style.reset");
        for (int i = 0; i < 4; i++) {
            updateValueText(i);
        }
    }

    /** Symbol pro Eintrag (Vanilla-Items, damit es ohne eigene Texturen auskommt). */
    private static Item icon(int column, String key) {
        switch (key) {
            case "none":
                return Items.BARRIER;
            case "random":
                return Items.ENDER_EYE;
            default:
                break;
        }
        if (column == WORLD) {
            return switch (key) {
                case "classic" -> Items.IRON_SWORD;
                case "lightning" -> Items.LIGHTNING_ROD;
                case "firework" -> Items.FIREWORK_ROCKET;
                case "totem" -> Items.TOTEM_OF_UNDYING;
                case "soul_rise" -> Items.SOUL_LANTERN;
                case "black_hole" -> Items.ENDER_PEARL;
                case "shockwave" -> Items.WIND_CHARGE;
                case "light_pillar" -> Items.BEACON;
                case "skull" -> Items.SKELETON_SKULL;
                case "gg" -> Items.GOLD_INGOT;
                case "blood" -> Items.REDSTONE;
                case "shatter" -> Items.GLASS;
                case "ice_burst" -> Items.PACKED_ICE;
                case "tornado" -> Items.BREEZE_ROD;
                case "confetti" -> Items.FIREWORK_STAR;
                case "heart_rain" -> Items.POPPY;
                case "zap" -> Items.COPPER_BULB;
                default -> Items.NETHER_STAR;
            };
        }
        if (column == SCREEN) {
            return switch (key) {
                case "eliminated" -> Items.NAME_TAG;
                case "ko" -> Items.MACE;
                case "slash" -> Items.NETHERITE_SWORD;
                case "glitch" -> Items.SCULK_SENSOR;
                case "crack" -> Items.TINTED_GLASS;
                case "marker" -> Items.TARGET;
                case "money" -> Items.EMERALD;
                case "slowmo" -> Items.CLOCK;
                default -> Items.PAINTING;
            };
        }
        return switch (key) {
            case "level_up" -> Items.EXPERIENCE_BOTTLE;
            case "arcade" -> Items.NOTE_BLOCK;
            case "coin" -> Items.GOLD_NUGGET;
            case "fanfare" -> Items.GOAT_HORN;
            case "headshot" -> Items.ARROW;
            case "bass_drop" -> Items.JUKEBOX;
            case "glass" -> Items.GLASS_PANE;
            case "thunder" -> Items.TRIDENT;
            case "bonk" -> Items.ANVIL;
            case "soul" -> Items.SOUL_TORCH;
            case "combo" -> Items.AMETHYST_SHARD;
            case "totem" -> Items.TOTEM_OF_UNDYING;
            case "boom" -> Items.TNT;
            case "sonic" -> Items.ECHO_SHARD;
            case "victory" -> Items.BELL;
            default -> Items.MUSIC_DISC_CAT;
        };
    }

    @Override
    protected void init() {
        pw = MathHelper.clamp((int) (this.width * 0.36f), 214, 270);
        px = 8;
        py = 8;
        ph = this.height - 16;
        contentTop = py + 54;
        footerY = py + ph - 26;
        contentBottom = footerY - 6;
        tileW = (pw - 20 - TILE_GAP) / 2;
        for (int c = 0; c < 3; c++) {
            shortLabels[c] = new OrderedText[keys[c].length];
            for (int i = 0; i < keys[c].length; i++) {
                shortLabels[c][i] = this.textRenderer.wrapLines(labels[c][i], tileW - 26).get(0);
            }
        }
        for (int c = 0; c < 4; c++) {
            scroll[c] = MathHelper.clamp(scroll[c], 0.0f, maxScroll(c));
        }
    }

    @Override
    public boolean shouldPause() {
        // Sonst stehen die Partikel der Vorschau im Einzelspieler still.
        return false;
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        if (this.client == null || this.client.world == null) {
            super.renderBackground(context, mouseX, mouseY, deltaTicks);
        }
        // In der Welt kein Abdunkeln: nur das Panel, rechts bleibt die Sicht frei.
    }

    // ------------------------------------------------------------------ Zeichnen

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        super.render(context, mouseX, mouseY, deltaTicks);
        var theme = GuiTheme.active();
        int accent = theme.argb(GuiTheme.Slot.ACCENT);
        int text = theme.argb(GuiTheme.Slot.TEXT);
        int muted = theme.argb(GuiTheme.Slot.MUTED);
        int card = theme.argb(GuiTheme.Slot.CARD);
        int hover = theme.argb(GuiTheme.Slot.CARD_HOVER);
        int edge = theme.argb(GuiTheme.Slot.EDGE);
        int panel = (theme.argb(GuiTheme.Slot.PANEL) & 0xFFFFFF) | 0xE8000000;

        // Panel mit weichem Schatten
        round(context, px + 2, py + 3, px + pw + 2, py + ph + 3, 0x50000000);
        round(context, px - 1, py - 1, px + pw + 1, py + ph + 1, GuiTheme.mix(edge, accent, 0.25f));
        round(context, px, py, px + pw, py + ph, panel);
        context.fill(px + 10, py + 8, px + 13, py + 20, accent);
        context.drawText(this.textRenderer, this.title, px + 17, py + 8, text, true);
        context.drawText(this.textRenderer, hint, px + 17, py + 20, muted, false);

        // Tabs
        int tabW = (pw - 20) / 4;
        int ty = py + 34;
        for (int i = 0; i < 4; i++) {
            int tx = px + 10 + i * tabW;
            boolean active = i == tab;
            boolean over = mouseX >= tx && mouseX < tx + tabW && mouseY >= ty && mouseY < ty + 16;
            if (active || over) {
                round(context, tx + 1, ty, tx + tabW - 1, ty + 16, active ? GuiTheme.mix(card, accent, 0.30f) : hover);
            }
            int tw = this.textRenderer.getWidth(tabs[i]);
            context.drawText(this.textRenderer, tabs[i], tx + (tabW - tw) / 2, ty + 4, active ? 0xFFFFFFFF : muted, false);
            if (active) {
                context.fill(tx + 4, ty + 15, tx + tabW - 4, ty + 17, accent);
            }
        }
        context.fill(px + 10, ty + 17, px + pw - 10, ty + 18, GuiTheme.mix(edge, 0x00000000, 0.4f));

        context.enableScissor(px + 4, contentTop - 2, px + pw - 4, contentBottom);
        if (tab == STYLE) {
            renderStyle(context, mouseX, mouseY, accent, text, muted, card, hover, edge);
        } else {
            renderTiles(context, mouseX, mouseY, accent, text, muted, card, hover, edge);
        }
        context.disableScissor();
        float max = maxScroll(tab);
        if (max > 0) {
            int track = contentBottom - contentTop;
            int bar = Math.max(16, (int) (track * track / (track + max)));
            int by = contentTop + (int) ((track - bar) * (scroll[tab] / max));
            context.fill(px + pw - 6, contentTop, px + pw - 4, contentBottom, GuiTheme.mix(edge, 0x00000000, 0.5f));
            context.fill(px + pw - 6, by, px + pw - 4, by + bar, accent);
        }

        // Fusszeile: zwei Knoepfe
        int bw = (pw - 24) / 2;
        button(context, px + 10, footerY, bw, testAll, mouseX, mouseY, GuiTheme.mix(card, accent, 0.55f), hover, text);
        button(context, px + 14 + bw, footerY, bw, done, mouseX, mouseY, card, hover, text);

        if (this.client != null && this.client.world == null) {
            context.drawText(this.textRenderer, noWorld, px + pw + 20, this.height / 2, muted, true);
        }
        ScreenFx.render(context, this.client != null ? this.client.getRenderTickCounter().getTickProgress(false) : 0.0f);
    }

    private void renderTiles(DrawContext context, int mouseX, int mouseY, int accent, int text, int muted, int card, int hover, int edge) {
        int c = tab;
        int n = keys[c].length;
        int y0 = contentTop - (int) scroll[c];
        boolean inside = mouseY >= contentTop && mouseY < contentBottom;
        for (int i = 0; i < n; i++) {
            int x = px + 10 + (i % 2) * (tileW + TILE_GAP);
            int y = y0 + (i / 2) * (TILE_H + TILE_GAP);
            if (y + TILE_H < contentTop - 2 || y > contentBottom) {
                continue;
            }
            boolean sel = keys[c][i].equals(selected[c]);
            boolean over = inside && mouseX >= x && mouseX < x + tileW && mouseY >= y && mouseY < y + TILE_H;
            if (sel) {
                round(context, x - 1, y - 1, x + tileW + 1, y + TILE_H + 1, accent);
                round(context, x, y, x + tileW, y + TILE_H, GuiTheme.mix(card, accent, 0.35f));
            } else {
                round(context, x, y, x + tileW, y + TILE_H, over ? hover : card);
            }
            context.drawItem(icons[c][i], x + 3, y + 3);
            context.drawText(this.textRenderer, shortLabels[c][i], x + 22, y + 7, sel ? 0xFFFFFFFF : i < 2 ? muted : text, false);
        }
    }

    private void renderStyle(DrawContext context, int mouseX, int mouseY, int accent, int text, int muted, int card, int hover, int edge) {
        ArneStylesConfig cfg = ConfigManager.get();
        int x0 = px + 10;
        int y = contentTop - (int) scroll[STYLE];
        context.drawText(this.textRenderer, colorTitle, x0, y, text, false);
        int ci = colorIndex(cfg.killFxColor);
        int nameW = this.textRenderer.getWidth(colorNames[ci]);
        context.drawText(this.textRenderer, colorNames[ci], px + pw - 10 - nameW, y, accent, false);
        for (int i = 0; i < KillStyle.PALETTE.length; i++) {
            int sx = swatchX(i);
            int sy = swatchY(i);
            boolean sel = i == ci;
            boolean over = mouseX >= sx && mouseX < sx + SWATCH && mouseY >= sy && mouseY < sy + SWATCH;
            context.fill(sx - 1, sy - 1, sx + SWATCH + 1, sy + SWATCH + 1, sel ? 0xFFFFFFFF : over ? accent : edge);
            drawSwatch(context, i, sx, sy);
            if (sel) {
                context.fill(sx - 2, sy + SWATCH + 2, sx + SWATCH + 2, sy + SWATCH + 3, accent);
            }
        }
        for (int i = 0; i < 4; i++) {
            int sy = sliderY(i);
            context.drawText(this.textRenderer, sliderLabels[i], x0, sy, text, false);
            int vw = this.textRenderer.getWidth(sliderValues[i]);
            context.drawText(this.textRenderer, sliderValues[i], px + pw - 10 - vw, sy, accent, false);
            int tx1 = x0;
            int tx2 = px + pw - 10;
            int tyy = sy + 12;
            float f = (sliderValue(cfg, i) - SLIDER_MIN[i]) / (SLIDER_MAX[i] - SLIDER_MIN[i]);
            int kx = tx1 + (int) ((tx2 - tx1) * f);
            boolean over = dragging == i || mouseX >= tx1 - 3 && mouseX <= tx2 + 3 && mouseY >= tyy - 5 && mouseY <= tyy + 7;
            context.fill(tx1, tyy, tx2, tyy + 3, GuiTheme.mix(card, 0xFF000000, 0.2f));
            context.fill(tx1, tyy, kx, tyy + 3, accent);
            round(context, kx - 3, tyy - 4, kx + 3, tyy + 7, over ? 0xFFFFFFFF : GuiTheme.mix(accent, 0xFFFFFFFF, 0.45f));
        }
        int ry = sliderY(3) + 26;
        int rw = this.textRenderer.getWidth(reset);
        boolean overReset = mouseX >= x0 && mouseX < x0 + rw && mouseY >= ry && mouseY < ry + 10;
        context.drawText(this.textRenderer, reset, x0, ry, overReset ? text : muted, false);
        if (overReset) {
            context.fill(x0, ry + 9, x0 + rw, ry + 10, text);
        }
    }

    private void drawSwatch(DrawContext context, int index, int x, int y) {
        int value = KillStyle.PALETTE[index];
        if (value == KillStyle.STANDARD) {
            // Standard: vier Effekt-Farben im Quadrat
            int h = SWATCH / 2;
            context.fill(x, y, x + h, y + h, 0xFF8B5CF6);
            context.fill(x + h, y, x + SWATCH, y + h, 0xFFFFD23B);
            context.fill(x, y + h, x + h, y + SWATCH, 0xFFB0101C);
            context.fill(x + h, y + h, x + SWATCH, y + SWATCH, 0xFFA8E8FF);
        } else if (value == KillStyle.RAINBOW) {
            int stripe = SWATCH / RAINBOW_STRIPES.length + 1;
            for (int s = 0; s < RAINBOW_STRIPES.length; s++) {
                context.fill(x + s * stripe, y, Math.min(x + SWATCH, x + (s + 1) * stripe), y + SWATCH, 0xFF000000 | RAINBOW_STRIPES[s]);
            }
        } else {
            context.fill(x, y, x + SWATCH, y + SWATCH, 0xFF000000 | value);
        }
    }

    private void button(DrawContext context, int x, int y, int w, Text label, int mouseX, int mouseY, int fill, int hover, int text) {
        boolean over = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + 18;
        round(context, x, y, x + w, y + 18, over ? GuiTheme.mix(fill, 0xFFFFFFFF, 0.15f) : fill);
        int tw = this.textRenderer.getWidth(label);
        context.drawText(this.textRenderer, label, x + (w - tw) / 2, y + 5, text, false);
    }

    /** Rechteck mit abgeschnittenen Ecken (wirkt abgerundet). */
    private static void round(DrawContext context, int x1, int y1, int x2, int y2, int color) {
        if (x2 - x1 < 4 || y2 - y1 < 4) {
            context.fill(x1, y1, x2, y2, color);
            return;
        }
        context.fill(x1 + 2, y1, x2 - 2, y2, color);
        context.fill(x1 + 1, y1 + 1, x1 + 2, y2 - 1, color);
        context.fill(x2 - 2, y1 + 1, x2 - 1, y2 - 1, color);
        context.fill(x1, y1 + 2, x1 + 1, y2 - 2, color);
        context.fill(x2 - 1, y1 + 2, x2, y2 - 2, color);
    }

    // ------------------------------------------------------------------ Aufteilung

    private int swatchesPerRow() {
        return Math.max(1, (pw - 20 + 4) / (SWATCH + 4));
    }

    private int swatchX(int i) {
        return px + 10 + (i % swatchesPerRow()) * (SWATCH + 4);
    }

    private int swatchY(int i) {
        return contentTop - (int) scroll[STYLE] + 13 + (i / swatchesPerRow()) * (SWATCH + 6);
    }

    private int sliderY(int i) {
        return swatchY(KillStyle.PALETTE.length - 1) + SWATCH + 12 + i * 26;
    }

    private float maxScroll(int c) {
        int total;
        if (c == STYLE) {
            int swatchRows = (KillStyle.PALETTE.length + swatchesPerRow() - 1) / swatchesPerRow();
            // Farbe-Zeile, Farbfelder, vier Regler, "Zuruecksetzen"
            total = 13 + swatchRows * (SWATCH + 6) - 6 + 12 + 4 * 26 + 12;
        } else {
            int rows = (keys[c].length + 1) / 2;
            total = rows * (TILE_H + TILE_GAP) - TILE_GAP;
        }
        return Math.max(0, total - (contentBottom - contentTop));
    }

    private static int colorIndex(int value) {
        for (int i = 0; i < KillStyle.PALETTE.length; i++) {
            if (KillStyle.PALETTE[i] == value) {
                return i;
            }
        }
        return 0;
    }

    // ------------------------------------------------------------------ Regler

    private static float sliderValue(ArneStylesConfig cfg, int i) {
        return switch (i) {
            case 0 -> cfg.killFxSize;
            case 1 -> cfg.killSoundVolume;
            case 2 -> cfg.killScreenSize;
            default -> cfg.killScreenOpacity;
        };
    }

    /** Setzt einen Regler (fuer Maus und Demo). Werte werden auf 5-%-Schritte gerundet. */
    public void setSlider(int i, float value) {
        float v = MathHelper.clamp(Math.round(value * 20.0f) / 20.0f, SLIDER_MIN[i], SLIDER_MAX[i]);
        ArneStylesConfig cfg = ConfigManager.get();
        switch (i) {
            case 0 -> cfg.killFxSize = v;
            case 1 -> cfg.killSoundVolume = v;
            case 2 -> cfg.killScreenSize = v;
            default -> cfg.killScreenOpacity = v;
        }
        updateValueText(i);
    }

    private void updateValueText(int i) {
        sliderValues[i] = String.format(Locale.ROOT, "%d %%", Math.round(sliderValue(ConfigManager.get(), i) * 100.0f));
    }

    private void dragTo(int i, double mouseX) {
        int tx1 = px + 10;
        int tx2 = px + pw - 10;
        float f = (float) MathHelper.clamp((mouseX - tx1) / (double) (tx2 - tx1), 0.0, 1.0);
        setSlider(i, SLIDER_MIN[i] + f * (SLIDER_MAX[i] - SLIDER_MIN[i]));
    }

    /** Was ein Regler beim Loslassen vorfuehrt. */
    private void previewSlider(int i) {
        switch (i) {
            case 0 -> preview(WORLD, selected[WORLD]);
            case 1 -> preview(SOUND, selected[SOUND]);
            default -> preview(SCREEN, selected[SCREEN]);
        }
    }

    // ------------------------------------------------------------------ Eingaben

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) {
            return super.mouseClicked(click, doubled);
        }
        double mx = click.x();
        double my = click.y();
        int tabW = (pw - 20) / 4;
        int ty = py + 34;
        if (my >= ty && my < ty + 16 && mx >= px + 10 && mx < px + 10 + tabW * 4) {
            showTab((int) ((mx - px - 10) / tabW));
            return true;
        }
        int bw = (pw - 24) / 2;
        if (my >= footerY && my < footerY + 18) {
            if (mx >= px + 10 && mx < px + 10 + bw) {
                previewAll();
                return true;
            }
            if (mx >= px + 14 + bw && mx < px + 14 + bw * 2) {
                close();
                return true;
            }
        }
        if (my >= contentTop && my < contentBottom && mx >= px && mx < px + pw) {
            if (tab == STYLE) {
                // Regler, Farbfelder und Zuruecksetzen liegen schon um den Scroll-Stand verschoben
                return clickStyle(mx, my);
            }
            int c = tab;
            int y0 = contentTop - (int) scroll[c];
            for (int i = 0; i < keys[c].length; i++) {
                int x = px + 10 + (i % 2) * (tileW + TILE_GAP);
                int y = y0 + (i / 2) * (TILE_H + TILE_GAP);
                if (mx >= x && mx < x + tileW && my >= y && my < y + TILE_H) {
                    select(c, keys[c][i]);
                    return true;
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }

    private boolean clickStyle(double mx, double my) {
        for (int i = 0; i < KillStyle.PALETTE.length; i++) {
            int sx = swatchX(i);
            int sy = swatchY(i);
            if (mx >= sx - 1 && mx < sx + SWATCH + 1 && my >= sy - 1 && my < sy + SWATCH + 1) {
                pickColor(KillStyle.PALETTE[i]);
                return true;
            }
        }
        for (int i = 0; i < 4; i++) {
            int tyy = sliderY(i) + 12;
            if (my >= tyy - 6 && my <= tyy + 8 && mx >= px + 6 && mx <= px + pw - 6) {
                dragging = i;
                dragTo(i, mx);
                return true;
            }
        }
        int ry = sliderY(3) + 26;
        if (my >= ry && my < ry + 10 && mx >= px + 10 && mx < px + 10 + this.textRenderer.getWidth(reset)) {
            ConfigManager.get().killFxColor = KillStyle.STANDARD;
            for (int i = 0; i < 4; i++) {
                setSlider(i, 1.0f);
            }
            preview(WORLD, selected[WORLD]);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (dragging >= 0) {
            dragTo(dragging, click.x());
            return true;
        }
        return super.mouseDragged(click, offsetX, offsetY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (dragging >= 0) {
            previewSlider(dragging);
            dragging = -1;
            return true;
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (mouseX >= px && mouseX < px + pw) {
            scroll[tab] = MathHelper.clamp(scroll[tab] - (float) verticalAmount * 18.0f, 0.0f, maxScroll(tab));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    // ------------------------------------------------------------------ Aktionen (auch fuer die Demo-Aufnahme)

    public void showTab(int t) {
        tab = MathHelper.clamp(t, 0, 3);
    }

    /** Waehlt eine Farbe und zeigt sie gleich am gewaehlten Welt-Effekt. */
    public void pickColor(int value) {
        ConfigManager.get().killFxColor = value;
        preview(WORLD, selected[WORLD]);
    }

    /** Waehlt einen Eintrag und spielt die Vorschau ab. */
    public void select(int column, String key) {
        selected[column] = key;
        switch (column) {
            case WORLD -> ConfigManager.get().killWorldFx = key;
            case SCREEN -> ConfigManager.get().killScreenFx = key;
            default -> ConfigManager.get().killSoundFx = key;
        }
        preview(column, key);
    }

    public void preview(int column, String key) {
        if (this.client == null) {
            return;
        }
        String k = "random".equals(key) ? pickRandom(column) : key;
        switch (column) {
            case WORLD -> {
                if (this.client.player != null && this.client.world != null) {
                    // 7 Bloecke vor und 3 rechts vom Spieler, damit der Effekt neben dem Panel zu sehen ist.
                    double rad = Math.toRadians(this.client.player.getYaw());
                    double x = this.client.player.getX() - Math.sin(rad) * 7.0 - Math.cos(rad) * 3.0;
                    double z = this.client.player.getZ() + Math.cos(rad) * 7.0 - Math.sin(rad) * 3.0;
                    PvpVisuals.playWorld(this.client, this.client.world, k, x, this.client.player.getY(), z);
                }
            }
            case SCREEN -> PvpVisuals.playScreen(k, "Gegner123");
            default -> PvpVisuals.playSound(k);
        }
    }

    private String pickRandom(int column) {
        String[] k = keys[column];
        int first = column == WORLD ? 3 : 2;
        return k[first + (int) (Math.random() * (k.length - first))];
    }

    private void previewAll() {
        for (int c = 0; c < 3; c++) {
            preview(c, selected[c]);
        }
    }

    @Override
    public void close() {
        ConfigManager.save();
        if (this.client != null) {
            this.client.setScreen(parent);
        }
    }
}
