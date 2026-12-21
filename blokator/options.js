import { getState, normalizeEntry, todayKey, isLocked, fmtDuration, t, uiLang, localize, icon, el, avatar, fillIcons } from './common.js';

const $ = (id) => document.getElementById(id);
// Kratki nazivi dana na jeziku preglednika (0 = nedjelja); 2023-01-01 je bila nedjelja.
const DAY_NAMES = [0, 1, 2, 3, 4, 5, 6].map((d) =>
  new Intl.DateTimeFormat(uiLang(), { weekday: 'short' }).format(new Date(2023, 0, 1 + d)).replace(/^./, (c) => c.toUpperCase()));
const DAY_ORDER = [1, 2, 3, 4, 5, 6, 0];
let st;

localize();
// naslovi kartica: ikona + prijevod
document.querySelectorAll('[data-i18n-after]').forEach((e) => e.append(t(e.dataset.i18nAfter)));
fillIcons();
document.title = t('optionsTitle');

async function load({ form = false } = {}) {
  st = await getState();
  renderLock();
  renderSites();
  renderStats();
  if (form) fillForm();
  setFormDisabled(isLocked(st));
}

function renderLock() {
  const box = $('lockbox');
  const locked = isLocked(st);
  box.className = 'card' + (locked ? ' tertiary' : '');
  const circle = el('div', { className: 'circle' }, icon('lock', 24));
  circle.style.background = locked ? 'var(--on-tertiary-container)' : 'var(--secondary-container)';
  circle.style.color = locked ? 'var(--tertiary-container)' : 'var(--on-secondary-container)';
  if (locked) {
    box.replaceChildren(el('div', { className: 'status' }, circle, el('div', {},
      el('div', { style: 'font-weight:500;font-size:16px' }, t('strictOnTitle')),
      el('div', { className: 'small' }, t('strictOnText', fmtDuration(st.lockUntil - Date.now()), new Date(st.lockUntil).toLocaleString(uiLang()))))));
    return;
  }
  let hours = 8;
  const chips = el('div', { className: 'chips' });
  const draw = () => chips.replaceChildren(...[1, 2, 4, 8, 12, 24, 48].map((h) => {
    const c = el('button', { className: 'chip' + (h === hours ? ' on' : ''), textContent: t('hoursFmt', h) });
    c.onclick = () => { hours = h; draw(); };
    return c;
  }));
  draw();
  const btn = el('button', {}, icon('lock', 18), t('lockBtn'));
  btn.onclick = async () => {
    if (!confirm(t('lockConfirm', hours))) return;
    await chrome.storage.local.set({ lockUntil: Date.now() + hours * 3600000, unlocks: {} });
    load({ form: true });
  };
  box.replaceChildren(
    el('div', { className: 'status' }, circle, el('div', {},
      el('div', { style: 'font-weight:500;font-size:16px' }, t('strictTitle')),
      el('div', { className: 'small muted' }, t('strictDesc')))),
    el('div', { className: 'small muted' }, t('lockFor')),
    chips,
    btn,
  );
}

function renderSites() {
  const ul = $('sites');
  ul.replaceChildren();
  if (!st.sites.length) ul.append(el('li', { className: 'muted' }, t('emptyList')));
  const locked = isLocked(st);
  for (const s of st.sites) {
    const until = st.unlocks[s] > Date.now() ? st.unlocks[s] : 0;
    const rm = el('button', { className: 'icon-btn', disabled: locked, title: locked ? t('strictOnTitle') : t('remove') }, icon('delete', 22));
    rm.onclick = async () => {
      if (!confirm(t('removeConfirm', s))) return;
      await chrome.storage.local.set({ sites: st.sites.filter((x) => x !== s) });
    };
    ul.append(el('li', {}, avatar(s),
      el('div', { className: 'grow' }, el('div', { className: 'title' }, s),
        until ? el('div', { className: 'sub' }, el('span', { className: 'badge tertiary' }, t('unlockedFor', fmtDuration(until - Date.now())))) : null),
      rm));
  }
}

function renderStats() {
  const days = Array.from({ length: 7 }, (_, i) => todayKey(new Date(Date.now() - (6 - i) * 864e5)));
  const perDay = days.map((d) => Object.values(st.stats[d] || {}).reduce((a, b) => a + b, 0));
  const max = Math.max(1, ...perDay);
  $('bars').replaceChildren(...days.map((d, i) => {
    const bar = el('div', { className: 'bar' });
    bar.style.height = `${(perDay[i] / max) * 100}%`;
    return el('div', { className: 'col' + (i === 6 ? ' today' : '') },
      el('div', { className: 'n' }, String(perDay[i])),
      el('div', { className: 'area' }, bar),
      el('div', { className: 'd' }, DAY_NAMES[new Date(d + 'T12:00').getDay()]));
  }));

  const totals = {};
  for (const d of days) for (const [k, v] of Object.entries(st.stats[d] || {})) totals[k] = (totals[k] || 0) + v;
  const today = st.stats[todayKey()] || {};
  const sites = Object.entries(totals).sort((a, b) => b[1] - a[1]);
  const unlocks = el('p', { className: 'muted small' }, t('unlocksToday', st.unlockCount[todayKey()] || 0, st.settings.maxUnlocksPerDay));
  if (!sites.length) {
    $('stats').replaceChildren(el('p', { className: 'muted' }, t('noStats')), unlocks);
    return;
  }
  $('stats').replaceChildren(
    el('h2', { style: 'margin:8px 0 4px' }, t('bySite')),
    el('ul', { className: 'list' }, ...sites.map(([s, v]) => el('li', {}, avatar(s),
      el('div', { className: 'grow' }, el('div', { className: 'title' }, s),
        el('div', { className: 'sub' }, `${t('blockedTodayLabel')}: ${today[s] || 0}`)),
      el('div', { style: 'font-size:18px;font-weight:500' }, String(v))))),
    unlocks,
  );
}

