import { getState, normalizeEntry, findEntry, todayKey, isLocked, fmtDuration, isScheduleActive } from './common.js';

const $ = (id) => document.getElementById(id);
$('opts').onclick = () => chrome.runtime.openOptionsPage();

async function render() {
  const st = await getState();
  const [tab] = await chrome.tabs.query({ active: true, currentWindow: true });
  const now = Date.now();

  $('lock').innerHTML = isLocked(st)
    ? `<span class="pill red">🔒 Strogi način još ${fmtDuration(st.lockUntil - now)}</span>`
    : (!isScheduleActive(st.settings.schedule) ? '<span class="pill">Izvan rasporeda – blokiranje pauzirano</span>' : '');

  // Trenutna stranica
  const cur = $('current');
  cur.replaceChildren();
  let url = tab?.url || '';
  if (url.startsWith(chrome.runtime.getURL('blocked.html'))) url = '';
  const entry = /^https?:/.test(url) ? normalizeEntry(new URL(url).hostname) : '';
  if (entry) {
    const existing = findEntry(st.sites, url);
    if (existing) {
      cur.innerHTML = `<p class="small">Stranica je na popisu kao <b></b>.</p>`;
      cur.querySelector('b').textContent = existing;
    } else {
      const btn = document.createElement('button');
      btn.className = 'primary full';
      btn.textContent = `Blokiraj ${entry}`;
      btn.onclick = async () => {
        await chrome.storage.local.set({ sites: [...st.sites, entry] });
        window.close();
      };
      cur.append(btn);
    }
  }

  const today = st.stats[todayKey()] || {};
  const total = Object.values(today).reduce((a, b) => a + b, 0);
  $('today').textContent = `Danas: ${total} blokiranih pokušaja · otključavanja ${st.unlockCount[todayKey()] || 0}/${st.settings.maxUnlocksPerDay}`;

  // Aktivna otključavanja
  const active = Object.entries(st.unlocks).filter(([, exp]) => exp > now);
  const box = $('unlocked');
  box.replaceChildren();
  if (active.length) {
    const ul = document.createElement('ul');
    for (const [site, exp] of active) {
      const li = document.createElement('li');
      li.innerHTML = `<span class="small"><b></b> otključano još ${fmtDuration(exp - now)}</span>`;
      li.querySelector('b').textContent = site;
      const b = document.createElement('button');
      b.className = 'small';
      b.textContent = 'Blokiraj odmah';
      b.onclick = async () => { await chrome.runtime.sendMessage({ type: 'relock', site }); render(); };
      li.append(b);
      ul.append(li);
    }
    box.append(ul);
  }
}
render();
