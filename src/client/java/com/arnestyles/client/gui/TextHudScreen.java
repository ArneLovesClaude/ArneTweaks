package com.arnestyles.client.gui;

import com.arnestyles.client.config.ConfigManager;
import com.arnestyles.client.mods.TextHud;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Editor fuer den eigenen HUD-Text: bis zu 8 Zeilen, rechts alle Platzhalter zum Anklicken,
 * unten eine Vorschau mit echten Werten. Aenderungen wirken sofort im HUD.
 */
public final class TextHudScreen extends Screen {
    private static final int FIELD_H = 16;
    private static final int ROW_H = 20;
    private static final int CHIP_H = 12;
    private static final int CHIP_COLS = 3;

    private final @Nullable Screen parent;
    private final List<TextFieldWidget> fields = new ArrayList<>();
    private @Nullable TextFieldWidget lastField;
    /** Platzhalter-Knoepfe vom letzten Bild: x1, y1, x2, y2 pro Platzhalter. */
    private final int[][] chips = new int[TextHud.PLACEHOLDERS.length][4];
    private int left;
    private int fieldW;
    private int right;
    private int rightW;
    private int top;

    public TextHudScreen(@Nullable Screen parent) {
        super(Text.translatable("arnestyles.texthud.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        List<String> old = new ArrayList<>();
        if (fields.isEmpty()) {
            old.addAll(ConfigManager.get().textHudLines);
        } else {
            for (TextFieldWidget field : fields) {
                old.add(field.getText());
            }
        }
        fields.clear();
        int total = Math.min(this.width - 16, 470);
        fieldW = Math.max(140, total * 52 / 100);
        rightW = total - fieldW - 10;
        left = (this.width - total) / 2;
        right = left + fieldW + 10;
        top = 34;
        for (int i = 0; i < TextHud.MAX_LINES; i++) {
            TextFieldWidget field = new TextFieldWidget(this.textRenderer, left, top + i * ROW_H, fieldW, FIELD_H,
                Text.translatable("arnestyles.texthud.line", i + 1));
            field.setMaxLength(TextHud.MAX_LENGTH);
            field.setPlaceholder(Text.translatable("arnestyles.texthud.line", i + 1));
            field.setText(i < old.size() ? old.get(i) : "");
            field.setChangedListener(text -> applyLive());
            fields.add(field);
            addDrawableChild(field);
        }
        lastField = fields.get(0);
        int by = this.height - 26;
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.done"), button -> close())
            .dimensions(this.width / 2 - 104, by, 100, 20)
            .build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("arnestyles.texthud.reset"), button -> {
                for (int i = 0; i < fields.size(); i++) {
                    fields.get(i).setText(i < TextHud.DEFAULT_LINES.size() ? TextHud.DEFAULT_LINES.get(i) : "");
                }
                applyLive();
            })
            .dimensions(this.width / 2 + 4, by, 100, 20)
            .build());
    }

    private List<String> currentLines() {
        List<String> lines = new ArrayList<>(fields.size());
        for (TextFieldWidget field : fields) {
            lines.add(field.getText());
        }
        return lines;
    }

    /** Sofort im HUD zeigen (gespeichert wird beim Schliessen). */
    private void applyLive() {
        ConfigManager.get().textHudLines = TextHud.sanitize(currentLines());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        super.render(context, mouseX, mouseY, deltaTicks);
        if (getFocused() instanceof TextFieldWidget field) {
            lastField = field;
        }
        var theme = GuiTheme.active();
        int text = theme.argb(GuiTheme.Slot.TEXT);
        int muted = theme.argb(GuiTheme.Slot.MUTED);
        int accent = theme.argb(GuiTheme.Slot.ACCENT);
        int card = theme.argb(GuiTheme.Slot.CARD);
        int hover = theme.argb(GuiTheme.Slot.CARD_HOVER);

        context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 8, text);
        context.drawCenteredTextWithShadow(this.textRenderer, Text.translatable("arnestyles.texthud.help"), this.width / 2, 20, muted);

        // Platzhalter rechts
        context.drawTextWithShadow(this.textRenderer, Text.translatable("arnestyles.texthud.placeholders"), right, top - 10, accent);
        int chipW = (rightW - (CHIP_COLS - 1) * 3) / CHIP_COLS;
        String hoveredKey = null;
        for (int i = 0; i < TextHud.PLACEHOLDERS.length; i++) {
            int cx = right + (i % CHIP_COLS) * (chipW + 3);
            int cy = top + (i / CHIP_COLS) * (CHIP_H + 2);
            boolean over = mouseX >= cx && mouseX < cx + chipW && mouseY >= cy && mouseY < cy + CHIP_H;
            context.fill(cx, cy, cx + chipW, cy + CHIP_H, over ? hover : card);
            String label = this.textRenderer.trimToWidth("{" + TextHud.PLACEHOLDERS[i] + "}", chipW - 4);
            context.drawText(this.textRenderer, label, cx + 2, cy + 2, over ? accent : text, false);
            int[] b = chips[i];
            b[0] = cx;
            b[1] = cy;
            b[2] = cx + chipW;
            b[3] = cy + CHIP_H;
            if (over) {
                hoveredKey = TextHud.PLACEHOLDERS[i];
            }
        }

        // Vorschau unter den Zeilen
        int py = top + TextHud.MAX_LINES * ROW_H + 4;
        context.drawTextWithShadow(this.textRenderer, Text.translatable("arnestyles.texthud.preview"), left, py, accent);
        int lineY = py + 12;
        for (TextFieldWidget field : fields) {
            String line = field.getText();
            if (lineY > this.height - 40 || this.client == null) {
                break;
            }
            if (!line.isEmpty()) {
                context.drawText(this.textRenderer, this.textRenderer.trimToWidth(TextHud.preview(this.client, line), fieldW),
                    left, lineY, 0xFFFFFFFF, true);
                lineY += 10;
            }
        }

        if (hoveredKey != null) {
            Text desc = Text.translatable("arnestyles.texthud.ph." + hoveredKey);
            context.drawCenteredTextWithShadow(this.textRenderer, desc, this.width / 2, this.height - 38, text);
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() == 0) {
            for (int i = 0; i < chips.length; i++) {
                int[] b = chips[i];
                if (click.x() >= b[0] && click.x() < b[2] && click.y() >= b[1] && click.y() < b[3]) {
                    TextFieldWidget field = lastField != null ? lastField : fields.get(0);
                    field.write("{" + TextHud.PLACEHOLDERS[i] + "}");
                    setFocused(field);
                    return true;
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public void removed() {
        TextHud.setLines(currentLines());
        super.removed();
    }

    @Override
    public void close() {
        if (this.client != null) {
            this.client.setScreen(parent);
        }
    }
}
