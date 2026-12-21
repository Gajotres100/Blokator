import { getState, normalizeEntry, findEntry, todayKey, isLocked, fmtDuration, isScheduleActive, t, localize, icon, el, avatar, fillIcons } from './common.js';

const $ = (id) => document.getElementById(id);
localize();
fillIcons();
$('opts').onclick = () => chrome.runtime.openOptionsPage();

async function render() {
  const st = await getState();
  const [tab] = await chrome.tabs.query({ active: true, currentWindow: true });
  const now = Date.now();

  // Status
  const status = $('status');
  const locked = isLocked(st);
  const paused = !isScheduleActive(st.settings.schedule);
  status.className = 'card ' + (locked ? 'tertiary' : 'primary');
  const circle = el('div', { className: 'circle' }, icon(locked ? 'lock' : paused ? 'schedule' : 'shield', 24));
  circle.style.background = locked ? 'var(--on-tertiary-container)' : 'var(--primary)';
  circle.style.color = locked ? 'var(--tertiary-container)' : 'var(--on-primary)';
  const title = locked ? t('popupStrict', fmtDuration(st.lockUntil - now)) : paused ? t('outsideSchedule') : t('statusOn');
  status.replaceChildren(circle, el('div', {},
    el('div', { className: 't' }, title),
    el('div', { className: 'small' }, t('statusSummary', st.sites.length))));

  // Trenutna stranica
  const cur = $('current');
  cur.replaceChildren();
  let url = tab?.url || '';
  if (url.startsWith(chrome.runtime.getURL('blocked.html'))) url = '';
  const entry = /^https?:/.test(url) ? normalizeEntry(new URL(url).hostname) : '';
  if (entry) {
    const existing = findEntry(st.sites, url);
    if (existing) {
      cur.append(el('div', { className: 'card' }, el('div', { className: 'row' }, avatar(existing),
        el('div', { className: 'small' }, t('onListAs', existing)))));
    } else {
      const btn = el('button', { className: 'big' }, icon('block', 20), t('blockSite', entry));
      btn.onclick = async () => {
        await chrome.storage.local.set({ sites: [...st.sites, entry] });
        window.close();
      };
      cur.append(btn);
    }
  }

  const today = st.stats[todayKey()] || {};
  $('blockedToday').textContent = Object.values(today).reduce((a, b) => a + b, 0);
  $('unlocksToday').textContent = `${st.unlockCount[todayKey()] || 0}/${st.settings.maxUnlocksPerDay}`;

  // Aktivna otključavanja
  const active = Object.entries(st.unlocks).filter(([, exp]) => exp > now);
  const box = $('unlocked');
  box.replaceChildren();
  if (active.length) {
    const ul = el('ul', { className: 'list' });
    for (const [site, exp] of active) {
      const b = el('button', { className: 'text', textContent: t('blockNow') });
      b.onclick = async () => { await chrome.runtime.sendMessage({ type: 'relock', site }); render(); };
      ul.append(el('li', {}, avatar(site),
        el('div', { className: 'grow' }, el('div', { className: 'title' }, site),
          el('div', { className: 'sub' }, t('unlockedFor', fmtDuration(exp - now)))), b));
    }
    box.append(ul);
  }
}
render();
