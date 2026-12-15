import { getState, normalizeEntry, todayKey, isLocked, fmtDuration, t, uiLang, localize } from './common.js';

const $ = (id) => document.getElementById(id);
// Kratki nazivi dana na jeziku preglednika (0 = nedjelja); 2023-01-01 je bila nedjelja.
const DAY_NAMES = [0, 1, 2, 3, 4, 5, 6].map((d) =>
  new Intl.DateTimeFormat(uiLang(), { weekday: 'short' }).format(new Date(2023, 0, 1 + d)));
const DAY_ORDER = [1, 2, 3, 4, 5, 6, 0];
let st;

const el = (tag, props = {}, ...kids) => {
  const e = Object.assign(document.createElement(tag), props);
  e.append(...kids);
  return e;
};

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
  box.replaceChildren();
  box.classList.toggle('on', isLocked(st));
  if (isLocked(st)) {
    box.append(
      el('h2', {}, t('strictOnTitle')),
      el('p', {}, t('strictOnText', fmtDuration(st.lockUntil - Date.now()), new Date(st.lockUntil).toLocaleString(uiLang()))),
    );
    return;
  }
  const hours = el('input', { type: 'number', min: 1, max: 720, value: 8, style: 'width:90px' });
  const btn = el('button', { className: 'primary', textContent: t('lockBtn') });
  btn.onclick = async () => {
    const h = Math.max(1, Math.min(720, Number(hours.value) || 0));
    if (!confirm(t('lockConfirm', h))) return;
    await chrome.storage.local.set({ lockUntil: Date.now() + h * 3600000, unlocks: {} });
    load();
  };
  box.append(
    el('h2', {}, t('strictTitle')),
    el('p', { className: 'muted small' }, t('strictDesc')),
    el('div', { className: 'row' }, t('lockFor'), hours, t('hours'), btn),
  );
}

function renderSites() {
  const ul = $('sites');
  ul.replaceChildren();
  if (!st.sites.length) ul.append(el('li', { className: 'muted' }, t('emptyList')));
  const locked = isLocked(st);
  for (const s of st.sites) {
    const until = st.unlocks[s] > Date.now() ? st.unlocks[s] : 0;
    const rm = el('button', { className: 'ghost small', textContent: t('remove'), disabled: locked,
      title: locked ? t('strictOnTitle') : '' });
    rm.onclick = async () => {
      if (!confirm(t('removeConfirm', s))) return;
      await chrome.storage.local.set({ sites: st.sites.filter((x) => x !== s) });
    };
    ul.append(el('li', {},
      el('span', {}, s, ' ', until ? el('span', { className: 'pill' }, t('unlockedFor', fmtDuration(until - Date.now()))) : ''),
      rm));
  }
}

function renderStats() {
  const days = Array.from({ length: 7 }, (_, i) => todayKey(new Date(Date.now() - (6 - i) * 864e5)));
  const sites = [...new Set(days.flatMap((d) => Object.keys(st.stats[d] || {})))];
  const unlocksToday = st.unlockCount[todayKey()] || 0;
  if (!sites.length) {
    $('stats').replaceChildren(el('p', { className: 'muted' }, t('noStats')));
    return;
  }
  const head = el('tr', {}, el('th', {}, t('site')),
    ...days.map((d) => el('th', {}, DAY_NAMES[new Date(d + 'T12:00').getDay()] + ' ' + d.slice(8))), el('th', {}, 'Σ'));
  const rows = sites.map((s) => {
    const vals = days.map((d) => st.stats[d]?.[s] || 0);
    return el('tr', {}, el('td', {}, s), ...vals.map((v) => el('td', {}, v || '·')),
      el('td', {}, el('b', {}, String(vals.reduce((a, b) => a + b, 0)))));
  });
  $('stats').replaceChildren(
    el('table', {}, el('thead', {}, head), el('tbody', {}, ...rows)),
    el('p', { className: 'muted small' }, t('unlocksToday', unlocksToday, st.settings.maxUnlocksPerDay)),
  );
}

function fillForm() {
  const s = st.settings;
  $('waitSeconds').value = s.waitSeconds;
  $('maxUnlockMinutes').value = s.maxUnlockMinutes;
  $('maxUnlocksPerDay').value = s.maxUnlocksPerDay;
  $('phraseInput').value = s.phrase;
  $('schEnabled').checked = s.schedule.enabled;
  $('schStart').value = s.schedule.start;
  $('schEnd').value = s.schedule.end;
  $('days').replaceChildren(...DAY_ORDER.map((d) => el('label', {},
    el('input', { type: 'checkbox', value: d, checked: s.schedule.days.includes(d) }), DAY_NAMES[d])));
}

function setFormDisabled(dis) {
  for (const id of ['waitSeconds', 'maxUnlockMinutes', 'maxUnlocksPerDay', 'phraseInput',
    'schEnabled', 'schStart', 'schEnd', 'save', 'importBtn']) $(id).disabled = dis;
  $('days').querySelectorAll('input').forEach((i) => (i.disabled = dis));
}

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

$('save').onclick = async () => {
  const cur = await getState();
  if (isLocked(cur)) return;
  const num = (id, min, max) => Math.max(min, Math.min(max, Math.round(Number($(id).value) || 0)));
  const days = [...$('days').querySelectorAll('input:checked')].map((i) => Number(i.value));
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
  await localize();
document.title = t('optionsTitle');
load({ form: true });
  $('saveMsg').textContent = t('saved');
  setTimeout(() => ($('saveMsg').textContent = ''), 2000);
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
    await localize();
document.title = t('optionsTitle');
load({ form: true });
    $('importMsg').textContent = t('imported', sites.length);
  } catch {
    $('importMsg').textContent = t('invalidFile');
  }
};

chrome.storage.onChanged.addListener((changes) => {
  if (['sites', 'unlocks', 'stats', 'lockUntil', 'unlockCount'].some((k) => k in changes)) load();
});
setInterval(() => load(), 30000);
localize();
document.title = t('optionsTitle');
load({ form: true });
