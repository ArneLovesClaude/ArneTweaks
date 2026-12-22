package com.arnestyles.client.gui;

import com.arnestyles.client.config.ArneStylesConfig;
import com.arnestyles.client.config.ConfigManager;
import com.arnestyles.client.essentials.SettingSlider;
import com.arnestyles.client.mods.ModSetting;
import com.arnestyles.client.mods.PvpVisuals;
import com.arnestyles.client.mods.WorldVisuals;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Styles-Menue, Mods-Seite: Gruppen, Reiter, Suche, Schalter, Regler und Farben der Mods.
 * Teil von {@link StylesScreen}; aufgeteilt, damit die Datei uebersichtlich bleibt.
 */
abstract class StylesModsPage extends StylesImportPage {
    /** "Nur in einer Welt"-Hinweis fuer den HUD-Editor auf der Mods-Seite. */
    private boolean hudEditorHint;
    @Nullable String presetMessage;
    int presetMessageColor;
    ModSetting.@Nullable Toggle inspectToggle;
    @Nullable SettingSlider inspectSlider;

    /** HUD-Editor oeffnen. Geht nur in einer Welt, weil das HUD sonst nicht gezeichnet wird. */
    volatile boolean exporting;

    /** Aktuelles Setup als Texture-Pack (.zip) in den resourcepacks-Ordner legen und den Ordner oeffnen. */
    void exportPack() {
        if (exporting || this.client == null) {
            return;
        }
        exporting = true;
        java.nio.file.Path dir = this.client.getResourcePackDir();
        java.util.concurrent.CompletableFuture.runAsync(() -> {
            try {
                java.nio.file.Path out = com.arnestyles.client.style.PackExporter.export(dir);
                presetMessage = Text.translatable("arnestyles.export.done", out.getFileName().toString()).getString();
                presetMessageColor = C_OK;
                Util.getOperatingSystem().open(dir);
            } catch (java.io.IOException | RuntimeException e) {
                presetMessage = Text.translatable("arnestyles.export.failed", String.valueOf(e.getMessage())).getString();
                presetMessageColor = C_DANGER;
            } finally {
                exporting = false;
            }
        });
    }

    private void openHandEditor() {
        if (this.client == null) {
            return;
        }
        if (this.client.world == null) {
            hudEditorHint = true;
            return;
        }
        openChild(new HandEditorScreen(this));
    }

    /** Was eine Aktions-Zeile im Mods-Menue beim Klick tut. */
    private Runnable actionFor(String action) {
        return switch (action) {
            case "arnestyles.mod.hand_editor" -> this::openHandEditor;
            case "arnestyles.mod.customhud_editor" -> () -> com.arnestyles.client.mods.CustomHudBridge.openEditor(this);
            case "arnestyles.mod.customhud_folder" -> com.arnestyles.client.mods.CustomHudBridge::openProfileFolder;
            case "arnestyles.mod.crosshair_editor" -> () -> openChild(new CrosshairEditorScreen(this));
            case "arnestyles.mod.kill_effects_menu" -> () -> openChild(new KillEffectsScreen(this));
            case "arnestyles.mod.item_rules" -> () -> openChild(new ItemRulesScreen(this));
            case "arnestyles.mod.text_hud_editor" -> () -> openChild(new TextHudScreen(this));
            case "arnestyles.mod.cape_folder" -> () -> {
                try {
                    java.nio.file.Files.createDirectories(com.arnestyles.client.mods.CustomCape.dir());
                } catch (java.io.IOException ignored) {
                    // Ordner gibt es dann eben nicht; Minecraft zeigt beim Oeffnen nichts an
                }
                net.minecraft.util.Util.getOperatingSystem().open(com.arnestyles.client.mods.CustomCape.dir());
                com.arnestyles.client.mods.CustomCape.requestReload();
            };
            case "arnestyles.mod.hud_editor" -> () -> {
                com.arnestyles.client.mods.HudLayout.showVanilla = false;
                openHudEditor();
            };
            case "arnestyles.mod.vanilla_hud_editor" -> () -> {
                com.arnestyles.client.mods.HudLayout.showVanilla = true;
                openHudEditor();
            };
            case "arnestyles.mod.show_intro" -> () -> openChild(new IntroScreen(this));
            case "arnestyles.mod.spotify_keys" -> () -> {
                if (this.client != null) {
                    openChild(new net.minecraft.client.gui.screen.option.KeybindsScreen(this, this.client.options));
                }
            };
            default -> this::openHudEditor;
        };
    }

    private void openHudEditor() {
        if (this.client == null) {
            return;
        }
        if (this.client.world == null) {
            hudEditorHint = true;
            return;
        }
        this.client.setScreen(new HudEditorScreen(this));
    }
    /** Mods-Seite mit Reitern oder Kacheln: gewaehlte Oberkategorie. */
    private static String modTab = "hud";
    /** Anzahl Zeilen der Mods-Seite beim letzten Zeichnen (zum Scrollen). */
    int modLineCount;
    /** Suche und Filter der Mods-Seite (0 = alle, 1 = an, 2 = aus). */
    final StringBuilder modSearch = new StringBuilder();
    int modFilter;
    /** Ueberschrift des Blocks, dessen Reset einmal angeklickt wurde. */
    private @Nullable String blockResetArmed;
    /** Farbe, deren Hex-Wert gerade eingetippt wird. */
    @Nullable String hexEditKey;
    final StringBuilder hexBuffer = new StringBuilder();

    // ---- Mods ----

    @Override
    void openMods() {
        modsOpen = true;
        themesOpen = false;
        importOpen = false;
        presetsOpen = false;
        shadersOpen = false;
        cardScroll = 0;
    }

    /**
     * Eine Zeile der Mods-Seite: Ueberschrift, Schalter, Regler oder Farbauswahl.
     * blockedBy: ID einer einzelnen Mod mit derselben Funktion (nur bei Ueberschriften).
     */
    record ModRow(@Nullable String section, ModSetting.@Nullable Toggle toggle, @Nullable SettingSlider slider, boolean color,
                          @Nullable String blockedBy, @Nullable String action) {
        ModRow(@Nullable String section, ModSetting.@Nullable Toggle toggle, @Nullable SettingSlider slider, boolean color, @Nullable String blockedBy) {
            this(section, toggle, slider, color, blockedBy, null);
        }

        static ModRow section(String key, @Nullable String blockedBy) {
            return new ModRow(key, null, null, false, blockedBy);
        }

        static ModRow toggle(ModSetting.Toggle toggle) {
            return new ModRow(null, toggle, null, false, null);
        }

        static ModRow slider(SettingSlider slider) {
            return new ModRow(null, null, slider, false, null);
        }

        /** Zeile, die beim Anklicken etwas oeffnet (z. B. den HUD-Editor). */
        static ModRow action(String key) {
            return new ModRow(null, null, null, false, null, key);
        }
    }

    /** Oberkategorie der Mods-Seite: per Linksklick auf- und zuklappbar, darin die einzelnen Mods. */
    record ModGroup(String key, List<ModRow> rows) {
        ModGroup {
            // CustomHud ist nicht mehr in ArneTweaks enthalten: seine Zeilen nur zeigen, wenn es selbst installiert ist
            if (!com.arnestyles.client.mods.CustomHudBridge.loaded()) {
                rows = rows.stream().filter(row -> !isCustomHudRow(row)).toList();
            }
        }

        private static boolean isCustomHudRow(ModRow row) {
            return "arnestyles.mod.section.customhud".equals(row.section())
                || row.toggle() == ModSetting.Toggle.CUSTOMHUD_ON
                || (row.action() != null && row.action().startsWith("arnestyles.mod.customhud_"));
        }

        /** Anzahl Mods (Ueberschriften) in der Gruppe. */
        int mods() {
            return (int) rows.stream().filter(row -> row.section() != null).count();
        }

        /** Wie viele Schalter in der Gruppe an sind. */
        int activeToggles() {
            return (int) rows.stream().filter(row -> row.toggle() != null && row.toggle().value()).count();
        }
    }

    private static final String GROUP_ROW = "group:";
    private static final String POP_SOUND_ROW = "pop_sound";
    /** Aufgeklappte Oberkategorien (bleibt so, solange das Spiel laeuft). */
    private static final java.util.Set<String> OPEN_MOD_GROUPS = new java.util.HashSet<>();

