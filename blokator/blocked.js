import { getState, todayKey, isLocked, fmtDuration, t, localize } from './common.js';

const QUOTES = [1, 2, 3, 4, 5, 6, 7, 8].map((i) => t(`quote${i}`));

const params = new URLSearchParams(location.search);
const site = params.get('s') || '';
const href = location.href;
const target = href.includes('&u=') ? href.slice(href.indexOf('&u=') + 3) : '';
const $ = (id) => document.getElementById(id);

localize();
document.title = t('blockedTitle', site);
$('heading').textContent = t('isBlocked', site);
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
  $('count').textContent = t('attemptsToday', n, total);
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
    body.innerHTML = '<p><span class="pill red"></span></p><p></p>';
    body.querySelector('.pill').textContent = t('strictPill');
    body.querySelectorAll('p')[1].textContent = t('strictNoUnlock', fmtDuration(st.lockUntil - Date.now()));
    return;
  }
  if (used >= s.maxUnlocksPerDay) {
    body.innerHTML = '<p></p>';
    body.firstChild.textContent = t('noUnlocksLeft', used, s.maxUnlocksPerDay);
    return;
  }

  let left = s.waitSeconds;
  body.innerHTML = `<p class="muted small"></p><div id="timer">${left}</div>`;
  body.firstChild.textContent = t('waitInfo', used, s.maxUnlocksPerDay);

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
      <p class="small muted">${t('typePhrase')}</p>
      <div id="phraseTarget"></div>
      <input id="phrase" autocomplete="off" spellcheck="false">
      <div class="row">
        <label>${t('unlockFor')} <select id="minutes">${opts}</select></label>
        <button class="primary" id="go" disabled>${t('unlock')}</button>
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
      if (!res?.ok) { $('err').textContent = res?.error || t('error'); return; }
      location.replace(target || `https://${site}`);
    };
  }
};
