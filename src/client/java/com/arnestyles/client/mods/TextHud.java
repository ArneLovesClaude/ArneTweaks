package com.arnestyles.client.mods;

import com.arnestyles.client.config.ArneStylesConfig;
import com.arnestyles.client.config.ConfigManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import org.jspecify.annotations.Nullable;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Eigener Text im HUD: bis zu 8 Zeilen mit Platzhaltern wie {fps}, {ping} oder {biome} und Farbcodes wie &a.
 * Ersatz fuer CustomHud (seit 3.7.1 nicht mehr in ArneTweaks). Die Zeilen werden einmal pro Tick gebaut,
 * beim Zeichnen wird nur noch gemalt.
 */
public final class TextHud {
    public static final int MAX_LINES = 8;
    public static final int MAX_LENGTH = 120;
    public static final List<String> DEFAULT_LINES = List.of(
        "&b{fps} &fFPS  &7{ping} ms",
        "&f{x} {y} {z}  &7{dir}",
        "&a{biome}"
    );

    /** Alle Platzhalter in der Reihenfolge, wie sie im Editor stehen. */
    public static final String[] PLACEHOLDERS = {
        "fps", "ping", "cps", "lcps", "rcps", "combo",
        "x", "y", "z", "dir", "biome", "light", "speed",
        "health", "hearts", "hunger", "armor", "level",
        "totems", "pearls", "gaps", "crystals", "item", "durability",
        "time", "date", "day", "worldtime", "server", "players", "name", "memory"
    };

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    /** Fertige Zeilen (Platzhalter ersetzt, Farbcodes als Paragraphen-Zeichen). */
    private static final List<String> LINES = new ArrayList<>();
    private static final StringBuilder BUILDER = new StringBuilder(256);
    private static int width;

    // Werte, die nicht jeden Tick neu gebaut werden muessen
    private static @Nullable RegistryKey<Biome> lastBiome;
    private static String biomeName = "";
    private static String dirName = "";
    private static String lastDir = "";
    private static String playerName = "";

    private static double lastX;
    private static double lastY;
    private static double lastZ;
    private static boolean hasLast;
    private static double speed;

    private static int totems;
    private static int pearls;
    private static int gaps;
    private static int crystals;

    private TextHud() {
    }

    public static boolean active() {
        return ConfigManager.get().modEnabled && ConfigManager.get().textHud;
    }

    /** Zeilen aus der Config pruefen: nicht null, hoechstens 8 Zeilen mit je 120 Zeichen. */
    public static List<String> sanitize(@Nullable List<String> lines) {
        if (lines == null) {
            return new ArrayList<>(DEFAULT_LINES);
        }
        List<String> out = new ArrayList<>();
        for (String line : lines) {
            if (out.size() >= MAX_LINES) {
                break;
            }
            String clean = line == null ? "" : line.replace('\n', ' ').replace('\u00a7', '&');
            out.add(clean.length() > MAX_LENGTH ? clean.substring(0, MAX_LENGTH) : clean);
        }
        // Leere Zeilen am Ende weglassen
        while (!out.isEmpty() && out.get(out.size() - 1).isBlank()) {
            out.remove(out.size() - 1);
        }
        return out;
    }

