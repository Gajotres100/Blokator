import {
  DEFAULTS, getState, todayKey, entryToRegex, entryMatchesUrl,
  activeBlockList, blockedUrl, isLocked,
} from './common.js';

const BLOCKED_PAGE = chrome.runtime.getURL('blocked.html');

// Sve sinkronizacije idu jedna za drugom, da se pravila ne preklapaju.
let chain = Promise.resolve();
const sync = () => (chain = chain.then(syncRules).catch((e) => console.error('Blokator sync:', e)));

async function syncRules() {
  const st = await getState();
  const now = Date.now();

  // Očisti istekla otključavanja.
  const unlocks = Object.fromEntries(Object.entries(st.unlocks).filter(([, exp]) => exp > now));
  if (Object.keys(unlocks).length !== Object.keys(st.unlocks).length) {
    await chrome.storage.local.set({ unlocks });
  }
  st.unlocks = unlocks;

  const blocked = activeBlockList(st, now);
  const old = await chrome.declarativeNetRequest.getDynamicRules();
  await chrome.declarativeNetRequest.updateDynamicRules({
    removeRuleIds: old.map((r) => r.id),
    addRules: blocked.map((entry, i) => ({
      id: i + 1,
      priority: 1,
      action: {
        type: 'redirect',
        redirect: { regexSubstitution: `${BLOCKED_PAGE}?s=${encodeURIComponent(entry)}&u=\\0` },
      },
      condition: { regexFilter: entryToRegex(entry), resourceTypes: ['main_frame'] },
    })),
  });

  // Alarm za ponovno zaključavanje kad istekne prvo otključavanje.
  const next = Math.min(...Object.values(unlocks));
  if (Number.isFinite(next)) chrome.alarms.create('relock', { when: next + 500 });
  else chrome.alarms.clear('relock');

  await enforceOpenTabs(blocked);
  await updateBadge(st);
}

// Kartice koje su već otvorene na blokiranoj stranici (npr. nakon isteka otključavanja) se preusmjere.
async function enforceOpenTabs(blocked) {
  if (!blocked.length) return;
  const tabs = await chrome.tabs.query({});
  for (const t of tabs) {
    if (!t.url || t.url.startsWith(BLOCKED_PAGE)) continue;
    const entry = blocked.find((e) => entryMatchesUrl(e, t.url));
    if (entry) chrome.tabs.update(t.id, { url: blockedUrl(entry, t.url) }).catch(() => {});
  }
}

async function updateBadge(st) {
  const n = st.stats[todayKey()] ? Object.values(st.stats[todayKey()]).reduce((a, b) => a + b, 0) : 0;
  await chrome.action.setBadgeBackgroundColor({ color: '#d33a3a' });
  await chrome.action.setBadgeText({ text: n ? String(n) : '' });
}

// SPA navigacija (npr. youtube.com -> youtube.com/shorts) ne radi novi zahtjev, pa je hvatamo ovdje.
chrome.webNavigation.onHistoryStateUpdated.addListener(async ({ tabId, frameId, url }) => {
  if (frameId !== 0) return;
  const st = await getState();
  const entry = activeBlockList(st).find((e) => entryMatchesUrl(e, url));
  if (entry) chrome.tabs.update(tabId, { url: blockedUrl(entry, url) }).catch(() => {});
});

chrome.runtime.onMessage.addListener((msg, _sender, sendResponse) => {
  (async () => {
    const st = await getState();
    const now = Date.now();

    if (msg.type === 'unlock') {
      if (isLocked(st)) return { ok: false, error: 'Strogi način je uključen – otključavanje nije moguće.' };
      if (!st.sites.includes(msg.site)) return { ok: true };
      const day = todayKey();
      const used = st.unlockCount[day] || 0;
      if (used >= st.settings.maxUnlocksPerDay) return { ok: false, error: 'Potrošio si sva današnja otključavanja.' };
      const minutes = Math.max(1, Math.min(Number(msg.minutes) || 1, st.settings.maxUnlockMinutes));
      st.unlocks[msg.site] = now + minutes * 60000;
      await chrome.storage.local.set({ unlocks: st.unlocks, unlockCount: { [day]: used + 1 } });
      await sync();
      return { ok: true };
    }

    if (msg.type === 'relock') {
      delete st.unlocks[msg.site];
      await chrome.storage.local.set({ unlocks: st.unlocks });
      await sync();
      return { ok: true };
    }
    return { ok: false, error: 'Nepoznata poruka' };
  })().then(sendResponse);
  return true;
});

chrome.storage.onChanged.addListener((changes, area) => {
  if (area !== 'local') return;
  if (['sites', 'settings', 'unlocks'].some((k) => k in changes)) sync();
  else if ('stats' in changes) getState().then(updateBadge);
});

chrome.alarms.onAlarm.addListener(() => sync());

async function ensureSetup() {
  const data = await chrome.storage.local.get(null);
  const fill = {};
  for (const [k, v] of Object.entries(DEFAULTS)) if (data[k] === undefined) fill[k] = v;
  if (Object.keys(fill).length) await chrome.storage.local.set(fill);
  // Svake minute provjera rasporeda i isteka otključavanja.
  if (!(await chrome.alarms.get('tick'))) chrome.alarms.create('tick', { periodInMinutes: 1 });
  sync();
}

chrome.runtime.onInstalled.addListener(async ({ reason }) => {
  await ensureSetup();
  if (reason === 'install') chrome.runtime.openOptionsPage();
});
chrome.runtime.onStartup.addListener(ensureSetup);
