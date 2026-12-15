import { getState, normalizeEntry, findEntry, todayKey, isLocked, fmtDuration, isScheduleActive, t, localize } from './common.js';

const $ = (id) => document.getElementById(id);
localize();
$('opts').onclick = () => chrome.runtime.openOptionsPage();

async function render() {
  const st = await getState();
  const [tab] = await chrome.tabs.query({ active: true, currentWindow: true });
  const now = Date.now();

  const lock = $('lock');
  lock.replaceChildren();
  const pill = (cls, text) => Object.assign(document.createElement('span'), { className: cls, textContent: text });
  if (isLocked(st)) lock.append(pill('pill red', t('popupStrict', fmtDuration(st.lockUntil - now))));
  else if (!isScheduleActive(st.settings.schedule)) lock.append(pill('pill', t('outsideSchedule')));

  // Trenutna stranica
  const cur = $('current');
  cur.replaceChildren();
  let url = tab?.url || '';
  if (url.startsWith(chrome.runtime.getURL('blocked.html'))) url = '';
  const entry = /^https?:/.test(url) ? normalizeEntry(new URL(url).hostname) : '';
  if (entry) {
    const existing = findEntry(st.sites, url);
    if (existing) {
      cur.append(Object.assign(document.createElement('p'), { className: 'small', textContent: t('onListAs', existing) }));
    } else {
      const btn = document.createElement('button');
      btn.className = 'primary full';
      btn.textContent = t('blockSite', entry);
      btn.onclick = async () => {
        await chrome.storage.local.set({ sites: [...st.sites, entry] });
        window.close();
      };
      cur.append(btn);
    }
  }

  const today = st.stats[todayKey()] || {};
  const total = Object.values(today).reduce((a, b) => a + b, 0);
  $('today').textContent = t('popupToday', total, st.unlockCount[todayKey()] || 0, st.settings.maxUnlocksPerDay);

  // Aktivna otključavanja
  const active = Object.entries(st.unlocks).filter(([, exp]) => exp > now);
  const box = $('unlocked');
  box.replaceChildren();
  if (active.length) {
    const ul = document.createElement('ul');
    for (const [site, exp] of active) {
      const li = document.createElement('li');
      li.append(Object.assign(document.createElement('span'), { className: 'small', textContent: t('unlockedLeft', site, fmtDuration(exp - now)) }));
      const b = document.createElement('button');
      b.className = 'small';
      b.textContent = t('blockNow');
      b.onclick = async () => { await chrome.runtime.sendMessage({ type: 'relock', site }); render(); };
      li.append(b);
      ul.append(li);
    }
    box.append(ul);
  }
}
render();