    /** Fuer den Selbsttest: alle Oberkategorien auf- oder zuklappen. */
    public static void setAllModGroupsOpen(boolean open) {
        OPEN_MOD_GROUPS.clear();
        if (open) {
            modGroups().forEach(group -> OPEN_MOD_GROUPS.add(group.key()));
        }
    }

    /** Fuer den Selbsttest: eine Oberkategorie aufklappen. */
    public static void openModGroup(String key) {
        OPEN_MOD_GROUPS.add(key);
    }

    private static List<ModGroup> modGroups() {
        return List.of(
            new ModGroup("hud", List.of(
                ModRow.section("arnestyles.mod.section.hud_editor", null),
                ModRow.action("arnestyles.mod.hud_editor"),
                ModRow.action("arnestyles.mod.hand_editor"),
                ModRow.section("arnestyles.mod.section.vanilla_hud", null),
                ModRow.action("arnestyles.mod.vanilla_hud_editor"),
                ModRow.toggle(ModSetting.Toggle.SCOREBOARD_HIDE),
                ModRow.toggle(ModSetting.Toggle.SCOREBOARD_HIDE_NUMBERS),
                ModRow.toggle(ModSetting.Toggle.SCOREBOARD_SHADOW),
                ModRow.slider(ModSetting.Slider.SCOREBOARD_BG_OPACITY),
                ModRow.toggle(ModSetting.Toggle.BOSSBAR_HIDE),
                ModRow.toggle(ModSetting.Toggle.HELD_ITEM_NAME_HIDE),
                ModRow.toggle(ModSetting.Toggle.EFFECT_ICONS_HIDE),
                ModRow.section("arnestyles.mod.section.hotbar", null),
                ModRow.toggle(ModSetting.Toggle.HOTBAR_SMOOTH),
                new ModRow(null, null, null, true, null, "hotbar_select_color"),
                ModRow.slider(ModSetting.Slider.HOTBAR_OPACITY),
                ModRow.section("arnestyles.mod.section.hud_style", null),
                new ModRow(null, null, null, true, null, "hud_text_color"),
                new ModRow(null, null, null, true, null, "hud_bg_color"),
                ModRow.slider(ModSetting.Slider.HUD_BG_OPACITY),
                ModRow.toggle(ModSetting.Toggle.HUD_TEXT_SHADOW),
                ModRow.toggle(ModSetting.Toggle.HUD_BORDER),
                new ModRow(null, null, null, true, null, "hud_border_color"),
                new ModRow(null, null, null, true, null, "hud_accent_color"),
                ModRow.section("arnestyles.mod.section.info_hud", null),
                ModRow.toggle(ModSetting.Toggle.KEYSTROKES),
                ModRow.toggle(ModSetting.Toggle.KEYSTROKES_CPS),
                ModRow.toggle(ModSetting.Toggle.KEYSTROKES_MOUSE),
                ModRow.toggle(ModSetting.Toggle.KEYSTROKES_SPACE),
                ModRow.toggle(ModSetting.Toggle.CPS_HUD),
                ModRow.toggle(ModSetting.Toggle.FPS_HUD),
                ModRow.toggle(ModSetting.Toggle.PING_HUD),
                ModRow.toggle(ModSetting.Toggle.COORDS_HUD),
                ModRow.toggle(ModSetting.Toggle.COORDS_DIRECTION),
                ModRow.section("arnestyles.mod.section.extra_hud", null),
                ModRow.toggle(ModSetting.Toggle.CLOCK_HUD),
                ModRow.toggle(ModSetting.Toggle.CLOCK_SECONDS),
                ModRow.toggle(ModSetting.Toggle.CLOCK_12H),
                ModRow.toggle(ModSetting.Toggle.CLOCK_DATE),
                ModRow.toggle(ModSetting.Toggle.CLOCK_YEAR),
                ModRow.toggle(ModSetting.Toggle.ELYTRA_HUD),
                ModRow.toggle(ModSetting.Toggle.ELYTRA_ONLY_FLYING),
                ModRow.toggle(ModSetting.Toggle.ELYTRA_KMH),
                ModRow.toggle(ModSetting.Toggle.SERVER_HUD),
                ModRow.toggle(ModSetting.Toggle.DAY_HUD),
                ModRow.toggle(ModSetting.Toggle.DAY_TIME),
                ModRow.section("arnestyles.mod.section.pvp_hud", null),
                ModRow.toggle(ModSetting.Toggle.COMBO_HUD),
                ModRow.slider(ModSetting.Slider.COMBO_TIMEOUT),
                ModRow.toggle(ModSetting.Toggle.PEARL_COOLDOWN),
                ModRow.toggle(ModSetting.Toggle.ARMOR_WARNING),
                ModRow.slider(ModSetting.Slider.ARMOR_WARNING_PERCENT),
                ModRow.toggle(ModSetting.Toggle.ARMOR_WARNING_SOUND),
                ModRow.toggle(ModSetting.Toggle.TARGET_HUD),
                ModRow.section("arnestyles.mod.section.item_counter", null),
                ModRow.toggle(ModSetting.Toggle.ITEM_COUNTER),
                ModRow.toggle(ModSetting.Toggle.ITEM_COUNTER_VERTICAL),
                ModRow.toggle(ModSetting.Toggle.ITEM_COUNTER_HIDE_ZERO),
                ModRow.slider(ModSetting.Slider.ITEM_COUNTER_WARN),
                new ModRow(null, null, null, true, null, "item_counter_warn_color"),
                ModRow.toggle(ModSetting.Toggle.COUNT_TOTEM),
                ModRow.toggle(ModSetting.Toggle.COUNT_PEARL),
                ModRow.toggle(ModSetting.Toggle.COUNT_CRYSTAL),
                ModRow.toggle(ModSetting.Toggle.COUNT_OBSIDIAN),
                ModRow.toggle(ModSetting.Toggle.COUNT_ANCHOR),
                ModRow.toggle(ModSetting.Toggle.COUNT_GLOWSTONE),
                ModRow.toggle(ModSetting.Toggle.COUNT_GAPPLE),
                ModRow.toggle(ModSetting.Toggle.COUNT_XP),
                ModRow.toggle(ModSetting.Toggle.COUNT_ARROW),
                ModRow.toggle(ModSetting.Toggle.COUNT_COBWEB),
                ModRow.toggle(ModSetting.Toggle.COUNT_WIND_CHARGE),
                ModRow.toggle(ModSetting.Toggle.COUNT_SPLASH),
                ModRow.section("arnestyles.mod.section.tab_list", null),
                ModRow.toggle(ModSetting.Toggle.TAB_PING),
                ModRow.toggle(ModSetting.Toggle.TAB_PING_COLORS),
                ModRow.toggle(ModSetting.Toggle.TAB_PING_SUFFIX),
                ModRow.slider(ModSetting.Slider.TAB_PING_GOOD),
                ModRow.slider(ModSetting.Slider.TAB_PING_BAD),
                ModRow.section("arnestyles.mod.section.spotify", null),
                ModRow.toggle(ModSetting.Toggle.SPOTIFY_HUD),
                ModRow.slider(ModSetting.Slider.SPOTIFY_MODE),
                ModRow.toggle(ModSetting.Toggle.SPOTIFY_COVER),
                ModRow.slider(ModSetting.Slider.SPOTIFY_WIDTH),
                ModRow.toggle(ModSetting.Toggle.SPOTIFY_LYRICS),
                ModRow.slider(ModSetting.Slider.SPOTIFY_OFFSET),
                ModRow.toggle(ModSetting.Toggle.SPOTIFY_HIDE_PAUSED),
                ModRow.toggle(ModSetting.Toggle.SPOTIFY_ANY_PLAYER),
                ModRow.action("arnestyles.mod.spotify_keys"),
                new ModRow(null, null, null, true, null, "spotify_accent"),
                ModRow.slider(ModSetting.Slider.SPOTIFY_BG_OPACITY),
                ModRow.toggle(ModSetting.Toggle.SPOTIFY_SHADOW),
                ModRow.section("arnestyles.mod.section.text_hud", null),
                ModRow.toggle(ModSetting.Toggle.TEXT_HUD),
                ModRow.action("arnestyles.mod.text_hud_editor"),
                ModRow.section("arnestyles.mod.section.customhud", null),
                ModRow.toggle(ModSetting.Toggle.CUSTOMHUD_ON),
                ModRow.action("arnestyles.mod.customhud_editor"),
                ModRow.action("arnestyles.mod.customhud_folder"),
                ModRow.section("arnestyles.mod.section.totem_counter", ModSetting.TOTEM_COUNTER_MOD),
                ModRow.toggle(ModSetting.Toggle.TOTEM_COUNTER),
                ModRow.toggle(ModSetting.Toggle.TOTEM_COUNTER_HUD),
                ModRow.section("arnestyles.mod.section.armor_hud", ModSetting.ARMOR_HUD_MOD),
                ModRow.toggle(ModSetting.Toggle.ARMOR_HUD),
                ModRow.toggle(ModSetting.Toggle.ARMOR_HUD_RIGHT),
                ModRow.toggle(ModSetting.Toggle.ARMOR_HUD_PERCENT),
                ModRow.section("arnestyles.mod.section.effect_timer", ModSetting.EFFECT_TIMER_MOD),
                ModRow.toggle(ModSetting.Toggle.EFFECT_TIMER),
                ModRow.toggle(ModSetting.Toggle.EFFECT_TIMER_LEVEL),
                ModRow.section("arnestyles.mod.section.appleskin", ModSetting.APPLESKIN_MOD),
                ModRow.toggle(ModSetting.Toggle.APPLESKIN_SATURATION),
                ModRow.toggle(ModSetting.Toggle.APPLESKIN_PREVIEW),
                ModRow.toggle(ModSetting.Toggle.APPLESKIN_HEALTH),
                ModRow.toggle(ModSetting.Toggle.APPLESKIN_TOOLTIP)
            )),
            new ModGroup("pvp", List.of(
                ModRow.section("arnestyles.mod.section.crosshair", null),
                ModRow.toggle(ModSetting.Toggle.CUSTOM_CROSSHAIR),
                ModRow.action("arnestyles.mod.crosshair_editor"),
                new ModRow(null, null, null, true, null, "crosshair_color"),
                ModRow.slider(ModSetting.Slider.CROSSHAIR_OPACITY),
                ModRow.slider(ModSetting.Slider.CROSSHAIR_SCALE),
                ModRow.toggle(ModSetting.Toggle.CROSSHAIR_OUTLINE),
                new ModRow(null, null, null, true, null, "crosshair_outline_color"),
                ModRow.section("arnestyles.mod.section.cooldown", null),
                ModRow.toggle(ModSetting.Toggle.COOLDOWN_INDICATOR),
                ModRow.slider(ModSetting.Slider.COOLDOWN_STYLE),
                new ModRow(null, null, null, true, null, "cooldown_color"),
                ModRow.section("arnestyles.mod.section.pvp_visuals", null),
                ModRow.toggle(ModSetting.Toggle.HIT_COLOR),
                new ModRow(null, null, null, true, null, "hit_color"),
                ModRow.toggle(ModSetting.Toggle.CROSSHAIR_TARGET),
                new ModRow(null, null, null, true, null, "crosshair_target_color"),
                ModRow.toggle(ModSetting.Toggle.HIT_CRITS),
                ModRow.toggle(ModSetting.Toggle.HIT_SHARPNESS),
                ModRow.slider(ModSetting.Slider.HIT_PARTICLES),
                ModRow.slider(ModSetting.Slider.PLAYER_FIRE),
                ModRow.section("arnestyles.mod.section.damage_numbers", null),
                ModRow.toggle(ModSetting.Toggle.DAMAGE_NUMBERS),
                ModRow.toggle(ModSetting.Toggle.DAMAGE_NUMBERS_HEAL),
                ModRow.toggle(ModSetting.Toggle.DAMAGE_NUMBERS_HEARTS),
                ModRow.slider(ModSetting.Slider.DAMAGE_NUMBERS_SIZE),
                ModRow.slider(ModSetting.Slider.DAMAGE_NUMBERS_TIME),
                new ModRow(null, null, null, true, null, "damage_number_color"),
                new ModRow(null, null, null, true, null, "damage_heal_color"),
                ModRow.section("arnestyles.mod.section.crystal", null),
                ModRow.slider(ModSetting.Slider.CRYSTAL_SIZE),
                ModRow.slider(ModSetting.Slider.CRYSTAL_SPEED),
                ModRow.toggle(ModSetting.Toggle.CRYSTAL_BOUNCE),
                ModRow.section("arnestyles.mod.section.kill_effects", null),
                ModRow.toggle(ModSetting.Toggle.KILL_EFFECTS),
                ModRow.toggle(ModSetting.Toggle.KILL_ONLY_PLAYERS),
                ModRow.action("arnestyles.mod.kill_effects_menu"),
                ModRow.section("arnestyles.mod.section.totem_pop", null),
                ModRow.action(POP_SOUND_ROW),
                ModRow.slider(ModSetting.Slider.TOTEM_POP_VOLUME),
                ModRow.slider(ModSetting.Slider.TOTEM_POP_PITCH),
                ModRow.slider(ModSetting.Slider.TOTEM_POP_STYLE),
                ModRow.slider(ModSetting.Slider.TOTEM_POP_SPEED),
                ModRow.slider(ModSetting.Slider.TOTEM_PARTICLE_COLOR),
                ModRow.section("arnestyles.mod.section.hitboxes", ModSetting.COMBAT_HITBOXES_MOD),
                ModRow.toggle(ModSetting.Toggle.HITBOXES),
                new ModRow(null, null, null, true, null, "hitbox_color"),
                ModRow.toggle(ModSetting.Toggle.HITBOX_TARGET_COLOR),
                new ModRow(null, null, null, true, null, "hitbox_target_color"),
                ModRow.toggle(ModSetting.Toggle.HITBOX_HURT_COLOR),
                new ModRow(null, null, null, true, null, "hitbox_hurt_color"),
                ModRow.toggle(ModSetting.Toggle.HITBOX_EYES),
                new ModRow(null, null, null, true, null, "hitbox_eye_color"),
                ModRow.toggle(ModSetting.Toggle.HITBOX_LOOK),
                ModRow.toggle(ModSetting.Toggle.HITBOX_LOOK_ARROW),
                new ModRow(null, null, null, true, null, "hitbox_look_color"),
                ModRow.slider(ModSetting.Slider.HITBOX_WIDTH),
                ModRow.slider(ModSetting.Slider.HITBOX_FAR_WIDTH),
                ModRow.slider(ModSetting.Slider.HITBOX_FAR_DISTANCE),
                ModRow.toggle(ModSetting.Toggle.HITBOX_OUTLINE),
                new ModRow(null, null, null, true, null, "hitbox_outline_color"),
                ModRow.slider(ModSetting.Slider.HITBOX_OUTLINE_SIZE),
                ModRow.toggle(ModSetting.Toggle.HITBOX_HIDE_FIREWORKS),
                ModRow.toggle(ModSetting.Toggle.HITBOX_HIDE_ITEMS),
                ModRow.toggle(ModSetting.Toggle.HIDE_STUCK_ARROWS),
                ModRow.section("arnestyles.mod.section.pop_chams", ModSetting.POP_CHAMS_MOD),
                ModRow.toggle(ModSetting.Toggle.POP_CHAMS),
                ModRow.toggle(ModSetting.Toggle.POP_CHAMS_OWN),
                ModRow.toggle(ModSetting.Toggle.POP_CHAMS_FADE),
                ModRow.toggle(ModSetting.Toggle.POP_CHAMS_DISPERSE),
                ModRow.slider(ModSetting.Slider.POP_CHAMS_LIFETIME),
                ModRow.slider(ModSetting.Slider.POP_CHAMS_OPACITY),
                new ModRow(null, null, null, true, null),
                ModRow.section("arnestyles.mod.section.shield_status", ModSetting.SHIELD_STATUS_MOD),
                ModRow.toggle(ModSetting.Toggle.SHIELD_STATUS),
                ModRow.toggle(ModSetting.Toggle.SHIELD_STATUS_OTHERS),
                ModRow.toggle(ModSetting.Toggle.SHIELD_STATUS_FADE),
                ModRow.section("arnestyles.mod.section.shield_fixes", null),
                ModRow.toggle(ModSetting.Toggle.SHIELD_FIX),
                ModRow.toggle(ModSetting.Toggle.SHIELD_FIX_DELAY),
                ModRow.toggle(ModSetting.Toggle.SHIELD_SOUNDS)
            )),
            new ModGroup("visuals", List.of(
                ModRow.section("arnestyles.mod.section.nametags", null),
                ModRow.toggle(ModSetting.Toggle.NAMETAGS),
                ModRow.toggle(ModSetting.Toggle.NAMETAG_HEALTH),
                ModRow.toggle(ModSetting.Toggle.NAMETAG_PING),
                ModRow.toggle(ModSetting.Toggle.NAMETAG_SHADOW),
                ModRow.slider(ModSetting.Slider.NAMETAG_SCALE),
                ModRow.slider(ModSetting.Slider.NAMETAG_BG_OPACITY),
                ModRow.section("arnestyles.mod.section.block_outline", null),
                ModRow.toggle(ModSetting.Toggle.BLOCK_OUTLINE),
                new ModRow(null, null, null, true, null, "outline_color"),
                ModRow.toggle(ModSetting.Toggle.OUTLINE_RAINBOW),
                ModRow.slider(ModSetting.Slider.OUTLINE_WIDTH),
                ModRow.section("arnestyles.mod.section.sky", null),
                ModRow.toggle(ModSetting.Toggle.CUSTOM_TIME),
                ModRow.slider(ModSetting.Slider.CUSTOM_TIME_VALUE),
                ModRow.toggle(ModSetting.Toggle.SKY_COLOR),
                new ModRow(null, null, null, true, null, "sky_color"),
                ModRow.section("arnestyles.mod.section.items", null),
                ModRow.toggle(ModSetting.Toggle.ITEM_PHYSICS),
                ModRow.toggle(ModSetting.Toggle.HIDE_OWN_EFFECT_PARTICLES),
                ModRow.section("arnestyles.mod.section.animations", null),
                ModRow.toggle(ModSetting.Toggle.ANIM_NO_COOLDOWN),
                ModRow.slider(ModSetting.Slider.ANIM_EQUIP),
                ModRow.slider(ModSetting.Slider.ANIM_SWING_SPEED),
                ModRow.slider(ModSetting.Slider.ANIM_SWING_MOVE),
                ModRow.slider(ModSetting.Slider.ANIM_SWING_ROTATION),
                ModRow.slider(ModSetting.Slider.ANIM_EAT),
                ModRow.toggle(ModSetting.Toggle.ANIM_EAT_BOB),
                ModRow.slider(ModSetting.Slider.HAND_X),
                ModRow.slider(ModSetting.Slider.HAND_Y),
                ModRow.slider(ModSetting.Slider.HAND_Z),
                ModRow.section("arnestyles.mod.section.cape", null),
                ModRow.toggle(ModSetting.Toggle.CUSTOM_CAPE),
                ModRow.slider(ModSetting.Slider.CAPE_STYLE),
                new ModRow(null, null, null, true, null, "cape_color"),
                new ModRow(null, null, null, true, null, "cape_color2"),
                ModRow.toggle(ModSetting.Toggle.CAPE_ELYTRA),
                ModRow.action("arnestyles.mod.cape_folder"),
                ModRow.section("arnestyles.mod.section.camera", null),
                ModRow.toggle(ModSetting.Toggle.BOB_VIEW),
                ModRow.slider(com.arnestyles.client.mods.CameraOptions.Option.DAMAGE_TILT),
                ModRow.slider(com.arnestyles.client.mods.CameraOptions.Option.FOV_EFFECTS),
                ModRow.slider(com.arnestyles.client.mods.CameraOptions.Option.DISTORTION),
                ModRow.slider(com.arnestyles.client.mods.CameraOptions.Option.GLINT_SPEED),
                ModRow.slider(com.arnestyles.client.mods.CameraOptions.Option.GLINT_STRENGTH),
                ModRow.section("arnestyles.mod.section.particle_mixer", null),
                ModRow.slider(com.arnestyles.client.mods.ParticleMixer.Group.HITS),
                ModRow.slider(com.arnestyles.client.mods.ParticleMixer.Group.EXPLOSIONS),
                ModRow.slider(com.arnestyles.client.mods.ParticleMixer.Group.POTIONS),
                ModRow.slider(com.arnestyles.client.mods.ParticleMixer.Group.SMOKE),
                ModRow.slider(com.arnestyles.client.mods.ParticleMixer.Group.FIRE),
                ModRow.slider(com.arnestyles.client.mods.ParticleMixer.Group.BLOCKS),
                ModRow.slider(com.arnestyles.client.mods.ParticleMixer.Group.DEATH),
                ModRow.slider(com.arnestyles.client.mods.ParticleMixer.Group.WEATHER),
                ModRow.slider(com.arnestyles.client.mods.ParticleMixer.Group.PORTAL),
                ModRow.slider(com.arnestyles.client.mods.ParticleMixer.Group.AMBIENT),
                ModRow.section("arnestyles.mod.section.motion_blur", ModSetting.MOTION_BLUR_MOD),
                ModRow.toggle(ModSetting.Toggle.MOTION_BLUR),
                ModRow.slider(ModSetting.Slider.MOTION_BLUR_STRENGTH),
                ModRow.section("arnestyles.mod.section.inventory_scale", null),
                ModRow.slider(ModSetting.Slider.INVENTORY_SCALE),
                ModRow.section("arnestyles.mod.section.tooltips", null),
                ModRow.slider(ModSetting.Slider.TOOLTIP_SCALE),
                ModRow.toggle(ModSetting.Toggle.TOOLTIP_CUSTOM),
                new ModRow(null, null, null, true, null, "tooltip_bg_color"),
                ModRow.slider(ModSetting.Slider.TOOLTIP_OPACITY),
                new ModRow(null, null, null, true, null, "tooltip_border_color"),
                ModRow.toggle(ModSetting.Toggle.TOOLTIP_BORDER_NAME),
                ModRow.toggle(ModSetting.Toggle.TOOLTIP_ITEM_ID),
                ModRow.section("arnestyles.mod.section.item_rules", null),
                ModRow.action("arnestyles.mod.item_rules"),
                ModRow.toggle(ModSetting.Toggle.ITEM_HIGHLIGHT_HOTBAR)
            )),
            new ModGroup("sounds", soundRows()),
            new ModGroup("comfort", List.of(
                ModRow.section("arnestyles.mod.section.zoom", ModSetting.ZOOMIFY_MOD),
                ModRow.toggle(ModSetting.Toggle.ZOOM),
                ModRow.slider(ModSetting.Slider.ZOOM_LEVEL),
                ModRow.toggle(ModSetting.Toggle.ZOOM_SMOOTH),
                ModRow.toggle(ModSetting.Toggle.ZOOM_SCROLL),
                ModRow.toggle(ModSetting.Toggle.ZOOM_SLOW_MOUSE),
                ModRow.section("arnestyles.mod.section.comfort", null),
                ModRow.toggle(ModSetting.Toggle.FREELOOK),
                ModRow.toggle(ModSetting.Toggle.FREELOOK_THIRD_PERSON),
                ModRow.toggle(ModSetting.Toggle.AUTO_GG),
                ModRow.toggle(ModSetting.Toggle.TOGGLE_SPRINT),
                ModRow.toggle(ModSetting.Toggle.TOGGLE_SNEAK),
                ModRow.toggle(ModSetting.Toggle.DEATH_POINT),
                ModRow.slider(ModSetting.Slider.DEATH_POINT_MINUTES),
                ModRow.toggle(ModSetting.Toggle.WAYPOINTS),
                ModRow.slider(ModSetting.Slider.WAYPOINT_COUNT),
                ModRow.section("arnestyles.mod.section.chat", null),
                ModRow.toggle(ModSetting.Toggle.CHAT_TIMESTAMPS),
                ModRow.toggle(ModSetting.Toggle.CHAT_SECONDS),
                new ModRow(null, null, null, true, null, "chat_time_color"),
                ModRow.toggle(ModSetting.Toggle.CHAT_STACK),
                ModRow.section("arnestyles.mod.section.no_chat_restrictions", ModSetting.NO_CHAT_RESTRICTIONS_MOD),
                ModRow.toggle(ModSetting.Toggle.NO_CHAT_RESTRICTIONS),
                ModRow.section("arnestyles.mod.section.borderless", ModSetting.CUBES_WITHOUT_BORDERS_MOD),
                ModRow.toggle(ModSetting.Toggle.BORDERLESS_FULLSCREEN),
                ModRow.section("arnestyles.mod.section.usage_stats", null),
                ModRow.toggle(ModSetting.Toggle.USAGE_STATS),
                ModRow.section("arnestyles.mod.section.intro", null),
                ModRow.action("arnestyles.mod.show_intro")
            ))
        );
    }