function badges() {
  $('waitV').textContent = t('secondsFmt', $('waitSeconds').value);
  $('maxV').textContent = t('minutesFmt', $('maxUnlockMinutes').value);
  $('perV').textContent = $('maxUnlocksPerDay').value;
}

let days = [];
function drawDays() {
  const dis = isLocked(st);
  $('days').replaceChildren(...DAY_ORDER.map((d) => {
    const c = el('button', { className: 'chip' + (days.includes(d) ? ' on' : ''), textContent: DAY_NAMES[d], disabled: dis });
    c.onclick = () => { days = days.includes(d) ? days.filter((x) => x !== d) : [...days, d]; drawDays(); save(); };
    return c;
  }));
}

function fillForm() {
  const s = st.settings;
  $('waitSeconds').value = Math.min(300, s.waitSeconds);
  $('maxUnlockMinutes').value = Math.min(60, s.maxUnlockMinutes);
  $('maxUnlocksPerDay').value = Math.min(10, s.maxUnlocksPerDay);
  $('phraseInput').value = s.phrase;
  $('schEnabled').checked = s.schedule.enabled;
  $('schStart').value = s.schedule.start;
  $('schEnd').value = s.schedule.end;
  days = [...s.schedule.days];
  drawDays();
  badges();
}

function setFormDisabled(dis) {
  for (const id of ['waitSeconds', 'maxUnlockMinutes', 'maxUnlocksPerDay', 'phraseInput',
    'schEnabled', 'schStart', 'schEnd', 'importBtn']) $(id).disabled = dis;
  $('days').querySelectorAll('button').forEach((b) => (b.disabled = dis));
  $('saveMsg').textContent = dis ? t('settingsLocked') : t('autoSaved');
}

// Postavke se spremaju odmah nakon svake promjene.
async function save() {
  const cur = await getState();
  if (isLocked(cur)) return;
  const num = (id, min, max) => Math.max(min, Math.min(max, Math.round(Number($(id).value) || 0)));
  const settings = {
    waitSeconds: num('waitSeconds', 0, 600),
    maxUnlockMinutes: num('maxUnlockMinutes', 1, 120),
    maxUnlocksPerDay: num('maxUnlocksPerDay', 0, 50),
    phrase: $('phraseInput').value.trim() || cur.settings.phrase,
    schedule: {
      enabled: $('schEnabled').checked,
      days,
      start: $('schStart').value || '08:00',
      end: $('schEnd').value || '17:00',
    },
  };
  await chrome.storage.local.set({ settings });
}
for (const id of ['waitSeconds', 'maxUnlockMinutes', 'maxUnlocksPerDay']) {
  $(id).addEventListener('input', badges);
  $(id).addEventListener('change', save);
}
for (const id of ['schEnabled', 'schStart', 'schEnd']) $(id).addEventListener('change', save);
let phraseTimer;
$('phraseInput').addEventListener('input', () => { clearTimeout(phraseTimer); phraseTimer = setTimeout(save, 500); });

$('addForm').onsubmit = async (e) => {
  e.preventDefault();
  const entry = normalizeEntry($('newSite').value);
  $('addErr').textContent = '';
  if (!entry) { $('addErr').textContent = t('invalidSite'); return; }
  const cur = (await getState()).sites;
  if (cur.includes(entry)) { $('addErr').textContent = t('alreadyListed'); return; }
  await chrome.storage.local.set({ sites: [...cur, entry] });
  $('newSite').value = '';
};

$('export').onclick = () => {
  const blob = new Blob([JSON.stringify({ sites: st.sites, settings: st.settings }, null, 2)], { type: 'application/json' });
  const a = el('a', { href: URL.createObjectURL(blob), download: `blokator-${todayKey()}.json` });
  a.click();
  URL.revokeObjectURL(a.href);
};

$('importBtn').onclick = () => $('importFile').click();
$('importFile').onchange = async () => {
  const file = $('importFile').files[0];
  $('importFile').value = '';
  if (!file) return;
  try {
    const data = JSON.parse(await file.text());
    const sites = [...new Set((data.sites || []).map(normalizeEntry).filter(Boolean))];
    const cur = await getState();
    await chrome.storage.local.set({
      sites: [...new Set([...cur.sites, ...sites])],
      ...(data.settings ? { settings: { ...cur.settings, ...data.settings } } : {}),
    });
    load({ form: true });
    $('importMsg').textContent = t('imported', sites.length);
  } catch {
    $('importMsg').textContent = t('invalidFile');
  }
};

chrome.storage.onChanged.addListener((changes) => {
  if (['sites', 'unlocks', 'stats', 'lockUntil', 'unlockCount'].some((k) => k in changes)) load({ form: 'lockUntil' in changes });
});
setInterval(() => load(), 30000);
load({ form: true });
