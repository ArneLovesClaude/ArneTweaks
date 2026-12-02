package com.arnestyles.client.mods;

import com.arnestyles.client.config.ArneStylesConfig;
import com.arnestyles.client.config.ConfigManager;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.CharacterVisitor;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Tooltip- und Inventar-Anpassung:
 * - eigene Namensfarbe pro Item-Sorte (z. B. Totem rot statt gelb)
 * - Hervorheben von Item-Sorten im Inventar, in Kisten und in der Hotbar
 * - eigene Tooltip-Box (Farben, Deckkraft, Rahmen in Namensfarbe) und Item-ID
 *
 * Nur clientseitig: Andere Spieler sehen davon nichts.
 */
public final class ItemStyle {
    public static final int STANDARD = -1;
    public static final int RAINBOW = -2;

    /** Farben im Item-Fenster: Standard/Aus, 11 Farben, Regenbogen. */
    public static final int[] PALETTE = {
        STANDARD, 0xFFFFFF, 0xFF5555, 0xFFAA00, 0xFFE14D, 0x55FF55, 0x3DFFD0, 0x55FFFF, 0x5599FF, 0xAA66FF, 0xFF66D9, 0xAAAAAA, RAINBOW
    };

    /** Dunkle Farben fuer den Tooltip-Hintergrund. */
    public static final int[] BG_COLORS = {0x100C1C, 0x000000, 0x1A1030, 0x0E1A2E, 0x0F2018, 0x2A0F12, 0x1E1E1E, 0x2B2B3A, 0xF0F0F0};

    /** Rahmenfarbe fuer die gerade gezeichnete Box (aus der ersten Tooltip-Zeile), -1 = keine. */
    public static int frameRgb = -1;

    private static final IdentityHashMap<Item, ArneStylesConfig.ItemRule> CACHE = new IdentityHashMap<>();
    private static @Nullable Map<String, ArneStylesConfig.ItemRule> cachedSource;
    private static int cachedVersion = -1;
    private static int version;

    /** Erste Farbe einer Zeile suchen, ohne bei jedem Bild etwas neu anzulegen. */
    private static int foundRgb;
    private static final CharacterVisitor FIRST_COLOR = (index, style, codePoint) -> {
        TextColor color = style.getColor();
        if (color != null) {
            foundRgb = color.getRgb();
            return false;
        }
        return true;
    };

    private ItemStyle() {
    }