    private static List<ModRow> soundRows() {
        List<ModRow> rows = new ArrayList<>();
        rows.add(ModRow.section("arnestyles.mod.section.sound_mixer", null));
        for (com.arnestyles.client.mods.SoundMixer.Group group : com.arnestyles.client.mods.SoundMixer.Group.values()) {
            rows.add(ModRow.slider(group));
        }
        return rows;
    }

    /** Sichtbare Zeilen: jede Oberkategorie als Kopfzeile, darunter ihre Mods, wenn sie aufgeklappt ist. */
    private static List<ModRow> modRows() {
        List<ModRow> rows = new ArrayList<>();
        for (ModGroup group : modGroups()) {
            rows.add(ModRow.action(GROUP_ROW + group.key()));
            if (OPEN_MOD_GROUPS.contains(group.key())) {
                rows.addAll(group.rows());
            }
        }
        return rows;
    }

    /** Eine Reihe Kacheln (Kachel-Ansicht der Mods): Name, darunter der Schalter. Klick schaltet um. */
    private @Nullable Text drawModTiles(DrawContext context, List<ModRow> line, int x, int y, int w, int cols, boolean modEnabled,
                                        int mouseX, int mouseY) {
        Text hovered = null;
        int gap = 4;
        int tw = (w - gap * (cols - 1)) / cols;
        int y2 = y + 2 * ESSENTIAL_ROW_H - 3;
        for (int c = 0; c < line.size(); c++) {
            ModSetting.Toggle toggle = line.get(c).toggle();
            if (toggle == null) {
                continue;
            }
            int tx = x + c * (tw + gap);
            boolean on = toggle.value();
            boolean over = inside(mouseX, mouseY, tx, y, tx + tw, y2);
            int fill = over ? C_CARD_HOVER : on ? GuiTheme.mix(C_CARD, C_ACCENT, 0.15f) : C_CARD;
            roundBordered(context, tx, y, tx + tw, y2, on ? C_ACCENT : over ? C_EDGE_HOVER : C_EDGE, fill);
            String name = this.textRenderer.trimToWidth(Text.translatable(toggle.nameKey()).getString(), tw - 10);
            text(context, name, tx + (tw - this.textRenderer.getWidth(name)) / 2, y + 6, toggle.blockedByMod() ? C_MUTED : C_TEXT);
            drawSwitch(context, tx + (tw - 22) / 2, y + 21, on, on && (!modEnabled || toggle.blockedByMod()));
            hits.add(new Hit(tx, y, tx + tw, y2, toggle::toggle));
            if (over) {
                inspectToggle = toggle;
                inspectSlider = null;
                hovered = toggle.blockedByMod()
                    ? Text.translatable("arnestyles.gui.mod_blocked.desc", toggle.externalMod())
                    : Text.translatable(toggle.descriptionKey());
            }
        }
        return hovered;
    }

