package com.arnestyles.client.mods;

import com.arnestyles.ArneStyles;
import com.arnestyles.client.config.ConfigManager;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;

/**
 * Anonyme Nutzungszahl: Waehrend man in einer Welt oder auf einem Server ist, meldet die Mod
 * alle 5 Minuten {zufaellige ID, Mod-Version, Minecraft-Version} an den ArneTweaks-Statistik-Server
 * (stats-server/ im Projekt). Daraus entsteht nur die Zahl "gerade im Spiel" bzw. "Nutzer pro Tag".
 * Keine Namen, keine Minecraft-UUID, keine Server-Adressen. Abschaltbar auf der Mods-Seite.
 */
public final class UsageStats {
    private static final String DEFAULT_URL = "https://arnetweaks-stats.arnetweaks.workers.dev/ping";
    /** Ein Ping pro 5 Minuten (20 Ticks pro Sekunde). */
    private static final int INTERVAL_TICKS = 5 * 60 * 20;
    private static final Pattern ID_PATTERN = Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}");

    private static int ticks;
    private static @Nullable String url;
    private static @Nullable HttpClient http;
    private static @Nullable String body;

    private UsageStats() {
    }

    public static void register() {
        url = targetUrl();
        if (url == null) {
            return;
        }
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            ticks = 0;
            send();
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.world == null) {
                return;
            }
            if (++ticks >= INTERVAL_TICKS) {
                ticks = 0;
                send();
            }
        });
    }

    /**
     * Adresse des Servers. In der Entwicklungsumgebung (runClient) wird nichts gezaehlt,
     * ausser ARNESTYLES_STATS_URL ist gesetzt (Test, z. B. mit "wrangler dev").
     */
    private static @Nullable String targetUrl() {
        String custom = System.getenv("ARNESTYLES_STATS_URL");
        if (custom != null && !custom.isBlank()) {
            boolean local = custom.startsWith("http://127.0.0.1:") || custom.startsWith("http://localhost:");
            return custom.startsWith("https://") || local ? custom : null;
        }
        return FabricLoader.getInstance().isDevelopmentEnvironment() ? null : DEFAULT_URL;
    }

    private static void send() {
        if (!ConfigManager.get().usageStats || url == null) {
            return;
        }
        CompletableFuture.runAsync(UsageStats::post);
    }

    private static void post() {
        try {
            if (body == null) {
                body = "{\"id\":\"" + clientId() + "\",\"mod\":\"" + version(ArneStyles.MOD_ID)
                    + "\",\"mc\":\"" + version("minecraft") + "\"}";
            }
            if (http == null) {
                http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6)).build();
            }
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .header("User-Agent", "ArneTweaks")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
            http.send(request, HttpResponse.BodyHandlers.discarding());
        } catch (Exception e) {
            // Kein Internet oder Server weg: egal, beim naechsten Mal wieder
            ArneStyles.LOGGER.debug("Nutzungszahl nicht gesendet: {}", e.toString());
        }
    }

    /**
     * Zufaellige ID, einmal erzeugt und in config/arnestyles/stats-id.txt gespeichert.
     * Eigene Datei statt der Haupt-Config, damit sie nicht in geteilten Presets landet.
     */
    private static String clientId() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("arnestyles").resolve("stats-id.txt");
        try {
            if (Files.isRegularFile(file)) {
                String saved = Files.readString(file, StandardCharsets.UTF_8).trim();
                if (ID_PATTERN.matcher(saved).matches()) {
                    return saved;
                }
            }
            String id = UUID.randomUUID().toString();
            Files.createDirectories(file.getParent());
            Files.writeString(file, id, StandardCharsets.UTF_8);
            return id;
        } catch (Exception e) {
            return UUID.randomUUID().toString();
        }
    }

    /** Versionsnummer ohne Zeichen, die der Server ablehnt (z. B. Leerzeichen). */
    private static String version(String modId) {
        String v = FabricLoader.getInstance().getModContainer(modId)
            .map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("0");
        v = v.replaceAll("[^0-9A-Za-z.+_-]", "");
        return v.isEmpty() ? "0" : v.length() > 32 ? v.substring(0, 32) : v;
    }
}
