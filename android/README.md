# 🛑 Blokator za Android

Android aplikacija s istim pravilima kao ekstenzija. Nije VPN: koristi **Accessibility servis**, koji čita adresnu traku preglednika i aktivnu aplikaciju. Kad naiđe na nešto s popisa, preko toga otvori zaslon blokade.

## Značajke

- **Blokiranje stranica** u Braveu, Chromeu, Edgeu, Vivaldiju, Firefoxu, Samsung Internetu, Operi i DuckDuckGou. `reddit.com` blokira i poddomene, a `youtube.com/shorts` samo taj dio (ako preglednik u adresnoj traci prikazuje put).
- **Blokiranje aplikacija**, npr. Reddit ili Instagram.
- **Blokiranje nepodržanih preglednika** (opcija), da ih ne koristiš za zaobilaženje.
- **Otključavanje s preprekama:** čekanje (teče samo dok je zaslon vidljiv), prepisivanje rečenice bez lijepljenja, ograničeno trajanje i broj otključavanja dnevno.
- **Strogi način, raspored i statistika**, isto kao u ekstenziji.
- **Hrvatski i engleski** prema jeziku sustava. Na Androidu 13+ jezik se može odabrati i samo za Blokator: *Postavke → Aplikacije → Blokator → Jezik*.

## Izgradnja

Treba JDK 17 i Android SDK (platforma 36).

```powershell
cd android
.\gradlew.bat assembleDebug
```

APK se nalazi u `app/build/outputs/apk/debug/app-debug.apk`.

## Instalacija na mobitel

1. Prebaci `app-debug.apk` na mobitel i otvori ga. Dopusti instalaciju iz tog izvora.
2. Otvori Blokator i dodirni **Pristupačnost** → *Instalirane aplikacije* → **Blokator** → uključi.
3. Ako je prekidač siv (Android 13+), u Blokatoru dodirni **Info o aplikaciji** → ⋮ (gore desno) → **Dopusti ograničene postavke**, pa ponovi korak 2.
4. Na Xiaomiju, Huaweiju i sličnim mobitelima isključi optimizaciju baterije za Blokator, da ga sustav ne gasi.

## Ograničenja

- Accessibility servis se uvijek može isključiti u postavkama. Blokator je prepreka, a ne neprobojan zid.
- Kad preglednik promijeni ID adresne trake, potrebno je ažurirati popis u `BlockerService.kt`.
