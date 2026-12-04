package com.arnestyles.client;

import com.arnestyles.ArneStyles;
import com.arnestyles.client.config.ArneStylesConfig;
import com.arnestyles.client.config.ConfigManager;
import com.arnestyles.client.gui.KillEffectsScreen;
import com.arnestyles.client.mods.KillFx;
import com.arnestyles.client.mods.KillStyle;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.PigEntity;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.resource.DataConfiguration;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameMode;
import net.minecraft.world.gen.GeneratorOptions;
import net.minecraft.world.gen.WorldPresets;
import net.minecraft.world.level.LevelInfo;
import net.minecraft.world.rule.GameRules;

import java.util.Locale;

/**
 * Nur fuer die Entwicklung (ARNESTYLES_FXDEMO=1): startet eine Testwelt, baut eine freie Plattform im Himmel und
 * spielt alle Kill-Effekte nacheinander vor der Kamera ab. Dabei werden alle 2 Ticks Bilder gespeichert
 * (screenshots/fxdemo-<nr>-<effekt>-<bild>.png), aus denen ein Vorschau-Video gebaut werden kann. Danach beendet es das Spiel.
 */
final class FxDemo {
    private static final int TICKS_PER_EFFECT = 66;
    private static final String[] SETUP = {
        "time set 6000", "weather clear", "gamemode creative", "effect give @s night_vision infinite 0 true",
        "tp @s ~ 180 ~ 0 -2", "fill ~-10 ~-1 ~-3 ~10 ~-1 ~16 minecraft:smooth_stone", "fill ~-10 ~ ~-3 ~10 ~14 ~16 minecraft:air"
    };

    private static int step = -1;
    private static int ticks;
    private static int effect;
    private static int frame;
    /** ARNESTYLES_FXDEMO=2: Showcase (Menue + echte Kills) statt aller Partikel-Effekte einzeln. */
    private static final boolean SHOWCASE = "2".equals(mode());
    /** -Pfxdemo=<effekt>: nur diesen einen Effekt aufnehmen, jedes Bild, leicht von oben. */
    private static final KillFx.Effect SINGLE = mode() == null ? null : KillFx.Effect.byKey(mode());
    private static final int MENU_TICKS = 150;
    private static final int COMBO_TICKS = 40;
    /** Welt-Effekt, Bildschirm-Effekt, Sound pro echtem Kill. */
    private static final String[][] COMBOS = {
        {"skull", "eliminated", "headshot"}, {"confetti", "marker", "coin"}, {"shockwave", "slash", "bass_drop"}
    };
    /** Farbe und Groesse pro echtem Kill (Tuerkis, Regenbogen, Rot). */
    private static final int[] COMBO_COLOR = {0x2EE6D6, KillStyle.RAINBOW, 0xFF3344};
    private static final float[] COMBO_SIZE = {1.3f, 1.0f, 1.5f};
    private static KillEffectsScreen menu;
    /** -Pfxdemo=items: Showcase fuer Tooltips und Item-Anpassung im Inventar. */
    private static final boolean ITEMS = "items".equals(mode());
    private static final String[] ITEM_GIVES = {
        "give @s totem_of_undying 1", "give @s totem_of_undying 1", "give @s totem_of_undying 1", "give @s totem_of_undying 1",
        "give @s totem_of_undying 1", "give @s totem_of_undying 1", "give @s ender_pearl 16", "give @s end_crystal 64",
        "give @s golden_apple 32", "give @s netherite_sword 1", "give @s netherite_chestplate 1", "give @s obsidian 64",
        "give @s respawn_anchor 16", "give @s glowstone 64", "give @s experience_bottle 64", "give @s cobweb 32",
        "give @s totem_of_undying 1", "give @s totem_of_undying 1"
    };
    private static net.minecraft.client.gui.screen.@org.jspecify.annotations.Nullable Screen expected;
    private static double mouseX = -1;
    private static double mouseY = -1;
    private static double targetX;
    private static double targetY;

    private FxDemo() {
    }

    /** Demo-Modus aus der Umgebungsvariable ARNESTYLES_FXDEMO oder der JVM-Eigenschaft arnestyles.fxdemo (-Pfxdemo=...). */
    static String mode() {
        String env = System.getenv("ARNESTYLES_FXDEMO");
        return env != null ? env : System.getProperty("arnestyles.fxdemo");
    }

    static void register() {
        ArneStyles.LOGGER.info("FxDemo aktiv (Modus {})", mode());
        ClientTickEvents.END_CLIENT_TICK.register(FxDemo::tick);
    }

