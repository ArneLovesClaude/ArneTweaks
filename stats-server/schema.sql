-- Anonyme Nutzungszahlen fuer ArneTweaks.
-- Gespeichert wird nur eine zufaellige ID (nicht die Minecraft-UUID), keine IP, kein Name.
CREATE TABLE IF NOT EXISTS clients (
    id          TEXT PRIMARY KEY,   -- zufaellige ID aus der Mod-Config
    first_seen  INTEGER NOT NULL,   -- Unix-Sekunden
    last_seen   INTEGER NOT NULL,
    mod_version TEXT NOT NULL,
    mc_version  TEXT NOT NULL
);
CREATE INDEX IF NOT EXISTS clients_last_seen ON clients (last_seen);

-- Zaehler, die das Loeschen alter IDs ueberleben (z. B. "Nutzer insgesamt")
CREATE TABLE IF NOT EXISTS counters (
    name  TEXT PRIMARY KEY,
    value INTEGER NOT NULL
);
