# 🛑 Blokator

Ekstenzija za Chrome i Brave (Manifest V3) koja blokira stranice koje ti kradu vrijeme. Zaštita od samog sebe.

Postoji i **Android aplikacija** s istim pravilima: pogledaj [`android/`](android/README.md).

## Instalacija

1. Otvori `chrome://extensions` (u Braveu `brave://extensions`).
2. Uključi **Developer mode**.
3. Klikni **Load unpacked** i odaberi mapu [`blokator`](blokator).
4. U detaljima ekstenzije uključi **Allow in Incognito**.

## Značajke

- **Blokiranje domena i dijelova stranica:** `reddit.com` blokira i sve poddomene, a `youtube.com/shorts` samo taj dio stranice (radi i kod navigacije unutar SPA stranica).
- **Otključavanje s preprekama:** čekanje (teče samo dok je kartica vidljiva), ručno prepisivanje rečenice bez lijepljenja, ograničeno trajanje i broj otključavanja dnevno.
- **Automatsko ponovno blokiranje:** kad otključavanje istekne, otvorene kartice se preusmjere na stranicu blokade.
- **Strogi način:** zaključaš se na X sati: bez otključavanja, uklanjanja stranica i mijenjanja postavki.
- **Raspored:** blokiranje samo u odabrane dane i sate (može i preko ponoći).
- **Statistika:** pokušaji po stranici za zadnjih 7 dana i broj blokada danas na ikoni.
- **Popup:** blokiraj trenutnu stranicu jednim klikom ili prijevremeno prekini otključavanje.
- **Izvoz i uvoz u JSON** za prijenos postavki između preglednika.
- **Hrvatski i engleski:** jezik se bira prema jeziku preglednika (hrvatski → HR, sve ostalo → EN).

## Kako radi

Pravila blokiranja su dinamička `declarativeNetRequest` pravila koja preusmjeravaju na `blocked.html`. Service worker ([`background.js`](blokator/background.js)) ih ponovno složi pri svakoj promjeni popisa, postavki ili otključavanja te svake minute (zbog rasporeda i isteka otključavanja).

## Licenca

[MIT](LICENSE): slobodno koristi, mijenjaj i dijeli, uz zadržavanje obavijesti o autorskim pravima.
