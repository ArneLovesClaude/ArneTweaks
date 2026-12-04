# ArneTweaks-Statistik (Cloudflare Worker)

Zählt anonym, wie viele Leute ArneTweaks nutzen und wie viele gerade im Spiel sind.

- Die Mod (`UsageStats.java`) schickt alle 5 Minuten, solange man in einer Welt ist, `{id, mod, mc}` an `POST /ping`.
  `id` ist eine zufällige ID aus `config/arnestyles/stats-id.txt`, nicht die Minecraft-UUID.
- Gespeichert werden nur ID, Versionen und Zeitpunkte. Keine IP-Adressen, keine Namen.
  IDs, die sich 30 Tage nicht melden, löscht ein täglicher Cron.
- In der Mod abschaltbar: Mods-Seite → Statistik → „Anonym mitzählen“.
- In der Entwicklungsumgebung (`runClient`) wird nichts gesendet, außer `ARNESTYLES_STATS_URL` ist gesetzt.

## Zahlen ansehen

`https://arnetweaks-stats.arnetweaks.workers.dev/stats?key=<Schlüssel>`
(mit `&format=json` als JSON). Der Schlüssel liegt in `%USERPROFILE%\.arnetweaks\stats-key.txt`
und gehört nicht ins Repo. Ohne richtigen Schlüssel antwortet die Seite mit 404.

## Ändern und hochladen

Node.js muss installiert sein. Im Ordner `stats-server`:

```powershell
npm install
npx wrangler deploy
```

- Tabellen: `schema.sql` (`npx wrangler d1 execute arnetweaks-stats --remote --file=schema.sql`)
- Neuer Schlüssel: `npx wrangler secret put STATS_KEY`
- Kostenloser Tarif reicht: 100.000 Anfragen pro Tag, das sind rund 350 Spieler, die 24 Stunden durchspielen.