    public static void register() {
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
            ArneStylesConfig config = ConfigManager.get();
            if (!config.modEnabled || lines.isEmpty()) {
                return;
            }
            ArneStylesConfig.ItemRule rule = rule(stack.getItem());
            if (rule != null && rule.name != STANDARD) {
                Text first = lines.get(0);
                Style style = first.getStyle().withColor(resolve(rule.name, 0.0f));
                lines.set(0, Text.literal(first.getString()).setStyle(style));
            }
            if (config.tooltipItemId && !type.isAdvanced()) {
                lines.add(Text.literal(Registries.ITEM.getId(stack.getItem()).toString()).formatted(Formatting.DARK_GRAY));
                int components = stack.getComponents().size();
                if (components > 0) {
                    lines.add(Text.translatable("item.components", components).formatted(Formatting.DARK_GRAY));
                }
            }
        });
    }

    /** Regel fuer eine Item-Sorte oder null. Schnell genug fuer jeden Slot in jedem Bild. */
    public static ArneStylesConfig.@Nullable ItemRule rule(Item item) {
        Map<String, ArneStylesConfig.ItemRule> rules = ConfigManager.get().itemRules;
        if (rules != cachedSource || version != cachedVersion) {
            rebuild(rules);
        }
        return CACHE.get(item);
    }

    private static void rebuild(Map<String, ArneStylesConfig.ItemRule> rules) {
        CACHE.clear();
        cachedSource = rules;
        cachedVersion = version;
        if (rules == null) {
            return;
        }
        for (Map.Entry<String, ArneStylesConfig.ItemRule> entry : rules.entrySet()) {
            Identifier id = Identifier.tryParse(entry.getKey());
            if (id != null && entry.getValue() != null) {
                Registries.ITEM.getOptionalValue(id).ifPresent(item -> CACHE.put(item, entry.getValue()));
            }
        }
    }

    public static String key(Item item) {
        return Registries.ITEM.getId(item).toString();
    }

    /** Regel zum Bearbeiten holen (legt sie bei Bedarf an). Danach {@link #changed} aufrufen. */
    public static ArneStylesConfig.ItemRule edit(Item item) {
        return ConfigManager.get().itemRules.computeIfAbsent(key(item), k -> new ArneStylesConfig.ItemRule());
    }

    /** Nach einer Aenderung: leere Regeln entfernen, Cache erneuern, speichern. */
    public static void changed() {
        ConfigManager.get().itemRules.values().removeIf(ArneStylesConfig.ItemRule::isEmpty);
        version++;
        ConfigManager.save();
    }

    public static void remove(String key) {
        ConfigManager.get().itemRules.remove(key);
        changed();
    }

    /** Farbwert in RGB umrechnen (Regenbogen laeuft mit der Zeit). */
    public static int resolve(int value, float phase) {
        return value == RAINBOW ? KillStyle.rainbow(phase) : value & 0xFFFFFF;
    }

    /** Hervorhebung hinter einem Item zeichnen (16x16 an x/y). */
    public static void drawHighlight(DrawContext context, ItemStack stack, int x, int y) {
        if (stack.isEmpty() || !ConfigManager.get().modEnabled) {
            return;
        }
        ArneStylesConfig.ItemRule rule = rule(stack.getItem());
        if (rule == null || rule.highlight == STANDARD) {
            return;
        }
        drawHighlight(context, resolve(rule.highlight, (x + y) * 0.02f), x, y);
    }

    public static void drawHighlight(DrawContext context, int rgb, int x, int y) {
        context.fillGradient(x, y, x + 16, y + 16, 0x78000000 | rgb, 0x30000000 | rgb);
        int edge = 0xD0000000 | rgb;
        context.fill(x, y, x + 16, y + 1, edge);
        context.fill(x, y + 15, x + 16, y + 16, edge);
        context.fill(x, y + 1, x + 1, y + 15, edge);
        context.fill(x + 15, y + 1, x + 16, y + 15, edge);
    }

    /** Erste Farbe der ersten Tooltip-Zeile, -1 wenn keine. */
    public static int firstColor(OrderedText text) {
        foundRgb = -1;
        text.accept(FIRST_COLOR);
        return foundRgb;
    }

    /** Eigene Tooltip-Box zeichnen (statt Hintergrund- und Rahmen-Textur). Gleiche Masse wie Vanilla. */
    public static void drawBox(DrawContext context, int x, int y, int width, int height) {
        ArneStylesConfig config = ConfigManager.get();
        int x1 = x - 3;
        int y1 = y - 3;
        int x2 = x + width + 3;
        int y2 = y + height + 3;
        int alpha = Math.round(config.tooltipOpacity * 255.0f) << 24;
        int bg = alpha | config.tooltipBgRgb;
        context.fill(x1 + 1, y1 - 1, x2 - 1, y1, bg);
        context.fill(x1 + 1, y2, x2 - 1, y2 + 1, bg);
        context.fill(x1 - 1, y1 + 1, x1, y2 - 1, bg);
        context.fill(x2, y1 + 1, x2 + 1, y2 - 1, bg);
        context.fill(x1, y1, x2, y2, bg);

        int border = config.tooltipBorderName && frameRgb != -1 ? frameRgb : config.tooltipBorderRgb;
        int borderAlpha = Math.round(Math.max(0.6f, config.tooltipOpacity) * 255.0f) << 24;
        int top = borderAlpha | border;
        int bottom = (borderAlpha & 0xFF000000) | ((border & 0xFEFEFE) >> 1);
        context.fillGradient(x1, y1 + 1, x1 + 1, y2 - 1, top, bottom);
        context.fillGradient(x2 - 1, y1 + 1, x2, y2 - 1, top, bottom);
        context.fill(x1, y1, x2, y1 + 1, top);
        context.fill(x1, y2 - 1, x2, y2, bottom);
    }
}