    void drawMods(DrawContext context, int mouseX, int mouseY) {
        ArneStylesConfig config = ConfigManager.get();
        int headY = top + HEADER_H + 7;
        Text modsTitle = Text.translatable("arnestyles.gui.mods");
        drawBigText(context, modsTitle, paneX, headY, 1.3f, C_TEXT);
        drawModSearch(context, paneX + Math.round(this.textRenderer.getWidth(modsTitle) * 1.3f), headY, mouseX, mouseY);
        boolean searching = modSearching();

        int view = GuiLayout.Option.MODS_VIEW.value();
        int paneW = paneRight - paneX;
        int listTopY = top + HEADER_H + 42;
        Text hovered = null;
        List<ModRow> rows;
        if (searching) {
            rows = filteredModRows();
            if (rows.isEmpty()) {
                text(context, Text.translatable("arnestyles.mods.no_results"), paneX, listTopY + 4, C_MUTED);
            }
        } else if (view == 0) {
            rows = modRows();
        } else {
            // Reiter fuer die Oberkategorien, darunter nur deren Mods
            if (modGroups().stream().noneMatch(g -> g.key().equals(modTab))) {
                modTab = modGroups().get(0).key();
            }
            int cx = paneX;
            for (ModGroup group : modGroups()) {
                Text label = Text.translatable("arnestyles.mod.group." + group.key());
                int cw = this.textRenderer.getWidth(label) + 14;
                boolean selected = group.key().equals(modTab);
                boolean over = inside(mouseX, mouseY, cx, listTopY, cx + cw, listTopY + 14);
                if (selected) {
                    roundBordered(context, cx, listTopY, cx + cw, listTopY + 14, C_ACCENT, C_ACCENT);
                } else {
                    roundBordered(context, cx, listTopY, cx + cw, listTopY + 14, over ? C_ACCENT : C_EDGE, over ? C_CARD_HOVER : C_CARD);
                }
                text(context, label, cx + 7, listTopY + 3, selected ? onAccent() : C_TEXT);
                if (over) {
                    hovered = Text.translatable("arnestyles.mod.group." + group.key() + ".desc");
                }
                String key = group.key();
                hits.add(new Hit(cx, listTopY, cx + cw, listTopY + 14, () -> {
                    modTab = key;
                    cardScroll = 0;
                }));
                cx += cw + 4;
            }
            listTopY += 18;
            rows = modGroups().stream().filter(g -> g.key().equals(modTab)).findFirst().orElseThrow().rows();
        }
        if (view == 3) {
            Text dashHover = drawModDashboard(context, rows, paneX, listTopY, paneW, cardsBottom, mouseX, mouseY);
            if (dashHover != null) {
                hovered = dashHover;
            }
            if (hudEditorHint && hovered == null) {
                hovered = Text.translatable("arnestyles.mod.hud_editor.no_world");
            }
            String dashInfo = hovered != null ? hovered.getString() : Text.translatable("arnestyles.gui.mods_info").getString();
            text(context, this.textRenderer.trimToWidth(dashInfo, paneRight - paneX), paneX, top + HEADER_H + 26,
                hovered != null ? C_TEXT : C_MUTED);
            return;
        }
        // Zeilen bilden: bei Kacheln stehen mehrere Schalter nebeneinander
        int tileCols = Math.max(2, Math.min(4, paneW / 105));
        List<List<ModRow>> lines = new ArrayList<>();
        for (ModRow row : rows) {
            List<ModRow> last = lines.isEmpty() ? null : lines.get(lines.size() - 1);
            if (view == 2 && row.toggle() != null && last != null && last.get(0).toggle() != null && last.size() < tileCols) {
                last.add(row);
            } else {
                List<ModRow> line = new ArrayList<>();
                line.add(row);
                lines.add(line);
            }
        }
        modLineCount = lines.size();
        cardScroll = Math.max(0, Math.min(Math.max(0, lines.size() - 1), cardScroll));
        int lineY = listTopY;
        for (int li = cardScroll; li < lines.size(); li++) {
            List<ModRow> line = lines.get(li);
            boolean tiles = view == 2 && line.get(0).toggle() != null;
            int lineH = tiles ? 2 * ESSENTIAL_ROW_H : modRowHeight(line.get(0), paneW);
            if (lineY + lineH - 2 > cardsBottom + 1) {
                break;
            }
            if (tiles) {
                Text tileHover = drawModTiles(context, line, paneX, lineY, paneW, tileCols, config.modEnabled, mouseX, mouseY);
                if (tileHover != null) {
                    hovered = tileHover;
                }
                lineY += lineH;
                continue;
            }
            ModRow row = line.get(0);
            boolean groupRow = row.action() != null && row.action().startsWith(GROUP_ROW);
            // Mods in einer Oberkategorie leicht eingerueckt
            int x = groupRow || view > 0 || searching ? paneX : paneX + 8;
            int w = groupRow || view > 0 || searching ? paneW : paneW - 8;
            int y = lineY;
            lineY += lineH;
            Text rowHover = drawModRow(context, row, x, y, w, mouseX, mouseY);
            if (rowHover != null) {
                hovered = rowHover;
            }
        }
        if (hudEditorHint && hovered == null) {
            hovered = Text.translatable("arnestyles.mod.hud_editor.no_world");
        }
        String info = hovered != null ? hovered.getString() : Text.translatable("arnestyles.gui.mods_info").getString();
        text(context, this.textRenderer.trimToWidth(info, paneRight - paneX), paneX, top + HEADER_H + 26,
            hovered != null ? C_TEXT : C_MUTED);
    }

