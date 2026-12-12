// Relais TVO (lien web uniquement) : transmet une source vidéo au lecteur du navigateur avec l'autorisation CORS.
// Ne stocke rien, ne convertit rien : il recopie les octets demandés (lecture par morceaux).
// Mis en ligne automatiquement par GitHub (Relais web) dès que les clés Cloudflare sont ajoutées.
const ALLOWED = ["https://tvo-app-chi.vercel.app", "https://mansstyle59.github.io"];

function cors(origin) {
  return {
    "Access-Control-Allow-Origin": origin,
    "Access-Control-Allow-Methods": "GET, HEAD, OPTIONS",
    "Access-Control-Allow-Headers": "Range",
    "Access-Control-Expose-Headers": "Content-Range, Content-Length, Accept-Ranges, Content-Type",
    "Vary": "Origin",
  };
}

export default {
  async fetch(req) {
    const origin = req.headers.get("Origin") || "";
    const ok = ALLOWED.includes(origin) || /^https:\/\/tvo-app[a-z0-9-]*\.vercel\.app$/.test(origin);
    if (!ok) return new Response("Accès refusé", { status: 403 });
    if (req.method === "OPTIONS") return new Response(null, { status: 204, headers: cors(origin) });
    if (req.method !== "GET" && req.method !== "HEAD") return new Response("Méthode refusée", { status: 405, headers: cors(origin) });
    const url = new URL(req.url);
    // Recherche de bande-annonce VF/VOSTFR sur YouTube (TMDB n'a souvent que la VO pour les vieux films)
    if (url.pathname === "/yt") {
      const q = (url.searchParams.get("q") || "").slice(0, 120);
      if (!q) return new Response(JSON.stringify({ results: [] }), { headers: { ...cors(origin), "Content-Type": "application/json" } });
      try {
        const r = await fetch("https://www.youtube.com/results?search_query=" + encodeURIComponent(q) + "&hl=fr&gl=FR",
          { headers: { "User-Agent": "Mozilla/5.0", "Accept-Language": "fr-FR,fr;q=0.9" } });
        const html = await r.text();
        const seen = new Set(), results = [];
        const re = /"videoRenderer":\{"videoId":"([A-Za-z0-9_-]{6,20})","thumbnail":.*?,"title":\{"runs":\[\{"text":"((?:[^"\\]|\\.)*)"/g;
        let m;
        while ((m = re.exec(html)) && results.length < 8) {
          if (seen.has(m[1])) continue; seen.add(m[1]);
          let title = m[2]; try { title = JSON.parse('"' + title + '"'); } catch {}
          results.push({ key: m[1], name: title });
        }
        return new Response(JSON.stringify({ results }), { headers: { ...cors(origin), "Content-Type": "application/json", "Cache-Control": "public, max-age=86400" } });
      } catch { return new Response(JSON.stringify({ results: [] }), { headers: { ...cors(origin), "Content-Type": "application/json" } }); }
    }
    const u = url.searchParams.get("u") || "";
    if (!/^https?:\/\//i.test(u)) return new Response("Lien manquant", { status: 400, headers: cors(origin) });
    const h = new Headers();
    const range = req.headers.get("Range");
    if (range) h.set("Range", range);
    h.set("User-Agent", "Mozilla/5.0");
    let r;
    try { r = await fetch(u, { method: req.method, headers: h, redirect: "follow" }); }
    catch { return new Response("Source injoignable", { status: 502, headers: cors(origin) }); }
    const out = new Headers(cors(origin));
    ["Content-Type", "Content-Length", "Content-Range", "Accept-Ranges"].forEach((k) => { const v = r.headers.get(k); if (v) out.set(k, v); });
    return new Response(r.body, { status: r.status, headers: out });
  },
};