    private static void tick(MinecraftClient client) {
        ticks++;
        switch (step) {
            case -1 -> {
                client.options.pauseOnLostFocus = false;
                if (ITEMS && client.getOverlay() == null && !"de_de".equals(client.getLanguageManager().getLanguage())) {
                    // Item-Showcase auf Deutsch aufnehmen
                    client.getLanguageManager().setLanguage("de_de");
                    client.options.language = "de_de";
                    client.reloadResources();
                    return;
                }
                if (client.getOverlay() == null && !(client.currentScreen instanceof TitleScreen) && ticks > 200) {
                    // Irgendein Hinweis-Fenster (Intro, Update, Onboarding) steht im Weg: zum Titelbild wechseln.
                    ArneStyles.LOGGER.info("FxDemo: ueberspringe {}", client.currentScreen);
                    client.setScreen(new TitleScreen());
                }
                if (client.getOverlay() == null && client.currentScreen instanceof TitleScreen) {
                    ArneStyles.LOGGER.info("FxDemo: starte Demo-Welt");
                    LevelInfo info = new LevelInfo("ArneFxDemo", GameMode.CREATIVE, false, Difficulty.PEACEFUL, true,
                        new GameRules(DataConfiguration.SAFE_MODE.enabledFeatures()), DataConfiguration.SAFE_MODE);
                    GeneratorOptions options = new GeneratorOptions("arnetweaks".hashCode(), false, false);
                    step = 0;
                    ticks = 0;
                    client.createIntegratedServerLoader().createAndStart("ArneFxDemo" + System.currentTimeMillis(), info, options,
                        WorldPresets::createDemoOptions, new TitleScreen());
                }
            }
            case 0 -> {
                client.options.pauseOnLostFocus = false;
                if (client.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen) {
                    client.setScreen(null);
                }
                if (client.player != null && client.world != null && client.currentScreen == null && ticks > 100) {
                    client.options.pauseOnLostFocus = false;
                    for (String command : SETUP) {
                        client.player.networkHandler.sendChatCommand(command);
                    }
                    step = 1;
                    ticks = 0;
                } else if (ticks > 2400) {
                    stop(client);
                }
            }
            case 1 -> {
                if (client.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen) {
                    client.setScreen(null);
                }
                if (ticks > 60 && client.player != null) {
                    client.inGameHud.getChatHud().clear(false);
                    client.options.hudHidden = true;
                    client.player.setYaw(0.0f);
                    client.player.setPitch(-2.0f);
                    step = 2;
                    ticks = 0;
                    effect = 0;
                    frame = 0;
                }
            }
            case 2 -> {
                if (SHOWCASE) {
                    showcase(client);
                    return;
                }
                if (ITEMS) {
                    items(client);
                    return;
                }
                KillFx.Effect[] all = SINGLE != null ? new KillFx.Effect[] {SINGLE} : KillFx.Effect.values();
                float pitch = SINGLE != null ? 24.0f : -2.0f;
                if (effect >= all.length) {
                    stop(client);
                    return;
                }
                if (client.player != null) {
                    client.player.setYaw(0.0f);
                    client.player.setPitch(pitch);
                }
                if (ticks == 1) {
                    KillFx.playInFront(client, all[effect], SINGLE != null ? 7.0 : 6.0);
                    frame = 0;
                }
                if ((SINGLE != null || ticks % 2 == 0) && ticks <= TICKS_PER_EFFECT) {
                    String name = String.format(Locale.ROOT, "fxdemo-%02d-%s-%03d.png", effect, all[effect].key, frame++);
                    ScreenshotRecorder.saveScreenshot(client.runDirectory, name, client.getFramebuffer(), 1, m -> { });
                }
                if (ticks > TICKS_PER_EFFECT + 6) {
                    effect++;
                    ticks = 0;
                }
            }
            default -> {
            }
        }
    }