    /** Breite, unter der Farbzeilen zweizeilig werden (Name oben, Farben unten). */
    private static final int COLOR_ROW_SPLIT = 330;

    private static int modRowHeight(ModRow row, int w) {
        return row.color() && w < COLOR_ROW_SPLIT ? 2 * ESSENTIAL_ROW_H : ESSENTIAL_ROW_H;
    }

    /** Zeichnet eine Zeile der Mods-Seite (Schalter, Regler, Farbe, Aktion, ...). Gibt die Erklaerung unter der Maus zurueck. */
    private @Nullable Text drawModRow(DrawContext context, ModRow row, int x, int y, int w, int mouseX, int mouseY) {
        ArneStylesConfig config = ConfigManager.get();
        Text hovered = null;
        int y2 = y + ESSENTIAL_ROW_H - 2;
        boolean groupRow = row.action() != null && row.action().startsWith(GROUP_ROW);
        if (groupRow) {
            String groupKey = row.action().substring(GROUP_ROW.length());
            ModGroup group = modGroups().stream().filter(g -> g.key().equals(groupKey)).findFirst().orElseThrow();
            boolean open = OPEN_MOD_GROUPS.contains(groupKey);
            boolean over = inside(mouseX, mouseY, x, y, x + w, y2);
            if (over) {
                hovered = Text.translatable("arnestyles.mod.group." + groupKey + ".desc");
            }
            roundBordered(context, x, y, x + w, y2, over || open ? C_ACCENT : C_EDGE, over ? C_CARD_HOVER : C_CARD);
            // Pfeil: zeigt nach rechts (zu) oder nach unten (offen)
            int ax = x + 8;
            int ay = y + 5;
            for (int k = 0; k < 4; k++) {
                if (open) {
                    context.fill(ax + k, ay + 2 + k, ax + 7 - k, ay + 3 + k, C_ACCENT);
                } else {
                    context.fill(ax + 1 + k, ay + k, ax + 2 + k, ay + 7 - k, C_ACCENT);
                }
            }
            text(context, Text.translatable("arnestyles.mod.group." + groupKey), x + 20, y + 5, C_TEXT);
            // Sound-Mixer: Anzahl Regler und wie viele davon veraendert sind
            long changedSounds = "sounds".equals(group.key()) ? ConfigManager.get().soundVolumes.size() : 0;
            Text side = "sounds".equals(group.key())
                ? Text.translatable("arnestyles.mod.group.sound_count", com.arnestyles.client.mods.SoundMixer.Group.values().length, changedSounds)
                : Text.translatable("arnestyles.mod.group.count", group.mods(), group.activeToggles());
            text(context, side, x + w - 8 - this.textRenderer.getWidth(side), y + 5, C_MUTED);
            hits.add(new Hit(x, y, x + w, y2, () -> {
                if (!OPEN_MOD_GROUPS.remove(groupKey)) {
                    OPEN_MOD_GROUPS.add(groupKey);
                }
            }));
        } else if (POP_SOUND_ROW.equals(row.action())) {
            // Pop-Sound: Name mit Pfeilen zum Durchblaettern, Klick auf den Namen spielt ihn ab
            boolean over = inside(mouseX, mouseY, x, y, x + w, y2);
            if (over) {
                hovered = Text.translatable("arnestyles.mod.totem_pop_sound.desc");
            }
            round(context, x, y, x + w, y2, over ? C_CARD_HOVER : C_CARD);
            text(context, Text.translatable("arnestyles.mod.totem_pop_sound"), x + 8, y + 5, C_TEXT);
            int index = PvpVisuals.popSoundIndex();
            int nameW = 0;
            for (String soundKey : PvpVisuals.POP_SOUND_KEYS) {
                nameW = Math.max(nameW, this.textRenderer.getWidth(Text.translatable("arnestyles.mod.totem_pop_sound." + soundKey)));
            }
            int px = drawPillRight(context, x + w - 4, y + 2, Text.literal(">"), C_TEXT, mouseX, mouseY,
                () -> PvpVisuals.selectPopSound(PvpVisuals.popSoundIndex() + 1));
            int nx2 = px - 4;
            int nx1 = nx2 - nameW - 22;
            boolean overName = inside(mouseX, mouseY, nx1, y + 2, nx2, y + 16);
            roundBordered(context, nx1, y + 2, nx2, y + 16, overName ? C_ACCENT : C_EDGE, C_FIELD);
            Text name = Text.translatable("arnestyles.mod.totem_pop_sound." + PvpVisuals.POP_SOUND_KEYS[index]);
            text(context, name, nx1 + 6, y + 5, C_ACCENT);
            // kleines Lautsprecher-Zeichen zum Anhoeren
            int sx = nx2 - 12;
            context.fill(sx, y + 7, sx + 2, y + 11, overName ? C_ACCENT : C_MUTED);
            context.fill(sx + 2, y + 6, sx + 3, y + 12, overName ? C_ACCENT : C_MUTED);
            context.fill(sx + 3, y + 5, sx + 4, y + 13, overName ? C_ACCENT : C_MUTED);
            context.fill(sx + 6, y + 7, sx + 7, y + 11, overName ? C_ACCENT : C_MUTED);
            if (overName) {
                hovered = Text.translatable("arnestyles.mod.totem_pop_sound.play", index + 1, PvpVisuals.POP_SOUNDS.length);
            }
            hits.add(new Hit(nx1, y + 2, nx2, y + 16, PvpVisuals::previewPopSound));
            drawPillRight(context, nx1 - 4, y + 2, Text.literal("<"), C_TEXT, mouseX, mouseY,
                () -> PvpVisuals.selectPopSound(PvpVisuals.popSoundIndex() - 1));
        } else if (row.section() != null) {
            int textEnd = x + 2 + this.textRenderer.getWidth(Text.translatable(row.section()));
            text(context, Text.translatable(row.section()), x + 2, y + 6, C_ACCENT);
            if (ModSetting.isLoaded(row.blockedBy())) {
                // Die einzelne Mod ist installiert: die eingebaute Version bleibt aus, damit nichts doppelt kommt
                Text note = Text.translatable("arnestyles.gui.mod_blocked");
                text(context, note, textEnd + 6, y + 6, C_MOD_BLOCKED);
                textEnd += 6 + this.textRenderer.getWidth(note);
                if (inside(mouseX, mouseY, x, y, x + w, y2)) {
                    hovered = Text.translatable("arnestyles.gui.mod_blocked.desc", row.blockedBy());
                }
            }
            context.fill(textEnd + 6, y + 10, x + w, y + 11, C_EDGE);
        } else if (row.toggle() != null) {
            ModSetting.Toggle toggle = row.toggle();
            boolean over = inside(mouseX, mouseY, x, y, x + w, y2);
            if (over) {
                inspectToggle = toggle;
                inspectSlider = null;
                hovered = toggle.blockedByMod()
                    ? Text.translatable("arnestyles.gui.mod_blocked.desc", toggle.externalMod())
                    : Text.translatable(toggle.descriptionKey());
            }
            round(context, x, y, x + w, y2, over ? C_CARD_HOVER : C_CARD);
            text(context, Text.translatable(toggle.nameKey()), x + 8, y + 5,
                toggle.blockedByMod() ? C_MUTED : C_TEXT);
            drawSwitch(context, x + w - 28, y + 3, toggle.value(), toggle.value() && (!config.modEnabled || toggle.blockedByMod()));
            hits.add(new Hit(x, y, x + w, y2, toggle::toggle));
        } else if (row.slider() != null) {
            if (drawSliderRow(context, row.slider(), x, y, w, config.modEnabled, mouseX, mouseY, null)) {
                inspectSlider = row.slider();
                inspectToggle = null;
                hovered = Text.translatable(row.slider().descriptionKey());
            }
        } else if (row.action() != null && !row.color()) {
            boolean over = inside(mouseX, mouseY, x, y, x + w, y2);
            if (over) {
                hovered = Text.translatable(row.action() + ".desc");
            }
            round(context, x, y, x + w, y2, over ? C_CARD_HOVER : C_CARD);
            text(context, Text.translatable(row.action()), x + 8, y + 5, C_TEXT);
            Text open = Text.translatable("arnestyles.gui.open");
            text(context, open, x + w - 8 - this.textRenderer.getWidth(open), y + 5, over ? C_ACCENT : C_MUTED);
            hits.add(new Hit(x, y, x + w, y2, actionFor(row.action())));
        } else if (row.color()) {
            // Farbzeile: Pop Chams (ohne Schluessel), Treffer-Farbe, Umrandung oder Himmel
            String colorKey = row.action() == null ? "pop_chams_color" : row.action();
            String nameKey = colorNameKey(colorKey);
            int[] palette = "sky_color".equals(colorKey) ? WorldVisuals.SKY_COLORS
                : "tooltip_bg_color".equals(colorKey) ? com.arnestyles.client.mods.ItemStyle.BG_COLORS
                : colorKey.startsWith("hitbox_") ? com.arnestyles.client.mods.CombatHitboxes.COLORS : ModSetting.POP_CHAMS_COLORS;
            int current = colorValue(config, colorKey) & 0xFFFFFF;
            boolean over = inside(mouseX, mouseY, x, y, x + w, y2);
            if (over) {
                hovered = Text.translatable(nameKey + ".desc");
            }
            boolean tall = w < COLOR_ROW_SPLIT;
            if (tall) {
                y2 = y + 2 * ESSENTIAL_ROW_H - 2;
                over = inside(mouseX, mouseY, x, y, x + w, y2);
            }
            round(context, x, y, x + w, y2, over ? C_CARD_HOVER : C_CARD);
            text(context, Text.translatable(nameKey), x + 8, y + 5, C_TEXT);
            drawHexField(context, colorKey, current, x + w - 6, y + 2, mouseX, mouseY);
            int sx = x + w - 6;
            int sy = y;
            if (tall) {
                // Schmal: Farben in der zweiten Zeile, links beginnend
                sy = y + ESSENTIAL_ROW_H - 1;
                sx = x + 8 + palette.length * 15;
            } else {
                sx = x + w - 66;
            }
            int rowY2 = sy + ESSENTIAL_ROW_H - 2;
            for (int c = palette.length - 1; c >= 0; c--) {
                int rgb = palette[c];
                int x1 = sx - 12;
                if (current == rgb) {
                    round(context, x1 - 1, sy + 2, sx + 1, rowY2 - 2, C_TEXT);
                }
                round(context, x1, sy + 3, sx, rowY2 - 3, 0xFF000000 | rgb);
                final int pick = rgb;
                hits.add(new Hit(x1, sy + 2, sx, rowY2 - 2, () -> setModColor(colorKey, pick)));
                sx = x1 - 3;
            }
        }
        return hovered;
    }

