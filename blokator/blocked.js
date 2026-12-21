import { getState, todayKey, isLocked, fmtDuration, t, localize, icon, el, fillIcons } from './common.js';

const QUOTES = [1, 2, 3, 4, 5, 6, 7, 8].map((i) => t(`quote${i}`));

const params = new URLSearchParams(location.search);
const site = params.get('s') || '';
const href = location.href;
const target = href.includes('&u=') ? href.slice(href.indexOf('&u=') + 3) : '';
const $ = (id) => document.getElementById(id);

localize();
fillIcons();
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

// Krug s odbrojavanjem.
function ring(total) {
  const ns = 'http://www.w3.org/2000/svg';
  const R = 70, C = 2 * Math.PI * R;
  const svg = document.createElementNS(ns, 'svg');
  svg.setAttribute('viewBox', '0 0 160 160');
  const mk = (cls) => {
    const c = document.createElementNS(ns, 'circle');
    c.setAttribute('cx', 80); c.setAttribute('cy', 80); c.setAttribute('r', R); c.setAttribute('class', cls);
    return c;
  };
  const bar = mk('bar');
  bar.style.strokeDasharray = C;
  svg.append(mk('track'), bar);
  const num = el('div', { className: 'num', textContent: total });
  const box = el('div', { className: 'ring' }, svg, num);
  box.set = (left) => {
    num.textContent = left;
    bar.style.strokeDashoffset = C * (1 - left / total);
  };
  return box;
}

// Otključavanje s trenjem: čekanje → prepisivanje rečenice → ograničeno vrijeme
$('want').onclick = async () => {
  $('want').style.display = 'none';
  const body = $('unlock');
  body.style.display = 'block';
  const st = await getState();
  const s = st.settings;
  const used = st.unlockCount[todayKey()] || 0;
  const show = (...kids) => { body.replaceChildren(...kids); body.scrollIntoView({ behavior: 'smooth', block: 'center' }); };

  if (isLocked(st)) {
    show(
      el('div', { className: 'row', style: 'justify-content:center' }, icon('lock'), el('strong', {}, t('strictPill'))),
      el('p', { className: 'muted' }, t('strictNoUnlock', fmtDuration(st.lockUntil - Date.now()))),
    );
    return;
  }
  if (used >= s.maxUnlocksPerDay) {
    show(el('p', {}, t('noUnlocksLeft', used, s.maxUnlocksPerDay)));
    return;
  }

  let left = s.waitSeconds;
  if (left <= 0) return showPhrase();
  const r = ring(left);
  show(el('p', { className: 'muted small' }, t('waitInfo', used, s.maxUnlocksPerDay)), r);
  const iv = setInterval(() => {
    if (document.hidden) return; // vrijeme teče samo dok je kartica vidljiva
    left -= 1;
    r.set(left);
    if (left <= 0) { clearInterval(iv); showPhrase(); }
  }, 1000);

  function showPhrase() {
    const opts = Array.from({ length: s.maxUnlockMinutes }, (_, i) => i + 1)
      .filter((m) => m <= 5 || m % 5 === 0 || m === s.maxUnlockMinutes);
    let minutes = opts.filter((m) => m <= 5).pop() || opts[0];
    const chips = el('div', { className: 'chips' });
    const drawChips = () => chips.replaceChildren(...opts.map((m) => {
      const c = el('button', { className: 'chip' + (m === minutes ? ' on' : ''), textContent: t('minutesFmt', m) });
      c.onclick = () => { minutes = m; drawChips(); };
      return c;
    }));
    drawChips();

    const inp = el('input', { id: 'phrase', autocomplete: 'off', spellcheck: false });
    const go = el('button', { className: 'big', textContent: t('unlock'), disabled: true });
    const err = el('p', { className: 'error' });
    show(
      el('p', { className: 'small muted' }, t('typePhrase')),
      el('div', { id: 'phraseTarget' }, s.phrase),
      inp,
      el('p', { className: 'small muted' }, t('unlockFor')),
      chips, go, err,
    );
    inp.addEventListener('paste', (e) => e.preventDefault());
    inp.addEventListener('drop', (e) => e.preventDefault());
    inp.oninput = () => { go.disabled = inp.value.trim() !== s.phrase.trim(); };
    inp.focus();
    go.onclick = async () => {
      go.disabled = true;
      const res = await chrome.runtime.sendMessage({ type: 'unlock', site, minutes });
      if (!res?.ok) { err.textContent = res?.error || t('error'); return; }
      location.replace(target || `https://${site}`);
    };
  }
};
