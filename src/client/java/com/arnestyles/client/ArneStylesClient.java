package com.arnestyles.client;

import net.fabricmc.loader.api.FabricLoader;
import com.arnestyles.client.config.ConfigManager;
import com.arnestyles.client.mods.AppleSkin;
import com.arnestyles.client.mods.ArneShaders;
import com.arnestyles.client.mods.ArmorHud;
import com.arnestyles.client.mods.Comfort;
import com.arnestyles.client.mods.InfoHud;
import com.arnestyles.client.mods.PvpVisuals;
import com.arnestyles.client.mods.PopChams;
import com.arnestyles.client.mods.ShaderPacks;
import com.arnestyles.client.mods.ShieldFix;
import com.arnestyles.client.mods.ShieldStatus;
import com.arnestyles.client.mods.TotemCounter;
import com.arnestyles.client.style.StyleRegistry;
import com.arnestyles.client.style.TintedTextures;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.util.Identifier;

public class ArneStylesClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ConfigManager.load();
        // Muss vor dem ersten Laden der Ressourcen passieren, damit aktive Styles sofort greifen.
        // Fehlende Packs der aktiven Styles werden dafuer zuerst aus GitHub geladen.
        com.arnestyles.client.style.CloudStyles.init();
        StyleRegistry.reload();
        // Datei-Arbeit fuer die Vorschauen des Styles-Menues im Hintergrund vorrechnen (erstes Oeffnen ohne Haenger)
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STARTED.register(
            client -> com.arnestyles.client.gui.StylesScreen.preload());
        ArneKeybinds.register();
        UpdateChecker.register();
        com.arnestyles.client.mods.UsageStats.register();
        OptionsButton.register();
        PopChams.register();
        ShieldFix.register();
        ShieldStatus.register();
        TotemCounter.register();
        AppleSkin.register();
        InfoHud.register();
        com.arnestyles.client.mods.Waypoints.register();
        com.arnestyles.client.mods.SpotifyHud.register();
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STARTED.register(
            com.arnestyles.client.mods.CustomHudBridge::firstSetup);
        com.arnestyles.client.mods.ServerPresets.register();
        PvpVisuals.register();
        com.arnestyles.client.mods.DamageNumbers.register();
        com.arnestyles.client.mods.KillFx.register();
        com.arnestyles.client.mods.ItemStyle.register();
        com.arnestyles.client.gui.ItemEditOverlay.register();
        com.arnestyles.client.mods.KillSounds.register();
        com.arnestyles.client.mods.ScreenFx.register();
        Comfort.register();
        com.arnestyles.client.gui.IntroScreen.register();
        ShaderPacks.ensureDir();
        ArneShaders.writeReadmeIfMissing();
        TintedTextures.registerGrassColors();
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Identifier.of("arnestyles", "armor_hud"), ArmorHud::render);
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Identifier.of("arnestyles", "totem_counter"), TotemCounter::renderHud);
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Identifier.of("arnestyles", "info_hud"), InfoHud::render);
        HudElementRegistry.addLast(Identifier.of("arnestyles", "kill_screen_fx"), com.arnestyles.client.mods.ScreenFx::renderHud);
        // Selbsttest gibt es wie FxDemo nur in der Entwicklung, in der fertigen Jar fehlt die Klasse
        if (FabricLoader.getInstance().isDevelopmentEnvironment()
            && ("1".equals(System.getenv("ARNESTYLES_SELFTEST")) || "1".equals(System.getenv("ARNESTYLES_SHOWCASE")))) {
            SelfTest.register();
        }
        // FxDemo (Showcase-Aufnahmen) gibt es nur in der Entwicklung, in der fertigen Jar fehlt die Klasse
        if (FabricLoader.getInstance().isDevelopmentEnvironment()
            && (System.getenv("ARNESTYLES_FXDEMO") != null || System.getProperty("arnestyles.fxdemo") != null)) {
            FxDemo.register();
        }
    }
}