    private static String colorNameKey(String colorKey) {
        com.arnestyles.client.mods.ModColors.Entry entry = com.arnestyles.client.mods.ModColors.get(colorKey);
        if (entry != null) {
            return entry.nameKey();
        }
        return switch (colorKey) {
            case "hit_color" -> "arnestyles.mod.hit_color_pick";
            case "outline_color" -> "arnestyles.mod.outline_color";
            case "crosshair_target_color" -> "arnestyles.mod.crosshair_target_color";
            case "sky_color" -> "arnestyles.mod.sky_color_pick";
            case "hitbox_color", "hitbox_target_color", "hitbox_hurt_color", "hitbox_eye_color", "hitbox_look_color",
                 "hitbox_outline_color" -> "arnestyles.mod." + colorKey + "_pick";
            default -> "arnestyles.mod.pop_chams_color";
        };
    }

    private static int colorValue(ArneStylesConfig config, String colorKey) {
        com.arnestyles.client.mods.ModColors.Entry entry = com.arnestyles.client.mods.ModColors.get(colorKey);
        if (entry != null) {
            return entry.getter().applyAsInt(config);
        }
        return switch (colorKey) {
            case "hit_color" -> config.hitColorRgb;
            case "outline_color" -> config.outlineColorRgb;
            case "crosshair_target_color" -> config.crosshairTargetRgb;
            case "sky_color" -> config.skyColorRgb;
            case "hitbox_color" -> config.hitboxRgb;
            case "hitbox_target_color" -> config.hitboxTargetRgb;
            case "hitbox_hurt_color" -> config.hitboxHurtRgb;
            case "hitbox_eye_color" -> config.hitboxEyeRgb;
            case "hitbox_look_color" -> config.hitboxLookRgb;
            case "hitbox_outline_color" -> config.hitboxOutlineRgb;
            default -> config.popChamsColor;
        };
    }

