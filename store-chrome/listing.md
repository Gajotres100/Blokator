# Chrome Web Store – Blokator 1.2.0

Paket: `blokator-1.2.0.zip` (sadržaj mape `blokator/`, `manifest.json` u korijenu).

## Store listing

**Description** (EN):
```
Blokator is protection from yourself. Block the websites that eat your time – Reddit, YouTube Shorts, Instagram, news sites – and make them just hard enough to get around.

Completely free. No ads, no account, no premium version and no limit on the number of sites. Everything stays in your browser; nothing is collected or sent anywhere.

BLOCK SITES
• Block whole domains: reddit.com also blocks all its subdomains (old.reddit.com, …)
• Block only part of a site: youtube.com/shorts blocks Shorts but leaves the rest of YouTube
• Works with single-page apps too – navigating inside the site is caught as well
• Block the current site from the toolbar popup with one click

UNLOCKING TAKES EFFORT
• Wait before unlocking – the timer only runs while the tab is open and visible
• Type a sentence by hand (pasting doesn't work)
• Unlocks are time-limited and you choose how many you get per day
• When an unlock runs out, open tabs are blocked again

STRICT MODE
Lock yourself for a set number of hours: no unlocking, no removing sites and no changing settings.

SCHEDULE
Block only on chosen days and hours, e.g. workdays 08:00–17:00. Schedules can run past midnight.

STATISTICS
A 7-day chart and per-site counts of blocked attempts, plus today's count on the toolbar icon.

ALSO
• Export and import your list and settings as JSON (move them between Chrome and Brave)
• Light and dark theme follow your system
• English and Croatian

Works in Chrome, Brave, Edge and other Chromium browsers.
Open source (MIT): https://github.com/Gajotres100/Blokator
```

**Category:** Productivity → Workflow & Planning (ili "Productivity")
**Language:** English (Croatian se doda kao prijevod; naziv i kratki opis dolaze iz `_locales`)

**Graphic assets**
| Polje | Datoteka |
|---|---|
| Store icon 128×128 | `../blokator/icons/128.png` |
| Screenshots 1280×800 | `screenshots/1-blocked.png`, `2-unlock.png`, `3-popup.png`, `4-settings.png` |
| Small promo tile 440×280 | `promo-440x280.png` |

**Official URL / Homepage:** `https://github.com/Gajotres100/Blokator`
**Support URL:** `https://github.com/Gajotres100/Blokator/issues`

---

## Privacy practices

**Single purpose:**
```
Blokator blocks websites the user has put on their own block list, with an optional delay, typed sentence, schedule and strict mode before a blocked site can be opened again.
```

**Permission justifications:**

| Permission | Justification |
|---|---|
| `storage` | ```Stores the user's block list, settings, active unlocks and daily statistics locally in chrome.storage.local. Nothing is synced or sent anywhere.``` |
| `declarativeNetRequest` | ```Core feature: creates dynamic redirect rules that send requests for sites on the user's block list to the extension's own block page (blocked.html).``` |
| `alarms` | ```Re-applies the blocking rules every minute and when an unlock expires, so schedules and time-limited unlocks take effect on time even when the service worker is asleep.``` |
| `tabs` | ```Reads the URL of the active tab so the popup can offer "Block this site", and redirects already-open tabs of a newly blocked site (or a site whose unlock expired) to the block page. The block page also uses it to close its own tab.``` |
| `webNavigation` | ```Detects in-page navigation in single-page sites (history.pushState, e.g. reddit.com or youtube.com/shorts), which network rules alone cannot see, so a blocked path is caught even without a page load.``` |
| Host permission `<all_urls>` | ```The user decides which sites to block, so the extension cannot know them in advance. Access to all URLs is needed to redirect any site the user adds and to check open tabs against the list. Page content is never read or modified, and no data leaves the browser.``` |

**Are you using remote code?** → **No, I am not using remote code.** (Sav JavaScript je u paketu.)

**Data usage:** ne označavaj nijednu kategoriju podataka. Zatim označi sve tri izjave:
- I do not sell or transfer user data to third parties, outside of the approved use cases
- I do not use or transfer user data for purposes that are unrelated to my item's single purpose
- I do not use or transfer user data to determine creditworthiness or for lending purposes

**Privacy policy URL:** `https://github.com/Gajotres100/Blokator/blob/main/PRIVACY.md`

---

## Distribution

**Visibility:** Public (ili Unlisted ako je samo za tebe i prijatelje)
**Regions:** All regions
