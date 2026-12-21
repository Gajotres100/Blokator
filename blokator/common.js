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

const DEFAULT_PHRASES = [
  'I am consciously choosing to waste this time instead of doing something useful.',
  'Svjesno biram potrošiti ovo vrijeme umjesto da radim nešto korisno.',
];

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
  // zadana rečenica (na bilo kojem jeziku) prikazuje se na jeziku preglednika
  if (DEFAULT_PHRASES.includes(st.settings.phrase)) st.settings.phrase = t('defaultPhrase');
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

// Ikone (Material Symbols, ugrađene – bez vanjskih fontova).
const ICONS = {
  shield: 'M12 1L3 5v6c0 5.55 3.84 10.74 9 12 5.16-1.26 9-6.45 9-12V5l-9-4z',
  block: 'M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zM4 12c0-4.42 3.58-8 8-8 1.85 0 3.55.63 4.9 1.69L5.69 16.9C4.63 15.55 4 13.85 4 12zm8 8c-1.85 0-3.55-.63-4.9-1.69L18.31 7.1C19.37 8.45 20 10.15 20 12c0 4.42-3.58 8-8 8z',
  lock: 'M18 8h-1V6c0-2.76-2.24-5-5-5S7 3.24 7 6v2H6c-1.1 0-2 .9-2 2v10c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V10c0-1.1-.9-2-2-2zm-6 9c-1.1 0-2-.9-2-2s.9-2 2-2 2 .9 2 2-.9 2-2 2zm3.1-9H8.9V6c0-1.71 1.39-3.1 3.1-3.1 1.71 0 3.1 1.39 3.1 3.1v2z',
  delete: 'M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6v12zM8 9h8v10H8V9zm7.5-5l-1-1h-5l-1 1H5v2h14V4z',
  add: 'M19 13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z',
  settings: 'M19.14 12.94c.04-.3.06-.61.06-.94 0-.32-.02-.64-.07-.94l2.03-1.58c.18-.14.23-.41.12-.61l-1.92-3.32c-.12-.22-.37-.29-.59-.22l-2.39.96c-.5-.38-1.03-.7-1.62-.94l-.36-2.54c-.04-.24-.24-.41-.48-.41h-3.84c-.24 0-.43.17-.47.41l-.36 2.54c-.59.24-1.13.57-1.62.94l-2.39-.96c-.22-.08-.47 0-.59.22L2.74 8.87c-.12.21-.08.47.12.61l2.03 1.58c-.05.3-.09.63-.09.94s.02.64.07.94l-2.03 1.58c-.18.14-.23.41-.12.61l1.92 3.32c.12.22.37.29.59.22l2.39-.96c.5.38 1.03.7 1.62.94l.36 2.54c.05.24.24.41.48.41h3.84c.24 0 .44-.17.47-.41l.36-2.54c.59-.24 1.13-.56 1.62-.94l2.39.96c.22.08.47 0 .59-.22l1.92-3.32c.12-.22.07-.47-.12-.61l-2.01-1.58zM12 15.6c-1.98 0-3.6-1.62-3.6-3.6s1.62-3.6 3.6-3.6 3.6 1.62 3.6 3.6-1.62 3.6-3.6 3.6z',
  timer: 'M15 1H9v2h6V1zm-4 13h2V8h-2v6zm8.03-6.61l1.42-1.42c-.43-.51-.9-.99-1.41-1.41l-1.42 1.42C16.07 4.74 14.12 4 12 4c-4.97 0-9 4.03-9 9s4.02 9 9 9 9-4.03 9-9c0-2.12-.74-4.07-1.97-5.61zM12 20c-3.87 0-7-3.13-7-7s3.13-7 7-7 7 3.13 7 7-3.13 7-7 7z',
  schedule: 'M11.99 2C6.47 2 2 6.48 2 12s4.47 10 9.99 10C17.52 22 22 17.52 22 12S17.52 2 11.99 2zM12 20c-4.42 0-8-3.58-8-8s3.58-8 8-8 8 3.58 8 8-3.58 8-8 8zm.5-13H11v6l5.25 3.15.75-1.23-4.5-2.67z',
  chart: 'M5 9.2h3V19H5zM10.6 5h2.8v14h-2.8zm5.6 8H19v6h-2.8z',
  globe: 'M11.99 2C6.47 2 2 6.48 2 12s4.47 10 9.99 10C17.52 22 22 17.52 22 12S17.52 2 11.99 2zm6.93 6h-2.95c-.32-1.25-.78-2.45-1.38-3.56 1.84.63 3.37 1.91 4.33 3.56zM12 4.04c.83 1.2 1.48 2.53 1.91 3.96h-3.82c.43-1.43 1.08-2.76 1.91-3.96zM4.26 14C4.1 13.36 4 12.69 4 12s.1-1.36.26-2h3.38c-.08.66-.14 1.32-.14 2 0 .68.06 1.34.14 2H4.26zm.82 2h2.95c.32 1.25.78 2.45 1.38 3.56-1.84-.63-3.37-1.9-4.33-3.56zm2.95-8H5.08c.96-1.66 2.49-2.93 4.33-3.56C8.81 5.55 8.35 6.75 8.03 8zM12 19.96c-.83-1.2-1.48-2.53-1.91-3.96h3.82c-.43 1.43-1.08 2.76-1.91 3.96zM14.34 14H9.66c-.09-.66-.16-1.32-.16-2 0-.68.07-1.35.16-2h4.68c.09.65.16 1.32.16 2 0 .68-.07 1.34-.16 2zm.25 5.56c.6-1.11 1.06-2.31 1.38-3.56h2.95c-.96 1.65-2.49 2.93-4.33 3.56zM16.36 14c.08-.66.14-1.32.14-2 0-.68-.06-1.34-.14-2h3.38c.16.64.26 1.31.26 2s-.1 1.36-.26 2h-3.38z',
  download: 'M19 9h-4V3H9v6H5l7 7 7-7zM5 18v2h14v-2H5z',
  upload: 'M9 16h6v-6h4l-7-7-7 7h4zm-4 2h14v2H5z',
  open: 'M19 19H5V5h7V3H5c-1.11 0-2 .9-2 2v14c0 1.1.89 2 2 2h14c1.1 0 2-.9 2-2v-7h-2v7zM14 3v2h3.59l-9.83 9.83 1.41 1.41L19 6.41V10h2V3h-7z',
};
export function icon(name, size = 24) {
  const ns = 'http://www.w3.org/2000/svg';
  const svg = document.createElementNS(ns, 'svg');
  svg.setAttribute('viewBox', '0 0 24 24');
  svg.setAttribute('class', 'icon');
  svg.style.width = svg.style.height = size + 'px';
  const p = document.createElementNS(ns, 'path');
  p.setAttribute('d', ICONS[name] || '');
  svg.append(p);
  return svg;
}
// Pomoćnik za izradu elemenata.
export const el = (tag, props = {}, ...kids) => {
  const e = Object.assign(document.createElement(tag), props);
  e.append(...kids.filter((k) => k !== null && k !== undefined && k !== false));
  return e;
};
// Krug sa slovom domene.
export const avatar = (site) => el('div', { className: 'avatar' }, (site.replace(/^www\./, '')[0] || '?').toUpperCase());
// Ugradi ikone u elemente s data-icon="ime".
export function fillIcons(root = document) {
  root.querySelectorAll('[data-icon]').forEach((e) => e.prepend(icon(e.dataset.icon, Number(e.dataset.size) || 24)));
}