    private static void setModColor(String colorKey, int rgb) {
        ArneStylesConfig edit = ConfigManager.get();
        int pick = rgb & 0xFFFFFF;
        com.arnestyles.client.mods.ModColors.Entry entry = com.arnestyles.client.mods.ModColors.get(colorKey);
        if (entry != null) {
            entry.setter().accept(edit, pick);
            ConfigManager.save();
            return;
        }
        switch (colorKey) {
            case "hit_color" -> edit.hitColorRgb = pick;
            case "outline_color" -> edit.outlineColorRgb = pick;
            case "crosshair_target_color" -> edit.crosshairTargetRgb = pick;
            case "sky_color" -> edit.skyColorRgb = pick;
            case "hitbox_color" -> edit.hitboxRgb = pick;
            case "hitbox_target_color" -> edit.hitboxTargetRgb = pick;
            case "hitbox_hurt_color" -> edit.hitboxHurtRgb = pick;
            case "hitbox_eye_color" -> edit.hitboxEyeRgb = pick;
            case "hitbox_look_color" -> edit.hitboxLookRgb = pick;
            case "hitbox_outline_color" -> edit.hitboxOutlineRgb = pick;
            default -> edit.popChamsColor = pick;
        }
        ConfigManager.save();
    }

    /** Hex-Feld "#RRGGBB" rechtsbuendig bei x2: Klick zum Eintippen, Enter uebernimmt, Esc bricht ab. */
    private void drawHexField(DrawContext context, String colorKey, int rgb, int x2, int y, int mouseX, int mouseY) {
        boolean editing = colorKey.equals(hexEditKey);
        String shown = editing ? "#" + hexBuffer + ((System.currentTimeMillis() / 400) % 2 == 0 ? "_" : " ")
            : String.format(Locale.ROOT, "#%06X", rgb);
        int x1 = x2 - 58;
        boolean over = inside(mouseX, mouseY, x1, y, x2, y + 14);
        roundBordered(context, x1, y, x2, y + 14, editing ? C_ACCENT2 : over ? C_EDGE_HOVER : C_EDGE, C_FIELD);
        context.fill(x1 + 3, y + 3, x1 + 11, y + 11, 0xFF000000 | rgb);
        text(context, shown, x1 + 14, y + 3, editing ? C_TEXT : C_TEXT_SOFT);
        hits.add(new Hit(x1, y, x2, y + 14, () -> {
            hexEditKey = colorKey;
            hexBuffer.setLength(0);
        }));
    }

    void applyHex() {
        if (hexEditKey != null && hexBuffer.length() == 6) {
            try {
                setModColor(hexEditKey, Integer.parseInt(hexBuffer.toString(), 16));
            } catch (NumberFormatException ignored) {
                // nur 0-9 und A-F werden angenommen
            }
        }
        hexEditKey = null;
        hexBuffer.setLength(0);
    }

    // ---- Suche und Filter ----

    boolean modSearching() {
        return modSearch.length() > 0 || modFilter != 0;
    }

    private static String rowNameKey(ModRow row) {
        if (row.toggle() != null) {
            return row.toggle().nameKey();
        }
        if (row.slider() != null) {
            return row.slider().nameKey();
        }
        if (row.color()) {
            return colorNameKey(row.action() == null ? "pop_chams_color" : row.action());
        }
        if (POP_SOUND_ROW.equals(row.action())) {
            return "arnestyles.mod.totem_pop_sound";
        }
        return row.action() == null ? "" : row.action();
    }

    private boolean rowMatches(ModRow row, String query) {
        if (modFilter != 0) {
            if (row.toggle() == null || row.toggle().value() != (modFilter == 1)) {
                return false;
            }
        }
        if (query.isEmpty()) {
            return true;
        }
        String key = rowNameKey(row);
        if (key.isEmpty()) {
            return false;
        }
        if (Text.translatable(key).getString().toLowerCase(Locale.ROOT).contains(query)) {
            return true;
        }
        return Text.translatable(key + ".desc").getString().toLowerCase(Locale.ROOT).contains(query);
    }

    /** Alle Mods aller Gruppen, die zu Suche und Filter passen (mit ihren Ueberschriften). */
    private List<ModRow> filteredModRows() {
        String query = modSearch.toString().toLowerCase(Locale.ROOT).trim();
        List<ModRow> out = new ArrayList<>();
        for (ModGroup group : modGroups()) {
            ModRow section = null;
            for (ModRow row : group.rows()) {
                if (row.section() != null) {
                    section = row;
                    continue;
                }
                if (!rowMatches(row, query)) {
                    continue;
                }
                if (section != null) {
                    out.add(section);
                    section = null;
                }
                out.add(row);
            }
        }
        return out;
    }

