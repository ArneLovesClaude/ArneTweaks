package com.arnestyles.client.gui;

import com.arnestyles.client.ArneKeybinds;
import com.arnestyles.client.config.ArneStylesConfig;
import com.arnestyles.client.config.ConfigManager;
import com.arnestyles.client.mods.ItemStyle;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Liste aller angepassten Items: ansehen, bearbeiten (gleiches Fenster wie mit H) oder entfernen. */
public final class ItemRulesScreen extends Screen {
    private static final int ROW_H = 24;

    private final @Nullable Screen parent;
    private final List<String> keys = new ArrayList<>();
    private final List<ItemStack> stacks = new ArrayList<>();
    private float scroll;
    private int px;
    private int py;
    private int pw;
    private int ph;
    private int listTop;
    private int listBottom;

    public ItemRulesScreen(@Nullable Screen parent) {
        super(Text.translatable("arnestyles.itemrules.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        refresh();
    }

    private void refresh() {
        keys.clear();
        stacks.clear();
        for (Map.Entry<String, ArneStylesConfig.ItemRule> entry : ConfigManager.get().itemRules.entrySet()) {
            Identifier id = Identifier.tryParse(entry.getKey());
            Item item = id == null ? null : Registries.ITEM.getOptionalValue(id).orElse(null);
            if (item != null) {
                keys.add(entry.getKey());
                stacks.add(new ItemStack(item));
            }
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        super.render(context, mouseX, mouseY, deltaTicks);
        if (keys.size() != ConfigManager.get().itemRules.size()) {
            refresh();
        }
        var theme = GuiTheme.active();
        int accent = theme.argb(GuiTheme.Slot.ACCENT);
        int text = theme.argb(GuiTheme.Slot.TEXT);
        int muted = theme.argb(GuiTheme.Slot.MUTED);
        int card = theme.argb(GuiTheme.Slot.CARD);
        int hover = theme.argb(GuiTheme.Slot.CARD_HOVER);
        int edge = theme.argb(GuiTheme.Slot.EDGE);
        int panel = (theme.argb(GuiTheme.Slot.PANEL) & 0xFFFFFF) | 0xF0000000;

        pw = Math.min(300, this.width - 20);
        ph = Math.min(260, this.height - 20);
        px = (this.width - pw) / 2;
        py = (this.height - ph) / 2;
        round(context, px - 1, py - 1, px + pw + 1, py + ph + 1, GuiTheme.mix(edge, accent, 0.25f));
        round(context, px, py, px + pw, py + ph, panel);
        context.drawText(this.textRenderer, this.title, px + 10, py + 9, text, false);
        String keyName = ArneKeybinds.ITEM_EDIT.getBoundKeyLocalizedText().getString().toUpperCase(Locale.ROOT);
        Text hint = Text.translatable("arnestyles.itemrules.hint", keyName);
        context.drawText(this.textRenderer, this.textRenderer.wrapLines(hint, pw - 20).get(0), px + 10, py + 21, muted, false);
        context.fill(px + 10, py + 33, px + pw - 10, py + 34, GuiTheme.mix(edge, 0x00000000, 0.4f));

        listTop = py + 38;
        listBottom = py + ph - 30;
        scroll = MathHelper.clamp(scroll, 0.0f, maxScroll());
        boolean overlay = ItemEditOverlay.isOpenOn(this);
        int mx = overlay ? -1 : mouseX;
        int my = overlay ? -1 : mouseY;
        if (keys.isEmpty()) {
            Text empty = Text.translatable("arnestyles.itemrules.empty");
            context.drawText(this.textRenderer, empty, px + (pw - this.textRenderer.getWidth(empty)) / 2, listTop + 30, muted, false);
        }
        context.enableScissor(px, listTop, px + pw, listBottom);
        for (int i = 0; i < keys.size(); i++) {
            int y = listTop + i * ROW_H - (int) scroll;
            if (y + ROW_H < listTop || y > listBottom) {
                continue;
            }
            ArneStylesConfig.ItemRule rule = ConfigManager.get().itemRules.get(keys.get(i));
            if (rule == null) {
                continue;
            }
            ItemStack stack = stacks.get(i);
            boolean over = mx >= px + 8 && mx < px + pw - 8 && my >= y && my < y + ROW_H - 2 && my >= listTop && my < listBottom;
            round(context, px + 8, y, px + pw - 8, y + ROW_H - 2, over ? hover : card);
            if (rule.highlight != ItemStyle.STANDARD) {
                ItemStyle.drawHighlight(context, ItemStyle.resolve(rule.highlight, i * 0.3f), px + 13, y + 3);
            }
            context.drawItem(stack, px + 13, y + 3);
            Text name = stack.getFormattedName();
            if (rule.name != ItemStyle.STANDARD) {
                context.drawText(this.textRenderer, Text.literal(name.getString()), px + 36, y + 3, 0xFF000000 | ItemStyle.resolve(rule.name, i * 0.3f), true);
            } else {
                context.drawText(this.textRenderer, name, px + 36, y + 3, 0xFFFFFFFF, true);
            }
            context.drawText(this.textRenderer, keys.get(i), px + 36, y + 12, muted, false);
            // Entfernen
            int rx = px + pw - 26;
            boolean overRemove = mx >= rx && mx < rx + 14 && my >= y + 4 && my < y + 18;
            round(context, rx, y + 4, rx + 14, y + 18, overRemove ? 0xFFE05555 : GuiTheme.mix(card, 0xFF000000, 0.3f));
            context.drawText(this.textRenderer, "×", rx + 4, y + 7, overRemove ? 0xFFFFFFFF : muted, false);
        }
        context.disableScissor();

        // Fertig
        Text done = Text.translatable("arnestyles.itemedit.done");
        int bx = px + pw - 70;
        int by = py + ph - 24;
        boolean overDone = mx >= bx && mx < bx + 60 && my >= by && my < by + 18;
        int fill = GuiTheme.mix(card, accent, 0.6f);
        round(context, bx, by, bx + 60, by + 18, overDone ? GuiTheme.mix(fill, 0xFFFFFFFF, 0.15f) : fill);
        context.drawText(this.textRenderer, done, bx + (60 - this.textRenderer.getWidth(done)) / 2, by + 5, text, false);

        if (overlay) {
            ItemEditOverlay.render(context, this.width, this.height, mouseX, mouseY);
        }
    }

    private float maxScroll() {
        return Math.max(0, keys.size() * ROW_H - (listBottom - listTop));
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (ItemEditOverlay.isOpenOn(this)) {
            ItemEditOverlay.click(click.x(), click.y(), click.button());
            return true;
        }
        if (click.button() != 0) {
            return super.mouseClicked(click, doubled);
        }
        double mx = click.x();
        double my = click.y();
        int bx = px + pw - 70;
        int by = py + ph - 24;
        if (mx >= bx && mx < bx + 60 && my >= by && my < by + 18) {
            close();
            return true;
        }
        if (my >= listTop && my < listBottom) {
            for (int i = 0; i < keys.size(); i++) {
                int y = listTop + i * ROW_H - (int) scroll;
                if (my < y || my >= y + ROW_H - 2 || mx < px + 8 || mx >= px + pw - 8) {
                    continue;
                }
                int rx = px + pw - 26;
                if (mx >= rx && mx < rx + 14 && my >= y + 4 && my < y + 18) {
                    ItemStyle.remove(keys.get(i));
                    refresh();
                } else {
                    ItemEditOverlay.open(this, stacks.get(i));
                }
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (!ItemEditOverlay.isOpenOn(this)) {
            scroll = MathHelper.clamp(scroll - (float) verticalAmount * 14.0f, 0.0f, maxScroll());
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (ItemEditOverlay.isOpenOn(this)) {
            return ItemEditOverlay.key(input);
        }
        return super.keyPressed(input);
    }

    @Override
    public void removed() {
        if (ItemEditOverlay.isOpenOn(this)) {
            ItemEditOverlay.close();
        }
    }

    @Override
    public void close() {
        if (this.client != null) {
            this.client.setScreen(parent);
        }
    }

    private static void round(DrawContext context, int x1, int y1, int x2, int y2, int color) {
        context.fill(x1 + 2, y1, x2 - 2, y2, color);
        context.fill(x1 + 1, y1 + 1, x1 + 2, y2 - 1, color);
        context.fill(x2 - 2, y1 + 1, x2 - 1, y2 - 1, color);
        context.fill(x1, y1 + 2, x1 + 1, y2 - 2, color);
        context.fill(x2 - 1, y1 + 2, x2, y2 - 2, color);
    }
}
