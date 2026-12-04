/* Démarrage : utilise la dernière version téléchargée de TVO si elle est plus récente que celle installée. */
(function () {
  // Mode clair / sombre appliqué tout de suite, avant l'affichage (pas de flash)
  try {
    var m = JSON.parse(localStorage.getItem("tvo.mode") || '"auto"');
    var light = m === "light" || (m !== "dark" && window.matchMedia && window.matchMedia("(prefers-color-scheme: light)").matches);
    document.documentElement.setAttribute("data-mode", light ? "light" : "dark");
  } catch (e) { /* sombre par défaut */ }
  // Filet de sécurité au niveau du chargeur : fonctionne même si app.js ne démarre pas.
  window.TVO_BOOT_FAILSAFE = setTimeout(function () {
    var splash = document.getElementById("splash");
    if (!splash) return;
    var app = document.getElementById("app");
    if (app && app.children.length) { splash.classList.add("hide"); setTimeout(function () { splash.remove(); }, 500); return; }
    splash.innerHTML = '<img src="logo-tvo.png" alt="TVO"><p style="color:#fff;font-weight:700">Le démarrage prend trop de temps.</p><p style="color:#c9d8ff">Vérifie ta connexion puis réessaie.</p><button id="tvoBootRetry" style="padding:14px 24px;border:0;border-radius:12px;background:#2563eb;color:#fff;font-weight:700">Réessayer</button>';
    var retry = document.getElementById("tvoBootRetry");
    if (retry) retry.addEventListener("click", function () { location.reload(); });
  }, 10000);
  var V = window.TVO_VERSION || { code: 0 };
  var b = null;
  try { b = JSON.parse(localStorage.getItem("tvo.bundle") || "null"); } catch (e) { b = null; }
  if (b && b.code > V.code && b.js && b.css) {
    var link = document.getElementById("css");
    if (link) link.parentNode.removeChild(link);
    var st = document.createElement("style"); st.textContent = b.css; document.head.appendChild(st);
    window.TVO_VERSION = { code: b.code, name: b.name, repo: V.repo, shell: V.code };
    var s = document.createElement("script"); s.text = b.js; document.body.appendChild(s);
  } else {
    // Ancienne version téléchargée devenue inutile (l'appli installée est plus récente) : on la supprime
    if (b) try { localStorage.removeItem("tvo.bundle"); } catch (e) {}
    var s2 = document.createElement("script"); s2.src = "app.js"; document.body.appendChild(s2);
  }
})();