    private static void showcase(MinecraftClient client) {
        if (client.player == null || client.world == null) {
            stop(client);
            return;
        }
        if (client.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen) {
            client.setScreen(ticks < MENU_TICKS - 2 ? menu : null);
        }
        int t = ticks;
        if (t >= MENU_TICKS + COMBOS.length * COMBO_TICKS) {
            stop(client);
            return;
        }
        client.player.setYaw(0.0f);
        client.player.setPitch(t < MENU_TICKS ? -2.0f : 0.0f);
        String caption;
        if (t < MENU_TICKS) {
            caption = t < 40 ? "m0" : t < 118 ? "m1" : "m2";
            switch (t) {
                case 1 -> {
                    client.options.hudHidden = false;
                    ArneStylesConfig c = ConfigManager.get();
                    c.killEffects = true;
                    c.killOnlyPlayers = false;
                    c.killFxColor = KillStyle.STANDARD;
                    c.killFxSize = 1.0f;
                    c.killSoundVolume = 1.0f;
                    c.killScreenSize = 1.0f;
                    c.killScreenOpacity = 1.0f;
                    menu = new KillEffectsScreen(null);
                    client.setScreen(menu);
                }
                case 14 -> menu.select(KillEffectsScreen.WORLD, "shockwave");
                case 40 -> menu.showTab(KillEffectsScreen.STYLE);
                case 50 -> menu.pickColor(0x9B5CFF);
                case 76 -> {
                    menu.setSlider(0, 1.6f);
                    menu.preview(KillEffectsScreen.WORLD, "shockwave");
                }
                case 100 -> menu.pickColor(KillStyle.RAINBOW);
                case 118 -> menu.showTab(KillEffectsScreen.SCREEN);
                case 122 -> menu.select(KillEffectsScreen.SCREEN, "ko");
                case MENU_TICKS - 2 -> client.setScreen(null);
                default -> {
                }
            }
        } else {
            int i = (t - MENU_TICKS) / COMBO_TICKS;
            int local = (t - MENU_TICKS) % COMBO_TICKS;
            caption = "c" + i;
            if (local == 0) {
                ArneStylesConfig c = ConfigManager.get();
                c.killWorldFx = COMBOS[i][0];
                c.killScreenFx = COMBOS[i][1];
                c.killSoundFx = COMBOS[i][2];
                c.killFxColor = COMBO_COLOR[i];
                c.killFxSize = COMBO_SIZE[i];
                client.player.networkHandler.sendChatCommand("summon pig ^ ^ ^6 {NoAI:1b,CustomName:\"Gegner123\"}");
            } else if (local == 3) {
                // Echter Treffer (loest die Kill-Erkennung aus), danach /kill: der Effekt kommt ueber den normalen Weg.
                for (Entity e : client.world.getEntities()) {
                    // Nur das Test-Schwein vor der Kamera, nicht irgendein Schwein unten am Boden
                    if (e instanceof PigEntity && e.hasCustomName() && client.player.squaredDistanceTo(e) < 144.0
                        && client.interactionManager != null) {
                        client.interactionManager.attackEntity(client.player, e);
                        break;
                    }
                }
            } else if (local == 5) {
                client.player.networkHandler.sendChatCommand("kill @e[type=pig,distance=..12]");
            }
            client.inGameHud.getChatHud().clear(false);
        }
        if (t >= 1) {
            String name = String.format(Locale.ROOT, "fxshow-%04d-%s.png", frame++, caption);
            ScreenshotRecorder.saveScreenshot(client.runDirectory, name, client.getFramebuffer(), 1, m -> { });
        }
    }

