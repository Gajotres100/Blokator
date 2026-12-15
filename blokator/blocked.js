import { getState, todayKey, isLocked, fmtDuration } from './common.js';

const QUOTES = [
  'Ovo nije pauza. Ovo je navika.',
  'Što si zapravo htio napraviti prije nego si otvorio ovu karticu?',
  'Za pet minuta nećeš se sjetiti ničega što si tu pročitao.',
  'Dosada je znak da ti mozak traži nešto bolje. Daj mu to.',
  'Ustani, popij čašu vode, pa se vrati poslu.',
  'Budući ti će ti biti zahvalan za ovih 30 minuta.',
  'Feed je beskonačan. Tvoj dan nije.',
  'Zatvori karticu i napravi jednu malu stvar s popisa.',
];

const params = new URLSearchParams(location.search);
const site = params.get('s') || '';
const href = location.href;
const target = href.includes('&u=') ? href.slice(href.indexOf('&u=') + 3) : '';
const $ = (id) => document.getElementById(id);

document.title = `Blokirano: ${site}`;
$('site').textContent = site;
$('url').textContent = target;
$('quote').textContent = QUOTES[Math.floor(Math.random() * QUOTES.length)];

$('close').onclick = async () => {
  const tab = await chrome.tabs.getCurrent();
  if (tab) chrome.tabs.remove(tab.id); else window.close();
};
$('back').onclick = () => (history.length > 1 ? history.back() : location.replace('chrome://newtab'));

// Statistika pokušaja
(async () => {
  const st = await getState();
  const day = todayKey();
  const stats = st.stats;
  stats[day] = stats[day] || {};
  stats[day][site] = (stats[day][site] || 0) + 1;
  // čuvaj samo zadnjih 60 dana
  const cutoff = todayKey(new Date(Date.now() - 60 * 864e5));
  for (const k of Object.keys(stats)) if (k < cutoff) delete stats[k];
  await chrome.storage.local.set({ stats });
  const n = stats[day][site];
  const total = Object.values(stats[day]).reduce((a, b) => a + b, 0);
  $('count').textContent = `Danas si ovdje pokušao ući ${n}× (ukupno ${total} blokada danas).`;
})();

// Otključavanje s trenjem: čekanje → prepisivanje rečenice → ograničeno vrijeme
$('want').onclick = async () => {
  $('want').style.display = 'none';
  $('unlock').style.display = 'block';
  const body = $('unlockBody');
  const st = await getState();
  const s = st.settings;
  const used = st.unlockCount[todayKey()] || 0;

  if (isLocked(st)) {
    body.innerHTML = `<p><span class="pill red">Strogi način</span></p>
      <p>Sam si se zaključao još <b>${fmtDuration(st.lockUntil - Date.now())}</b>. Nema otključavanja. 💪</p>`;
    return;
  }
  if (used >= s.maxUnlocksPerDay) {
    body.innerHTML = `<p>Danas si već iskoristio sva otključavanja (${used}/${s.maxUnlocksPerDay}). Sutra je novi dan.</p>`;
    return;
  }

  let left = s.waitSeconds;
  body.innerHTML = `<p class="muted small">Otključavanja danas: ${used}/${s.maxUnlocksPerDay}.
    Pričekaj – vrijeme teče samo dok je ova kartica otvorena i vidljiva.</p>
    <div id="timer">${left}</div>`;

  const iv = setInterval(() => {
    if (document.hidden) return;
    left -= 1;
    $('timer').textContent = left;
    if (left <= 0) { clearInterval(iv); showPhrase(); }
  }, 1000);
  if (left <= 0) { clearInterval(iv); showPhrase(); }

  function showPhrase() {
    const opts = Array.from({ length: s.maxUnlockMinutes }, (_, i) => i + 1)
      .filter((m) => m <= 5 || m % 5 === 0 || m === s.maxUnlockMinutes)
      .map((m) => `<option value="${m}" ${m === Math.min(5, s.maxUnlockMinutes) ? 'selected' : ''}>${m} min</option>`)
      .join('');
    body.innerHTML = `
      <p class="small muted">Prepiši rečenicu (lijepljenje ne radi):</p>
      <div id="phraseTarget"></div>
      <input id="phrase" autocomplete="off" spellcheck="false">
      <div class="row">
        <label>Otključaj na <select id="minutes">${opts}</select></label>
        <button class="primary" id="go" disabled>Otključaj</button>
      </div>
      <p class="error small" id="err"></p>`;
    $('phraseTarget').textContent = s.phrase;
    const inp = $('phrase');
    inp.addEventListener('paste', (e) => e.preventDefault());
    inp.addEventListener('drop', (e) => e.preventDefault());
    inp.oninput = () => { $('go').disabled = inp.value.trim() !== s.phrase.trim(); };
    inp.focus();
    $('go').onclick = async () => {
      $('go').disabled = true;
      const res = await chrome.runtime.sendMessage({ type: 'unlock', site, minutes: Number($('minutes').value) });
      if (!res?.ok) { $('err').textContent = res?.error || 'Greška.'; return; }
      location.replace(target || `https://${site}`);
    };
  }
};