    /** Suchfeld und Filter-Chips in der Kopfzeile der Mods-Seite. */
    private void drawModSearch(DrawContext context, int titleEnd, int headY, int mouseX, int mouseY) {
        String[] filters = {"all", "on", "off"};
        int fx = paneRight;
        for (int i = filters.length - 1; i >= 0; i--) {
            Text label = Text.translatable("arnestyles.mods.filter." + filters[i]);
            int cw = this.textRenderer.getWidth(label) + 12;
            boolean selected = modFilter == i;
            boolean over = inside(mouseX, mouseY, fx - cw, headY - 2, fx, headY + 12);
            roundBordered(context, fx - cw, headY - 2, fx, headY + 12, selected ? C_ACCENT : over ? C_EDGE_HOVER : C_EDGE,
                selected ? GuiTheme.mix(C_CARD, C_ACCENT, 0.25f) : over ? C_CARD_HOVER : C_CARD);
            text(context, label, fx - cw + 6, headY + 1, selected ? C_TEXT : C_MUTED);
            final int pick = i;
            hits.add(new Hit(fx - cw, headY - 2, fx, headY + 12, () -> {
                modFilter = pick;
                cardScroll = 0;
            }));
            fx -= cw + 3;
        }
        int sx1 = titleEnd + 12;
        int sx2 = Math.min(fx - 8, sx1 + 170);
        if (sx2 - sx1 < 60) {
            return;
        }
        boolean active = modSearch.length() > 0;
        roundBordered(context, sx1, headY - 2, sx2, headY + 12, active ? C_ACCENT : C_EDGE, C_FIELD);
        // Lupe
        context.fill(sx1 + 5, headY + 1, sx1 + 9, headY + 2, C_MUTED);
        context.fill(sx1 + 4, headY + 2, sx1 + 5, headY + 6, C_MUTED);
        context.fill(sx1 + 9, headY + 2, sx1 + 10, headY + 6, C_MUTED);
        context.fill(sx1 + 5, headY + 6, sx1 + 9, headY + 7, C_MUTED);
        context.fill(sx1 + 9, headY + 7, sx1 + 11, headY + 9, C_MUTED);
        String shown = active ? modSearch + ((System.currentTimeMillis() / 400) % 2 == 0 ? "_" : "")
            : Text.translatable("arnestyles.mods.search").getString();
        text(context, this.textRenderer.trimToWidth(shown, sx2 - sx1 - 30), sx1 + 15, headY + 1, active ? C_TEXT : C_MUTED);
        if (active) {
            boolean overX = inside(mouseX, mouseY, sx2 - 12, headY - 2, sx2, headY + 12);
            text(context, "x", sx2 - 9, headY + 1, overX ? C_DANGER : C_MUTED);
            hits.add(new Hit(sx2 - 12, headY - 2, sx2, headY + 12, () -> {
                modSearch.setLength(0);
                cardScroll = 0;
            }));
        }
    }

    // ---- Dashboard-Ansicht: Bloecke je Ueberschrift in mehreren Spalten ----

    private @Nullable Text drawModDashboard(DrawContext context, List<ModRow> rows, int x, int y, int w, int yBottom,
                                            int mouseX, int mouseY) {
        // Bloecke bilden: jede Ueberschrift beginnt einen neuen Block
        List<List<ModRow>> blocks = new ArrayList<>();
        for (ModRow row : rows) {
            if (row.section() != null || blocks.isEmpty()) {
                blocks.add(new ArrayList<>());
            }
            blocks.get(blocks.size() - 1).add(row);
        }
        int gap = 8;
        int cols = Math.max(1, Math.min(3, (w + gap) / 240));
        int colW = (w - (cols - 1) * gap) / cols;
        int[] colY = new int[cols];
        int[] bx = new int[blocks.size()];
        int[] byPos = new int[blocks.size()];
        int[] bh = new int[blocks.size()];
        for (int b = 0; b < blocks.size(); b++) {
            List<ModRow> block = blocks.get(b);
            int h = block.get(0).section() != null ? 18 : 4;
            for (ModRow row : block) {
                if (row.section() == null) {
                    h += modRowHeight(row, colW - 10);
                }
            }
            h += 4;
            int col = 0;
            for (int c = 1; c < cols; c++) {
                if (colY[c] < colY[col]) {
                    col = c;
                }
            }
            bx[b] = x + col * (colW + gap);
            byPos[b] = colY[col];
            bh[b] = h;
            colY[col] += h + gap;
        }
        int total = 0;
        for (int c : colY) {
            total = Math.max(total, c);
        }
        modLineCount = Math.max(1, (total - (yBottom - y)) / ESSENTIAL_ROW_H + 2);
        cardScroll = Math.max(0, Math.min(modLineCount - 1, cardScroll));
        int offset = cardScroll * ESSENTIAL_ROW_H;
        int hitStart = hits.size();
        int sliderStart = sliderHits.size();
        Text hovered = null;
        int blockFill = GuiTheme.mix(C_PANEL, C_CARD, 0.45f) | 0xFF000000;
        context.enableScissor(x - 2, y, x + w + 2, yBottom);
        for (int b = 0; b < blocks.size(); b++) {
            int by = y + byPos[b] - offset;
            if (by > yBottom || by + bh[b] < y) {
                continue;
            }
            List<ModRow> block = blocks.get(b);
            int x1 = bx[b];
            roundBordered(context, x1, by, x1 + colW, by + bh[b], C_EDGE, blockFill);
            int ry = by + 4;
            ModRow head = block.get(0);
            if (head.section() != null) {
                text(context, this.textRenderer.trimToWidth(Text.translatable(head.section()).getString(), colW - 60), x1 + 6, by + 5,
                    C_ACCENT);
                if (ModSetting.isLoaded(head.blockedBy())) {
                    text(context, Text.translatable("arnestyles.gui.mod_blocked"), x1 + 6, by + 5, C_MOD_BLOCKED);
                }
                // Reset des Blocks (zweimal klicken)
                String armedKey = head.section();
                boolean armed = armedKey.equals(blockResetArmed);
                Text reset = Text.translatable(armed ? "arnestyles.mods.reset_confirm" : "arnestyles.mods.reset");
                int rw = this.textRenderer.getWidth(reset);
                int rx = x1 + colW - 6 - rw;
                boolean overReset = inside(mouseX, mouseY, rx - 3, by + 2, x1 + colW - 3, by + 15);
                text(context, reset, rx, by + 5, armed ? C_DANGER : overReset ? C_TEXT : C_MUTED);
                hits.add(new Hit(rx - 3, by + 2, x1 + colW - 3, by + 15, () -> {
                    if (armedKey.equals(blockResetArmed)) {
                        resetBlock(block);
                        blockResetArmed = null;
                    } else {
                        blockResetArmed = armedKey;
                    }
                }));
                context.fill(x1 + 6, by + 15, x1 + colW - 6, by + 16, C_EDGE);
                ry = by + 18;
            }
            for (ModRow row : block) {
                if (row.section() != null) {
                    continue;
                }
                Text h = drawModRow(context, row, x1 + 5, ry, colW - 10, mouseX, mouseY);
                if (h != null && mouseY >= y && mouseY < yBottom) {
                    hovered = h;
                }
                ry += modRowHeight(row, colW - 10);
            }
        }
        context.disableScissor();
        // Klickflaechen ausserhalb des sichtbaren Bereichs entfernen
        for (int i = hits.size() - 1; i >= hitStart; i--) {
            Hit hit = hits.get(i);
            if (hit.y1() < y || hit.y2() > yBottom) {
                hits.remove(i);
            }
        }
        for (int i = sliderHits.size() - 1; i >= sliderStart; i--) {
            SliderHit hit = sliderHits.get(i);
            if (hit.y1() < y || hit.y2() > yBottom) {
                sliderHits.remove(i);
            }
        }
        return hovered;
    }

    /** Setzt alle Schalter, Regler und Farben eines Blocks auf den Standard. */
    private void resetBlock(List<ModRow> block) {
        ArneStylesConfig defaults = new ArneStylesConfig();
        for (ModRow row : block) {
            if (row.toggle() != null) {
                row.toggle().reset();
            } else if (row.slider() != null) {
                row.slider().reset();
            } else if (row.color()) {
                String key = row.action() == null ? "pop_chams_color" : row.action();
                setModColor(key, colorValue(defaults, key));
            }
        }
        ConfigManager.save();
    }

    StylesModsPage(@Nullable Screen parent) {
        super(parent);
    }
}
