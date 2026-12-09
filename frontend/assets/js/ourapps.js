// "Iba pang apps namin" sa pinakababa ng Settings: listahan sa ../store/apps.json, download mula sa GitHub Releases.
(function () {
  const box = document.getElementById('ourApps'); if (!box) return;
  const en = () => (window.VK_PREFS && VK_PREFS.get().lang === 'en');
  const esc = s => String(s || '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  async function urlFor(app, d) {
    const fb = `https://github.com/${app.repo}/releases/latest`;
    try {
      const r = await fetch(`https://api.github.com/repos/${app.repo}/releases?per_page=20`, { headers: { Accept: 'application/vnd.github+json' } });
      if (!r.ok) return fb;
      for (const rel of await r.json()) {
        if (rel.draft) continue;
        const a = (rel.assets || []).find(a => (d.asset && a.name === d.asset) || (d.suffix && a.name.endsWith(d.suffix)));
        if (a) return a.browser_download_url;
      }
    } catch (e) {}
    return fb;
  }
  fetch('../store/apps.json?t=' + Math.floor(Date.now() / 3600000)).then(r => r.json()).then(j => {
    const apps = j.apps || [];
    box.innerHTML = apps.map((a, i) => `<div class="oa-row">
      <img class="oa-logo" src="../store/${esc(a.logo)}" alt="" loading="lazy">
      <div class="oa-txt"><b data-notr>${esc(en() && a.name_en ? a.name_en : a.name)}</b><small data-notr>${esc(en() && a.desc_en ? a.desc_en : a.desc)}</small>
        <div class="oa-btns">${a.soon ? `<span class="oa-chip">${en() ? 'Coming soon' : 'Malapit na'}</span>` : ''}${(a.downloads || []).map((d, k) =>
          `<button class="oa-chip ${d.label === 'Android' ? 'pri' : ''}" data-a="${i}" data-d="${k}">⬇ ${esc(d.label)}</button>`).join('')}${a.web ? `<a class="oa-chip" href="${esc(a.web)}" target="_blank" rel="noopener">Web</a>` : ''}</div>
      </div></div>`).join('');
    box.addEventListener('click', async e => {
      const b = e.target.closest('button[data-a]'); if (!b || b.disabled) return;
      const a = apps[+b.dataset.a], d = a.downloads[+b.dataset.d];
      const old = b.textContent; b.disabled = true; b.textContent = en() ? 'Finding…' : 'Hinahanap…';
      const u = await urlFor(a, d);
      b.disabled = false; b.textContent = old;
      location.href = u;
    });
  }).catch(() => { box.innerHTML = `<p class="oa-msg">${en() ? 'Could not load the list.' : 'Hindi makuha ang listahan.'}</p>`; });
})();
