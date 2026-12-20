package com.arnestyles.client.style;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Ordner austauschen, auch wenn gerade ein anderes Programm hineinschaut.
 *
 * Windows verweigert das Umbenennen eines Ordners ("Zugriff verweigert"), solange irgendein Programm eine Datei
 * oder einen Unterordner darin offen hat. Launcher, die den Config-Ordner ueberwachen, und Virenscanner tun genau
 * das direkt nach dem Entpacken. Deshalb wird es ein paar Sekunden lang wiederholt und sonst kopiert.
 * Nur im Hintergrund aufrufen, das kann dauern.
 */
final class StyleFolders {
    private static final long RETRY_MILLIS = 5000;
    private static final long PAUSE_MILLIS = 100;

    private StyleFolders() {
    }

    /**
     * Ersetzt target durch den fertigen Ordner temp. Die Datei marker (liegt direkt in temp) heisst "vollstaendig"
     * und kommt beim Kopieren als letzte an: Bricht es vorher ab, gilt target weiter als unvollstaendig.
     */
    static void replace(Path temp, Path target, String marker) throws IOException {
        retry(() -> deleteTree(target));
        try {
            retry(() -> Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE));
            return;
        } catch (IOException e) {
            copyTree(temp, target, marker);
        }
        try {
            deleteTree(temp);
        } catch (IOException e) {
            // Reste stoeren nicht, der Ordner wird beim naechsten Download ersetzt
        }
    }

    static void deleteTree(Path dir) throws IOException {
        if (!Files.exists(dir)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(dir)) {
            for (Path path : walk.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    private static void copyTree(Path from, Path to, String marker) throws IOException {
        Path markerFile = from.resolve(marker);
        List<Path> paths;
        try (Stream<Path> walk = Files.walk(from)) {
            paths = walk.filter(path -> !path.equals(markerFile)).toList();
        }
        for (Path path : paths) {
            Path copy = to.resolve(from.relativize(path).toString());
            if (Files.isDirectory(path)) {
                Files.createDirectories(copy);
            } else {
                Files.copy(path, copy, StandardCopyOption.REPLACE_EXISTING);
            }
        }
        Files.copy(markerFile, to.resolve(marker), StandardCopyOption.REPLACE_EXISTING);
    }

    private interface Step {
        void run() throws IOException;
    }

    private static void retry(Step step) throws IOException {
        long end = System.nanoTime() + RETRY_MILLIS * 1_000_000L;
        while (true) {
            try {
                step.run();
                return;
            } catch (AtomicMoveNotSupportedException e) {
                throw e;
            } catch (IOException e) {
                if (System.nanoTime() > end) {
                    throw e;
                }
            }
            try {
                Thread.sleep(PAUSE_MILLIS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("Abgebrochen", e);
            }
        }
    }
}