    public static void tick(MinecraftClient client) {
        if (!active() && !HudLayout.editing) {
            hasLast = false;
            return;
        }
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null) {
            hasLast = false;
            LINES.clear();
            return;
        }
        updateValues(client, player);
        List<String> source = ConfigManager.get().textHudLines;
        LINES.clear();
        width = 0;
        TextRenderer font = client.textRenderer;
        for (String line : source) {
            String built = build(client, player, line);
            LINES.add(built);
            width = Math.max(width, font.getWidth(built));
        }
    }

    private static void updateValues(MinecraftClient client, ClientPlayerEntity player) {
        double x = player.getX();
        double y = player.getY();
        double z = player.getZ();
        if (hasLast) {
            double dx = x - lastX;
            double dy = y - lastY;
            double dz = z - lastZ;
            speed = speed * 0.6 + Math.sqrt(dx * dx + dy * dy + dz * dz) * 20.0 * 0.4;
        }
        lastX = x;
        lastY = y;
        lastZ = z;
        hasLast = true;

        var biome = client.world.getBiome(player.getBlockPos()).getKey().orElse(null);
        if (biome != lastBiome) {
            lastBiome = biome;
            if (biome == null) {
                biomeName = "?";
            } else {
                Identifier id = biome.getValue();
                biomeName = Text.translatable("biome." + id.getNamespace() + "." + id.getPath()).getString();
            }
        }
        String dir = player.getHorizontalFacing().asString();
        if (!dir.equals(lastDir)) {
            lastDir = dir;
            dirName = Text.translatable("arnestyles.hud.dir." + dir).getString();
        }
        if (playerName.isEmpty()) {
            playerName = player.getName().getString();
        }

        totems = 0;
        pearls = 0;
        gaps = 0;
        crystals = 0;
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.size(); i++) {
            ItemStack stack = inventory.getStack(i);
            Item item = stack.getItem();
            if (item == Items.TOTEM_OF_UNDYING) {
                totems += stack.getCount();
            } else if (item == Items.ENDER_PEARL) {
                pearls += stack.getCount();
            } else if (item == Items.GOLDEN_APPLE || item == Items.ENCHANTED_GOLDEN_APPLE) {
                gaps += stack.getCount();
            } else if (item == Items.END_CRYSTAL) {
                crystals += stack.getCount();
            }
        }
    }

    /** Eine Zeile bauen: Platzhalter ersetzen und &-Farbcodes in Minecraft-Farbcodes umwandeln. */
    private static String build(MinecraftClient client, ClientPlayerEntity player, String line) {
        StringBuilder sb = BUILDER;
        sb.setLength(0);
        int n = line.length();
        for (int i = 0; i < n; i++) {
            char c = line.charAt(i);
            if (c == '&' && i + 1 < n && isFormatCode(line.charAt(i + 1))) {
                sb.append('\u00a7').append(Character.toLowerCase(line.charAt(i + 1)));
                i++;
                continue;
            }
            if (c == '{') {
                int end = line.indexOf('}', i + 1);
                if (end > i + 1 && end - i <= 16) {
                    String key = line.substring(i + 1, end).toLowerCase(Locale.ROOT);
                    if (append(sb, client, player, key)) {
                        i = end;
                        continue;
                    }
                }
            }
            sb.append(c);
        }
        return sb.toString();
    }

    private static boolean isFormatCode(char c) {
        return (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F')
            || (c >= 'k' && c <= 'o') || (c >= 'K' && c <= 'O') || c == 'r' || c == 'R';
    }

    /** Wert eines Platzhalters anhaengen. false, wenn es den Platzhalter nicht gibt (dann bleibt der Text stehen). */
    private static boolean append(StringBuilder sb, MinecraftClient client, ClientPlayerEntity player, String key) {
        switch (key) {
            case "fps" -> sb.append(client.getCurrentFps());
            case "ping" -> sb.append(InfoHud.ping(client));
            case "cps" -> sb.append(InfoHud.leftCps()).append(" | ").append(InfoHud.rightCps());
            case "lcps" -> sb.append(InfoHud.leftCps());
            case "rcps" -> sb.append(InfoHud.rightCps());
            case "combo" -> sb.append(InfoHud.combo());
            case "x" -> sb.append(player.getBlockX());
            case "y" -> sb.append(player.getBlockY());
            case "z" -> sb.append(player.getBlockZ());
            case "dir" -> sb.append(dirName);
            case "biome" -> sb.append(biomeName);
            case "light" -> {
                BlockPos pos = player.getBlockPos();
                sb.append(client.world == null ? 0 : client.world.getLightLevel(pos));
            }
            case "speed" -> sb.append(String.format(Locale.ROOT, "%.1f", speed));
            case "health" -> sb.append((int) Math.ceil(player.getHealth() + player.getAbsorptionAmount()));
            case "hearts" -> sb.append(String.format(Locale.ROOT, "%.1f", (player.getHealth() + player.getAbsorptionAmount()) / 2.0f));
            case "hunger" -> sb.append(player.getHungerManager().getFoodLevel());
            case "armor" -> sb.append(player.getArmor());
            case "level" -> sb.append(player.experienceLevel);
            case "totems" -> sb.append(totems);
            case "pearls" -> sb.append(pearls);
            case "gaps" -> sb.append(gaps);
            case "crystals" -> sb.append(crystals);
            case "item" -> {
                ItemStack held = player.getMainHandStack();
                sb.append(held.isEmpty() ? "-" : held.getName().getString());
            }
            case "durability" -> {
                ItemStack held = player.getMainHandStack();
                if (held.isDamageable() && held.getMaxDamage() > 0) {
                    sb.append(held.getMaxDamage() - held.getDamage());
                } else {
                    sb.append('-');
                }
            }
            case "time" -> sb.append(LocalDateTime.now().format(TIME));
            case "date" -> sb.append(LocalDateTime.now().format(DATE));
            case "day" -> sb.append(client.world == null ? 0 : client.world.getTimeOfDay() / 24000L);
            case "worldtime" -> sb.append(client.world == null ? "" : WorldVisuals.clock(Math.floorMod(client.world.getTimeOfDay(), 24000L)));
            case "server" -> {
                ServerInfo entry = client.getCurrentServerEntry();
                sb.append(client.isInSingleplayer() ? Text.translatable("arnestyles.hud.server_singleplayer").getString()
                    : entry != null ? entry.address : "?");
            }
            case "players" -> sb.append(client.getNetworkHandler() == null ? 0 : client.getNetworkHandler().getPlayerList().size());
            case "name" -> sb.append(playerName);
            case "memory" -> {
                Runtime rt = Runtime.getRuntime();
                long used = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L);
                sb.append(used).append('/').append(rt.maxMemory() / (1024L * 1024L)).append(" MB");
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /** Aus dem Info-HUD: alle Zeilen als ein verschiebbarer Block. */
    public static void render(DrawContext context, MinecraftClient client) {
        if (!active()) {
            return;
        }
        TextRenderer font = client.textRenderer;
        boolean preview = LINES.isEmpty() && HudLayout.editing;
        if (LINES.isEmpty() && !preview) {
            return;
        }
        int lineCount = preview ? 1 : LINES.size();
        int w = (preview ? font.getWidth("{fps} FPS") : width) + 6;
        int h = lineCount * 10 + 3;
        int x = 4;
        int y = context.getScaledWindowHeight() / 2 + 30;
        HudLayout.begin(context, HudLayout.Element.CUSTOM_TEXT, x, y, w, h);
        try {
            HudStyle.background(context, x, y, x + w, y + h);
            int color = HudStyle.text();
            if (preview) {
                HudStyle.text(context, font, "{fps} FPS", x + 3, y + 2, color);
            } else {
                for (int i = 0; i < LINES.size(); i++) {
                    HudStyle.text(context, font, LINES.get(i), x + 3, y + 2 + i * 10, color);
                }
            }
        } finally {
            HudLayout.end(context);
        }
    }

    /** Fuer den Editor: Vorschau einer einzelnen Zeile mit echten Werten (oder die Zeile selbst ohne Welt). */
    public static String preview(MinecraftClient client, String line) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null) {
            return line.replace('&', '\u00a7');
        }
        if (!hasLast) {
            updateValues(client, player);
        }
        return build(client, player, line);
    }

    /** Alle Zeilen der Config ersetzen (aus dem Editor). */
    public static void setLines(List<String> lines) {
        ArneStylesConfig config = ConfigManager.get();
        config.textHudLines = sanitize(lines);
        ConfigManager.save();
    }
}
