// Zajednička logika za background, popup, postavke i stranicu blokade.

// Prijevodi iz _locales (jezik preglednika: hrvatski → hr, sve ostalo → en).
export const t = (key, ...subs) => chrome.i18n.getMessage(key, subs.map(String)) || key;
export const uiLang = () => chrome.i18n.getUILanguage();

// Elementi s data-i18n / data-i18n-placeholder / data-i18n-title dobiju prijevod.
export function localize(root = document) {
  document.documentElement.lang = uiLang().startsWith('hr') ? 'hr' : 'en';
  root.querySelectorAll('[data-i18n]').forEach((el) => (el.textContent = t(el.dataset.i18n)));
  root.querySelectorAll('[data-i18n-placeholder]').forEach((el) => (el.placeholder = t(el.dataset.i18nPlaceholder)));
  root.querySelectorAll('[data-i18n-title]').forEach((el) => (el.title = t(el.dataset.i18nTitle)));
}

export const DEFAULTS = {
  sites: ['reddit.com'],
  settings: {
    waitSeconds: 30,          // koliko se čeka prije otključavanja (broji samo dok je kartica vidljiva)
    maxUnlockMinutes: 10,     // najdulje trajanje jednog otključavanja
    maxUnlocksPerDay: 3,      // koliko puta dnevno smiješ otključati
    phrase: t('defaultPhrase'),
    schedule: { enabled: false, days: [1, 2, 3, 4, 5], start: '08:00', end: '17:00' },
  },
  lockUntil: 0,     // strogi način: do kada (ms) se ništa ne može olabaviti
  unlocks: {},      // unos -> vrijeme isteka (ms)
  unlockCount: {},  // 'YYYY-MM-DD' -> broj otključavanja
  stats: {},        // 'YYYY-MM-DD' -> { unos: broj pokušaja }
};

export async function getState() {
  const data = await chrome.storage.local.get(Object.keys(DEFAULTS));
  const st = {};
  for (const k of Object.keys(DEFAULTS)) st[k] = data[k] ?? structuredClone(DEFAULTS[k]);
  st.settings = {
    ...DEFAULTS.settings,
    ...st.settings,
    schedule: { ...DEFAULTS.settings.schedule, ...(st.settings.schedule || {}) },
  };
  return st;
}

export function todayKey(d = new Date()) {
  const p = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`;
}

// "https://www.Reddit.com/r/all/" -> "reddit.com/r/all"; neispravno -> ''
export function normalizeEntry(input) {
  let s = String(input || '').trim().toLowerCase();
  s = s.replace(/^[a-z][a-z0-9+.-]*:\/\//, '').replace(/^\*\./, '').replace(/^www\./, '');
  s = s.split('#')[0].replace(/\/+$/, '');
  const i = s.indexOf('/');
  const host = (i === -1 ? s : s.slice(0, i)).replace(/:\d+$/, '');
  const path = i === -1 ? '' : s.slice(i);
  if (!/^([a-z0-9-]+\.)+[a-z0-9-]+$/.test(host)) return '';
  return host + path;
}

export function splitEntry(entry) {
  const i = entry.indexOf('/');
  return i === -1 ? { host: entry, path: '' } : { host: entry.slice(0, i), path: entry.slice(i) };
}

export function entryMatchesUrl(entry, url) {
  let u;
  try { u = new URL(url); } catch { return false; }
  if (u.protocol !== 'http:' && u.protocol !== 'https:') return false;
  const { host, path } = splitEntry(entry);
  const h = u.hostname.toLowerCase();
  if (h !== host && !h.endsWith('.' + host)) return false;
  return !path || (u.pathname + u.search).toLowerCase().startsWith(path);
}

export const findEntry = (sites, url) => sites.find((e) => entryMatchesUrl(e, url));

const esc = (s) => s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');

// RE2 regex za declarativeNetRequest; hvata domenu i sve poddomene.
export function entryToRegex(entry) {
  const { host, path } = splitEntry(entry);
  return '^https?://([^/?#]*\\.)?' + esc(host) + '(:[0-9]+)?' +
    (path ? esc(path) + '.*' : '([/?#].*)?') + '$';
}

export function isScheduleActive(sch, d = new Date()) {
  if (!sch?.enabled) return true;
  const toMin = (t) => { const [h, m] = String(t).split(':').map(Number); return h * 60 + m; };
  const now = d.getHours() * 60 + d.getMinutes();
  const start = toMin(sch.start), end = toMin(sch.end);
  const day = d.getDay();
  if (start === end) return sch.days.includes(day);
  if (start < end) return sch.days.includes(day) && now >= start && now < end;
  // raspored preko ponoći (npr. 22:00 – 06:00)
  if (now >= start) return sch.days.includes(day);
  return sch.days.includes((day + 6) % 7) && now < end;
}

export function activeBlockList(st, now = Date.now()) {
  if (!isScheduleActive(st.settings.schedule)) return [];
  return st.sites.filter((s) => !(st.unlocks[s] > now));
}

// URL na kraju ostaje sirov (isto kao kod DNR preusmjeravanja) – blocked.js ga čita iza "&u=".
export const blockedUrl = (entry, url) =>
  `${chrome.runtime.getURL('blocked.html')}?s=${encodeURIComponent(entry)}&u=${url}`;

export function fmtDuration(ms) {
  const m = Math.max(0, Math.ceil(ms / 60000));
  if (m < 60) return `${m} min`;
  const h = Math.floor(m / 60);
  return h < 48 ? `${h} h ${m % 60} min` : `${Math.floor(h / 24)} d ${h % 24} h`;
}

export const isLocked = (st) => st.lockUntil > Date.now();