    /** Showcase Tooltips + Items: Vanilla-Tooltip, kleiner + eigene Box, H-Fenster, Hervorhebung, Hotbar, Liste. */
    private static void items(MinecraftClient client) {
        if (client.player == null || client.world == null) {
            stop(client);
            return;
        }
        if (client.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen) {
            client.setScreen(expected);
        }
        int t = ticks;
        if (t >= 300) {
            stop(client);
            return;
        }
        client.player.setYaw(0.0f);
        client.player.setPitch(4.0f);
        // Rezept- und Fortschritts-Hinweise stoeren nur
        client.getToastManager().clear();
        ArneStylesConfig c = ConfigManager.get();
        String caption = t < 45 ? "i0" : t < 85 ? "i1" : t < 140 ? "i2" : t < 185 ? "i3" : t < 230 ? "i4" : t < 262 ? "i5" : "i6";
        switch (t) {
            case 1 -> {
                client.options.hudHidden = false;
                c.itemRules.clear();
                c.tooltipCustom = false;
                c.tooltipScale = 1.0f;
                c.tooltipItemId = false;
                c.tooltipBorderName = true;
                c.itemHighlightHotbar = true;
                com.arnestyles.client.mods.ItemStyle.changed();
                client.player.networkHandler.sendChatCommand("clear");
                client.player.networkHandler.sendChatCommand("effect clear @s");
                client.player.networkHandler.sendChatCommand("gamemode survival");
                for (String give : ITEM_GIVES) {
                    client.player.networkHandler.sendChatCommand(give);
                }
            }
            case 8 -> {
                client.inGameHud.getChatHud().clear(false);
                expected = new net.minecraft.client.gui.screen.ingame.InventoryScreen(client.player);
                client.setScreen(expected);
                mouseX = -1;
            }
            case 45 -> {
                c.tooltipScale = 0.7f;
                c.tooltipCustom = true;
                c.tooltipItemId = true;
            }
            case 88 -> {
                if (client.currentScreen != null && client.player.getInventory().getStack(0).getCount() > 0) {
                    com.arnestyles.client.gui.ItemEditOverlay.open(client.currentScreen, client.player.getInventory().getStack(0));
                }
            }
            case 100 -> overlayClick(0, 2);
            case 118 -> overlayClick(1, 2);
            case 136 -> com.arnestyles.client.gui.ItemEditOverlay.click(
                com.arnestyles.client.gui.ItemEditOverlay.doneCenterX(), com.arnestyles.client.gui.ItemEditOverlay.doneCenterY(), 0);
            case 185 -> {
                var pearl = com.arnestyles.client.mods.ItemStyle.edit(net.minecraft.item.Items.ENDER_PEARL);
                pearl.name = 0x3DFFD0;
                pearl.highlight = 0x55FFFF;
                var crystal = com.arnestyles.client.mods.ItemStyle.edit(net.minecraft.item.Items.END_CRYSTAL);
                crystal.name = 0xFF66D9;
                crystal.highlight = com.arnestyles.client.mods.ItemStyle.RAINBOW;
                var gapple = com.arnestyles.client.mods.ItemStyle.edit(net.minecraft.item.Items.GOLDEN_APPLE);
                gapple.highlight = 0xFFE14D;
                com.arnestyles.client.mods.ItemStyle.changed();
            }
            case 230 -> {
                expected = null;
                client.setScreen(null);
            }
            case 262 -> {
                expected = new com.arnestyles.client.gui.ItemRulesScreen(null);
                client.setScreen(expected);
                mouseX = -1;
            }
            default -> {
            }
        }
        // Maus weich zum Ziel bewegen
        var screen = client.currentScreen;
        if (screen instanceof net.minecraft.client.gui.screen.ingame.HandledScreen<?> handled) {
            var acc = (com.arnestyles.client.mixin.HandledScreenAccessor) handled;
            int left = acc.arnestyles$getX();
            int top = acc.arnestyles$getY();
            if (t < 88) {
                targetX = left + 8 + 8;
                targetY = top + 142 + 8;
            } else if (t < 140) {
                if (t >= 92 && t < 110) {
                    targetX = com.arnestyles.client.gui.ItemEditOverlay.swatchCenterX(2);
                    targetY = com.arnestyles.client.gui.ItemEditOverlay.swatchCenterY(0);
                } else if (t >= 110 && t < 126) {
                    targetX = com.arnestyles.client.gui.ItemEditOverlay.swatchCenterX(2);
                    targetY = com.arnestyles.client.gui.ItemEditOverlay.swatchCenterY(1);
                } else if (t >= 126) {
                    targetX = com.arnestyles.client.gui.ItemEditOverlay.doneCenterX();
                    targetY = com.arnestyles.client.gui.ItemEditOverlay.doneCenterY();
                }
            } else if (t < 185) {
                targetX = left + 8 + 2 * 18 + 8;
                targetY = top + 142 + 8;
            } else if (t < 208) {
                targetX = left + 8 + 6 * 18 + 8;
                targetY = top + 142 + 8;
            } else {
                targetX = left + 8 + 7 * 18 + 8;
                targetY = top + 142 + 8;
            }
            moveMouse(client);
        } else if (screen instanceof com.arnestyles.client.gui.ItemRulesScreen rules) {
            targetX = rules.width / 2.0 + 40;
            targetY = rules.height / 2.0 - 70;
            moveMouse(client);
        }
        if (t >= 2) {
            String name = String.format(Locale.ROOT, "itemshow-%04d-%s.png", frame++, caption);
            ScreenshotRecorder.saveScreenshot(client.runDirectory, name, client.getFramebuffer(), 1, m -> { });
        }
    }

    private static void overlayClick(int row, int index) {
        com.arnestyles.client.gui.ItemEditOverlay.click(com.arnestyles.client.gui.ItemEditOverlay.swatchCenterX(index),
            com.arnestyles.client.gui.ItemEditOverlay.swatchCenterY(row), 0);
    }

    private static void moveMouse(MinecraftClient client) {
        if (mouseX < 0) {
            mouseX = targetX;
            mouseY = targetY;
        }
        mouseX += (targetX - mouseX) * 0.45;
        mouseY += (targetY - mouseY) * 0.45;
        // Feste GUI-Position, damit echte Mausbewegungen die Aufnahme nicht stoeren
        DemoMouse.active = true;
        DemoMouse.x = mouseX;
        DemoMouse.y = mouseY;
    }

    private static void stop(MinecraftClient client) {
        ArneStyles.LOGGER.info("FxDemo fertig.");
        // Die Demo toetet Schweine und schaltet dafuer "Nur bei Spielern" aus; danach wieder zuruecksetzen.
        ConfigManager.get().killOnlyPlayers = true;
        ConfigManager.save();
        step = 99;
        client.scheduleStop();
    }
}
