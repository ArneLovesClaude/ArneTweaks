// ArneTweaks-Statistik: zaehlt anonym, wie viele Spieler die Mod nutzen und wie viele gerade im Spiel sind.
// Die Mod schickt alle 5 Minuten (nur waehrend man in einer Welt ist) {id, mod, mc} an POST /ping.
// Die Zahlen sieht nur Arne unter GET /stats?key=<STATS_KEY>.
// Gespeichert werden keine IP-Adressen, keine Namen und keine Minecraft-UUIDs.

const ONLINE_WINDOW = 10 * 60;          // "gerade online": Ping in den letzten 10 Minuten
const KEEP_DAYS = 30;                   // aeltere IDs werden taeglich geloescht
const ID_PATTERN = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;
const VERSION_PATTERN = /^[0-9A-Za-z.+_-]{1,32}$/;

export default {
    async fetch(request, env) {
        const url = new URL(request.url);
        if (url.pathname === "/ping" && request.method === "POST") {
            return ping(request, env);
        }
        if (url.pathname === "/stats" && request.method === "GET") {
            return stats(url, env);
        }
        return new Response("Not found", { status: 404 });
    },

    // Cron (siehe wrangler.toml): alte IDs loeschen, damit nichts ewig gespeichert bleibt
    async scheduled(event, env) {
        const cutoff = now() - KEEP_DAYS * 86400;
        await env.DB.prepare("DELETE FROM clients WHERE last_seen < ?").bind(cutoff).run();
    },
};

async function ping(request, env) {
    const text = await request.text();
    if (text.length > 512) {
        return new Response("Too large", { status: 413 });
    }
    let data;
    try {
        data = JSON.parse(text);
    } catch {
        return new Response("Bad request", { status: 400 });
    }
    const id = String(data.id || "").toLowerCase();
    const mod = String(data.mod || "");
    const mc = String(data.mc || "");
    if (!ID_PATTERN.test(id) || !VERSION_PATTERN.test(mod) || !VERSION_PATTERN.test(mc)) {
        return new Response("Bad request", { status: 400 });
    }

    const t = now();
    const inserted = await env.DB
        .prepare("INSERT OR IGNORE INTO clients (id, first_seen, last_seen, mod_version, mc_version) VALUES (?, ?, ?, ?, ?)")
        .bind(id, t, t, mod, mc)
        .run();
    if (inserted.meta.changes > 0) {
        // Neue ID: Gesamtzahl hochzaehlen (bleibt auch, wenn die ID spaeter geloescht wird)
        await env.DB
            .prepare("INSERT INTO counters (name, value) VALUES ('total', 1) ON CONFLICT(name) DO UPDATE SET value = value + 1")
            .run();
    } else {
        await env.DB
            .prepare("UPDATE clients SET last_seen = ?, mod_version = ?, mc_version = ? WHERE id = ?")
            .bind(t, mod, mc, id)
            .run();
    }
    return new Response(null, { status: 204 });
}

async function stats(url, env) {
    if (!env.STATS_KEY || !sameText(url.searchParams.get("key") || "", env.STATS_KEY)) {
        return new Response("Not found", { status: 404 });
    }
    const t = now();
    const count = (since) => env.DB.prepare("SELECT COUNT(*) AS n FROM clients WHERE last_seen >= ?").bind(since);
    const [online, day, week, month, total, versions, mcVersions] = await env.DB.batch([
        count(t - ONLINE_WINDOW),
        count(t - 86400),
        count(t - 7 * 86400),
        count(t - KEEP_DAYS * 86400),
        env.DB.prepare("SELECT value AS n FROM counters WHERE name = 'total'"),
        env.DB.prepare("SELECT mod_version AS v, COUNT(*) AS n FROM clients WHERE last_seen >= ? GROUP BY mod_version ORDER BY n DESC").bind(t - 7 * 86400),
        env.DB.prepare("SELECT mc_version AS v, COUNT(*) AS n FROM clients WHERE last_seen >= ? GROUP BY mc_version ORDER BY n DESC").bind(t - 7 * 86400),
    ]);
    const n = (r) => (r.results[0] ? r.results[0].n : 0);
    const result = {
        online: n(online),
        last24h: n(day),
        last7d: n(week),
        last30d: n(month),
        total: n(total),
        modVersions7d: versions.results,
        mcVersions7d: mcVersions.results,
    };
    if (url.searchParams.get("format") === "json") {
        return Response.json(result, { headers: { "cache-control": "no-store" } });
    }
    return new Response(page(result), {
        headers: { "content-type": "text/html; charset=utf-8", "cache-control": "no-store" },
    });
}

function page(s) {
    const tile = (label, value) => `<div class="tile"><div class="v">${value}</div><div class="l">${label}</div></div>`;
    const rows = (list) => list.map((r) => `<tr><td>${esc(r.v)}</td><td>${r.n}</td></tr>`).join("") || "<tr><td colspan=2>noch keine Daten</td></tr>";
    return `<!doctype html><html lang="de"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1"><meta http-equiv="refresh" content="60">
<meta name="robots" content="noindex"><title>ArneTweaks Statistik</title>
<style>
body{margin:0;padding:24px 16px;font-family:system-ui,sans-serif;background:#121417;color:#e8e8e8}
main{max-width:720px;margin:0 auto}h1{font-size:22px;margin:0 0 4px}p{color:#9aa0a6;margin:0 0 20px;font-size:14px}
.grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(130px,1fr));gap:12px;margin-bottom:24px}
.tile{background:#1d2126;border-radius:10px;padding:16px}.v{font-size:30px;font-weight:700}.l{color:#9aa0a6;font-size:13px;margin-top:4px}
.tile:first-child .v{color:#4ade80}h2{font-size:16px;margin:20px 0 8px}
table{width:100%;border-collapse:collapse;font-size:14px}td{padding:6px 8px;border-bottom:1px solid #2a2f35}td:last-child{text-align:right}
</style></head><body><main>
<h1>ArneTweaks Statistik</h1><p>Aktualisiert sich jede Minute. Anonym: nur zufaellige IDs, keine Namen, keine IPs.</p>
<div class="grid">${tile("gerade im Spiel", s.online)}${tile("letzte 24 Stunden", s.last24h)}${tile("letzte 7 Tage", s.last7d)}${tile("letzte 30 Tage", s.last30d)}${tile("insgesamt", s.total)}</div>
<h2>Mod-Versionen (7 Tage)</h2><table>${rows(s.modVersions7d)}</table>
<h2>Minecraft-Versionen (7 Tage)</h2><table>${rows(s.mcVersions7d)}</table>
</main></body></html>`;
}

function esc(text) {
    return String(text).replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]);
}

// Vergleich ohne frueh abzubrechen (Schluessel nicht per Zeitmessung erratbar)
function sameText(a, b) {
    if (a.length !== b.length) {
        return false;
    }
    let diff = 0;
    for (let i = 0; i < a.length; i++) {
        diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
    }
    return diff === 0;
}

function now() {
    return Math.floor(Date.now() / 1000);
}
