<div align="center">

<img src="docs/images/app_icon.png" width="112" alt="Ikona aplikácie" />

# 🕒 MY Clock & Weather

**Hodiny vo fonte zamykacej obrazovky alebo skeuomorfné preklápacie karty – so živým počasím,
predpoveďou na 3 dni a animáciou po odomknutí.**

[![Android build](https://github.com/bucala/Hodiny-s-pocasim/actions/workflows/android.yml/badge.svg)](https://github.com/bucala/Hodiny-s-pocasim/actions/workflows/android.yml)
[![Release APK](https://github.com/bucala/Hodiny-s-pocasim/actions/workflows/release.yml/badge.svg)](https://github.com/bucala/Hodiny-s-pocasim/actions/workflows/release.yml)
![Verzia](https://img.shields.io/badge/verzia-1.7.0-ff9e6b)
![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3ddc84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.1-7f52ff?logo=kotlin&logoColor=white)
![Compose](https://img.shields.io/badge/Jetpack%20Compose-BOM%202024.12-4285f4)

[📥 Inštalácia](#-inštalácia) ·
[✨ Funkcie](#-funkcie) ·
[🖼️ Galéria](#️-galéria) ·
[🔋 Batéria](#-šetrenie-batérie) ·
[🧱 Architektúra](#-architektúra) ·
[🛠️ Build a vydanie](#️-build-a-vydanie) ·
[❓ FAQ](#-faq) ·
[📜 Changelog](CHANGELOG.md)

![Widget na ploche – jednoduchý a preklápací štýl](docs/screenshots/home-widget.png)

</div>

> [!NOTE]
> Náhľady sú vyrenderované z kódu aplikácie cez Compose Desktop (rovnaké rozmery ako widget na
> ploche). Preklápací štýl tu používa systémový bezpätkový font; na Androide je to užší
> `sans-serif-condensed` Bold.

---

## 📥 Inštalácia

<details open>
<summary><b>Stiahnuť hotové APK</b> (odporúčané)</summary>

1. Otvor [**Releases**](https://github.com/bucala/Hodiny-s-pocasim/releases) a stiahni
   `MY-Clock-Weather-1.7.0-release.apk`.
   *Vývojová verzia:* [Actions → Android build](https://github.com/bucala/Hodiny-s-pocasim/actions/workflows/android.yml)
   → posledný beh → **Artifacts** → `MY-Clock-Weather-apk`.
2. Otvor APK v telefóne a povoľ inštaláciu z tohto zdroja.
3. Spusti **MY Clock & Weather**, povoľ približnú polohu (alebo vyhľadaj mesto) a nastav vzhľad.
4. Pridaj widget: dlhé podržanie plochy → *Widgety* → **MY Clock & Weather**
   (alebo tlačidlo *Pridať widget na plochu* v aplikácii).

</details>

<details>
<summary><b>Xiaomi / HyperOS – odporúčané nastavenia</b></summary>

- *Nastavenia → Aplikácie → MY Clock & Weather → Autoštart*: **zapnúť**
- *Šetrič batérie*: **Bez obmedzení**
- Pre okamžitý čas po rozsvietení: *Automatické spúšťanie* a batéria *Bez obmedzení*
- Pri animácii po odomknutí: *Zobrazovať cez iné aplikácie* (aplikácia ťa tam presmeruje sama)

Bez toho môže systém službu widgetu po čase ukončiť – widget potom funguje ďalej, ale čas
jednoduchého štýlu sa po odomknutí môže obnoviť s oneskorením.

</details>

---

## ✨ Funkcie

| | Funkcia | Popis |
|---|---|---|
| 🔤 | **Jednoduchý štýl** | Veľký čas vo fonte zamykacej obrazovky, počasie priamo na tapete |
| 🗂️ | **Preklápacie karty** | Karty s pántmi a 3D preklopením, sklenená doska, témy Svetlá / Tmavá / Sklo |
| 🧩 | **Obsah widgetu** | Počasie, predpoveď, detaily – *Auto / Zobraziť / Skryť* v každej veľkosti |
| ⏱️ | **Iba hodiny** | Hodiny cez celý widget, veľkosť 40–100 %, rozloženie aj *pod sebou* |
| 📱 | **Telefón / tablet** | Na tablete hodiny vľavo a počasie vpravo, väčšie písmo |
| 🎨 | **11 fontov + vlastný** | Anton, Bebas Neue, League Gothic, Big Shoulders, Oswald, Teko, Barlow, Saira, Orbitron… |
| ⏱️ | **Okamžitý čas** | Správny čas už pri rozsvietení displeja, nie až po odomknutí |
| 🎨 | **Material 3** | Nastavenia v štyroch skupinách s náhľadom, svetlé / tmavé, farby z tapety |
| 🌦️ | **Animácia po odomknutí** | 3,4 s scéna podľa počasia; prvé ťuknutie ju do 0,4 s skryje |
| 🏠 | **Animácie na ploche** | Živá ikona počasia a blikajúca dvojbodka, iba keď je plocha na displeji |
| 🌤️ | **Okno s počasím** | Ťuk na počasie vo widgete: *Dnes / Zajtra / 7 dní*, graf po hodinách, vietor, tlak, UV, východ/západ slnka |
| 🕺 | **Hodinové prekvapenie** | GIF vo voľnom mieste widgetu: objavenie 2 s, 6 cyklov, zmiznutie 2 s – všetko nastaviteľné |
| 📡 | **Offline** | Open-Meteo + záloha OpenWeatherMap, cache v DataStore |
| 🌅 | **Obloha podľa počasia** | Pozadie skla mení farbu podľa dennej doby (svitanie, deň, súmrak, noc) a počasia |
| 🎨 | **Material You** | Farby hodín a minút z tapety (Android 12+), na svetlej tapete tmavšie odtiene |
| 🖼️ | **Farby podľa tapety** | Widget zistí, čo je na tapete práve za ním, a prepne čas aj texty na tmavé alebo svetlé – ako hodiny zamykacej obrazovky; po otočení tabletu podľa novej polohy |
| 🌙 | **Nočný režim** | Po západe slnka stlmený jas alebo červený odtieň – na nočný stolík |
| 🖌️ | **Sady ikon** | Súčasná, plochá, čiarová, retro lesklá; zaoblenie a priehľadnosť dosky posuvníkmi |
| 🧱 | **Každý widget zvlášť** | Pri pridaní widgetu výber štýlu, fontu a ikon; vlastné alebo spoločné nastavenie |
| 👁️ | **Presný náhľad** | Nastavenia ukazujú skutočný widget z plochy pri každej zmene |
| 💾 | **Záloha** | Export a import nastavení do súboru JSON |
| ⚡ | **Dlaždica** | Rýchle nastavenia: okamžitá aktualizácia počasia |
| 🗺️ | **Radar zrážok** | Animovaná mapa RainViewer v okne s počasím |
| 🌃 | **Šetrič obrazovky** | Hodiny a počasie pri nabíjaní (náhrada Always-On), widget aj na zamknutej obrazovke tam, kde to systém dovolí |
| ⌚ | **Wear OS** | Dlaždica na hodinkách s rovnakými farbami hodín a počasím z telefónu |
| 🪟 | **Vzhľad okna s počasím** | Farba pozadia a textu, krytie a rozmazanie plochy za oknom (Android 12+), predvoľby Čierne / Sklo / Grafit / Nočná modrá / Svetlé |

<details>
<summary><b>🔤 Jednoduchý štýl – všetky voľby</b></summary>

- **Font hodín:** „Zamykacia obrazovka“ (Anton zúžený na 58 %), Anton, Bebas Neue, League Gothic,
  Big Shoulders, Oswald, Teko, Barlow Condensed, Saira Extra Condensed, Orbitron (digitálny),
  systémový úzky alebo **vlastný súbor .ttf/.otf**. Systémový font zamykacej obrazovky
  (napr. HyperOS) aplikácie načítať nemôžu – presný font sa dá pridať ako vlastný súbor.
  Zvolený font (aj vlastný súbor) platí v aplikácii aj na widgete na ploche.
- **Šírka písma:** 45–100 % (zúženie cez layout, funguje s každým fontom).
- **Farby:** samostatne pre hodiny a minúty (predvoľby + odtieň / sýtosť / jas).
- **Rozloženie času:** na stred · vľavo · vľavo + deň a dátum · pod sebou.
- Voliteľná dvojbodka medzi hodinami a minútami.

Pribalené fonty sú pod licenciou SIL OFL 1.1 – pozri [`third_party/fonts/`](third_party/fonts/).

</details>

<details>
<summary><b>🖼️ Farby podľa tapety (1.6.0)</b></summary>

Ako hodiny zamykacej obrazovky: widget sa pozrie, čo je na tapete **presne za ním**, a podľa toho
nastaví farby (záložka *Farby* → *Farby podľa tapety*, predvolene zapnuté).

- **Svetlá tapeta** (obloha, sneh) → čas, deň, dátum, počasie aj predpoveď sú tmavé so svetlou
  žiarou; **tmavá tapeta** → svetlé s tieňom ako doteraz. Hodiny a minúty si nechajú svoj odtieň,
  iba sa stmavia alebo zosvetlia, kým nie sú čitateľné (kontrast aspoň 3 : 1). Každá časť sa
  rozhoduje zvlášť – hodiny podľa oblohy hore, počasie podľa kopca dole.
- **Preklápací štýl:** texty na sklenenej doske sa riadia doskou aj tapetou pod ňou (polopriehľadná
  doska na svetlej tapete), dátum a počasie pod doskou priamo tapetou.
- **Poloha widgetu:** launcher ju aplikácii neoznámi – stačí **raz ťuknúť na widget** (mimo
  počasia) a systém k ťuku pridá jeho obdĺžnik na obrazovke. Na tablete sa poloha učí pre
  **každú orientáciu zvlášť**; kým v novej orientácii neťukneš, odvodí sa z druhej. Po otočení
  sa widget prekreslí s farbami podľa časti tapety, ktorá je za ním teraz.
- **Zmena tapety** sa prejaví do 2 s (systém zmenu oznámi), zmena polohy po ťuku do 3 s.
- **Náhľad v nastaveniach** ukazuje za widgetom skutočný výrez tapety z plochy.

**Povolenie:** obrázok tapety Android aplikáciám bez povolenia nevydá.

| Android | Čo treba | Bez povolenia |
|---|---|---|
| 8.0 | nič | – |
| 8.1 – 12 | *Fotky a médiá* (čítanie úložiska) | celkový tón tapety |
| 13 + | *Prístup ku všetkým súborom* (13 podľa výrobcu, 14+ vždy) | celkový tón tapety |

Bez povolenia sa farby riadia **celkovým tónom tapety**, ktorý systém zverejňuje každému
(WallpaperColors, od Androidu 12 aj s nápovedou „tmavý text“) – rovnaký pre celý widget.
Aplikácia z úložiska nečíta nič iné ako tapetu; zmenšená kópia (640 px) ostáva v jej súkromnom
priečinku a po odobratí povolenia sa zmaže. Živá (animovaná) tapeta obrázok nemá – vtedy tiež
celkový tón.

> [!NOTE]
> Tapetu, ktorá sa pri listovaní plochami posúva (paralaxa), mapuje aplikácia ako výrez na stred
> obrazovky – na okrajových plochách sa farba môže mierne líšiť od skutočnosti.

</details>

<details>
<summary><b>🌤️ Okno s kompletným počasím a 🕺 hodinové prekvapenie</b></summary>

**Ťuk na počasie alebo predpoveď** vo widgete otvorí vyskakovacie okno na 75 % výšky displeja
(rýchle ťukanie inde vo widgete = easter egg):

- záložky **Dnes / Zajtra / 7 dní**, čierno-biele okno (čierne pozadie, biely text),
- veľká teplota s animovanou ikonou, pocitová teplota, *Deň / Noc*,
- graf teplôt po hodinách s ikonami a pravdepodobnosťou zrážok (posúva sa do strany),
- podrobnosti: vietor so smerom, nárazy, vlhkosť, tlak, UV index, zrážky, východ a západ slnka,
- ťuk mimo okna alebo na × ho zavrie.

**Hodinové prekvapenie (GIF)** – vo voľnom mieste widgetu (predvolene vpravo dole) sa raz
za hodinu objaví animácia: za 2 s sa vynorí, odohrá 6 cyklov a za 2 s zmizne. Hrá sa iba pri
svietiacom displeji. V sekcii *Hodinové prekvapenie (GIF)* sa dá úplne vypnúť a nastaviť
poloha, veľkosť, dĺžka objavenia/zmiznutia, počet cyklov a interval; tlačidlo *Prehrať teraz*.
Pri zmene polohy či veľkosti sa animácia ukáže priamo v náhľade widgetu hore.

**Easter egg** – rýchle ťuknutia na widget (mimo počasia) prehrajú animáciu hneď. Počet ťuknutí (2 – 6, predvolene 3) aj vypnutie sú v tej istej sekcii; pod nimi je diagnostika (posledný ťuk a výsledok posledného spustenia).

Vlastný GIF: `python3 tools/import_fun_gif.py animacia.gif` – odstráni biele pozadie spojené
s okrajom (biele časti postavy ostanú), oreže, zmenší na 240 px a prevzorkuje na 100 ms.

</details>

<details>
<summary><b>🌅 Vzhľad, nočný režim a každý widget zvlášť (1.2.0)</b></summary>

- **Obloha podľa počasia** (štýl Sklo alebo panel v jednoduchom štýle): farby noci, svitania, dňa
  a súmraku sa plynulo prelínajú okolo východu a západu slnka; zamračené a daždivé počasie oblohu
  zošedí. Widget sa pri súmraku prekreslí raz za 15 minút, inak iba pri zmene.
- **Material You:** hodiny a minúty v odtieňoch tapety (Android 12+). Od 1.6.0 na svetlej
  tapete v tmavších odtieňoch (rovnaká farba, čitateľná).
- **Nočný režim:** od západu do východu slnka *stlmený* (priehľadnejší widget) alebo *červený*
  (všetko v červených tónoch, nenarúša tmu).
- **Sady ikon:** súčasná (animovaná), plochá, čiarová a retro lesklá. Platia vo widgete aj v okne
  s počasím. **Zaoblenie** a **priehľadnosť** dosky nastavíš posuvníkmi.
- **Každý widget zvlášť:** pri pridaní widgetu sa otvorí výber štýlu, fontu (alebo témy) a ikon.
  Widget môže mať *vlastný* vzhľad alebo používať *spoločný*. Správanie (obnovovanie, GIF,
  animácia po odomknutí) je vždy spoločné. Nastavenia upravujú widget, ktorý máš na ploche.
- **Presný náhľad:** náhľad v nastaveniach je skutočný widget z plochy (rovnaký kód) so skutočným
  počasím a jeho animáciami, mení sa pri každej zmene.
- **Záloha:** *Exportovať* uloží nastavenia a polohu do súboru `.json`, *Importovať* ich obnoví.
- **Dlaždica v rýchlych nastaveniach** „Počasie“ – ťuk okamžite stiahne počasie a prekreslí widgety.

</details>

<details>
<summary><b>🪟 Okno s počasím (1.3.0)</b></summary>

- **Okno s počasím:** v sekcii *Okno s počasím* zvolíš predvoľbu alebo vlastnú farbu pozadia
  a textu (aj graf a čiary), **krytie** pozadia 20–100 % a **rozmazanie** plochy za oknom.
  Rozmazanie robí kompozítor systému (Android 12+) jedným prechodom na GPU iba počas otvoreného
  okna; ak ho systém vypne (šetrič batérie), ostane priehľadnosť. *Vyskúšať okno* ho hneď otvorí.

</details>

<details>
<summary><b>🗺️ Radar, 🌃 zamknutá obrazovka a ⌚ Wear OS</b></summary>

- **Radar zrážok:** záložka *Radar* v okne s počasím – posledné ~2 hodiny ako animácia nad tmavou
  mapou, bodka = tvoja poloha, ťuk zastaví/spustí. Dáta © [RainViewer](https://www.rainviewer.com),
  mapa © OpenStreetMap a CARTO.
- **Zamknutá obrazovka:** widget je označený aj pre zamknutú obrazovku, no tú pre widgety tretích
  strán podporujú len niektoré systémy (napr. novšie tablety s čistým Androidom). **Xiaomi
  HyperOS / MIUI widgety tretích strán na zamknutú obrazovku ani do Always-On nepúšťa** –
  systémové AOD si kreslí výrobca sám.
- **Šetrič obrazovky (náhrada Always-On):** *Nastavenia → Displej → Šetrič obrazovky →
  MY Clock & Weather.* Pri nabíjaní ukáže widget na čiernom pozadí, každú minútu sa jemne posunie
  (ochrana pred vypálením OLED) a v noci stlmí jas.
- **Wear OS:** samostatné APK `MY-Clock-Weather-Wear-*.apk` pre hodinky. Dlaždica ukáže čas vo
  farbách hodín a minút z widgetu, ikonu, teplotu, min/max a miesto. Počasie posiela telefón
  (Wearable Data Layer), čas tiká priamo na hodinkách. Telefón aj hodinky musia mať APK z toho
  istého vydania (rovnaký podpis), inak sa nespoja.

</details>

<details>
<summary><b>🎨 Aplikácia v Material 3 (1.7.0)</b></summary>

![Nastavenia v štyroch skupinách: telefón svetlý a tmavý, tablet](docs/screenshots/settings-material.png)

| Skupina | Čo v nej je |
|---|---|
| **Hodiny** | štýl, 24 h, font a šírka písma, veľkosť a rozloženie času, telefón / tablet |
| **Farby** | farby podľa tapety, farby hodín a minút, doska, nočný režim |
| **Počasie** | poloha a interval, obsah widgetu, sada ikon, okno s počasím |
| **Správanie** | okamžitý čas, animácie, animácia pri odomknutí, GIF, záloha |

**Okamžitý čas po rozsvietení** (predvolene zapnutý): čas jednoduchého štýlu je obrázok od
aplikácie, preto malá služba s tichou notifikáciou drží aplikáciu pripravenú a správny čas pošle
už pri rozsvietení displeja. Pri preklápacích kartách ani bez widgetu na ploche nebeží.

</details>

<details>
<summary><b>🧩 Obsah widgetu a iba hodiny</b></summary>

![Doplnky pod hodinami v rôznych kombináciách](docs/screenshots/widget-content.png)

*Auto* = podľa veľkosti widgetu:

| Veľkosť | Výška | Počasie | Predpoveď | Detaily |
|---|---|:-:|:-:|:-:|
| Kompakt 4×2 | < 165 dp | ✅ | – | – |
| Štandard 4×3 | < 255 dp | ✅ | ✅ | – |
| Max 4×4 | ≥ 255 dp | ✅ | ✅ | ✅ |

*Zobraziť / Skryť* platí v každej veľkosti a v oboch štýloch. **Iba hodiny** skryje všetko
ostatné; **Veľkosť hodín** zmenší iba hodiny, doplnky ostanú rovnako veľké.

![Iba hodiny a rozloženie pod sebou](docs/screenshots/clock-only.png)

</details>

<details>
<summary><b>📱 Režim telefón / tablet</b></summary>

![Tablet: hodiny vľavo, počasie a predpoveď vpravo](docs/screenshots/tablet.png)

*Auto* = tablet, ak má displej najkratšiu stranu aspoň 600 dp. Na tablete má drobný text
minimum 12 dp a na širokom widgete (šírka ≥ 1,4 × výška) sú hodiny vľavo a doplnky v stĺpci
vpravo; preklápací štýl dá predpoveď do docku vedľa skla. Na displeji širšom ako 700 dp sú
nastavenia rozdelené: lišta skupín vľavo, náhľad v strede, voľby vpravo.

</details>

<details>
<summary><b>🌦️ Animácia po odomknutí</b></summary>

![Scény animácie pri odomknutí](docs/screenshots/unlock-overlay.png)

Slnečné lúče, mesiac a hviezdy, rozostupujúce sa oblaky a hmla, dážď s kvapkami na skle, búrka
s bleskami, sneženie. Okno je priehľadné pre dotyky a nezoberie fokus – telefón sa dá hneď
ovládať. **Prvé ťuknutie** (napr. na ikonu) prejde do launchera a animácia do 0,4 s zmizne.

```mermaid
sequenceDiagram
    participant S as Systém
    participant U as UnlockOverlayService
    participant W as Overlay okno
    S->>U: ACTION_USER_PRESENT (odomknutie)
    U->>W: zobraz scénu podľa počasia (3,4 s)
    alt prvé ťuknutie
        S-->>W: ACTION_OUTSIDE (dotyk ide do launchera)
        W->>W: fade-out 0,4 s
    else zhasnutie displeja
        S->>U: ACTION_SCREEN_OFF
        U->>W: okamžite zavrieť
    end
    U->>U: počasie > 20 min → obnoviť (WorkManager)
```

- Vyžaduje oprávnenie **Zobrazovať cez iné aplikácie**.
- `ACTION_USER_PRESENT` sa od Androidu 8 nedá prijímať z manifestu, preto beží nenápadná
  služba v popredí s tichou notifikáciou. Po reštarte telefónu sa spustí sama.

</details>

<details>
<summary><b>🏠 Widget na ploche a animácie na ploche</b></summary>

![Slučka snímok animovanej ikony](docs/screenshots/home-animation-frames.png)

- **Jednoduchý štýl:** čas, deň, dátum a teplotu kreslí aplikácia do obrázka **zvoleným fontom**.
  Launcher totiž font pribalený v aplikácii nenačíta a nahradil by ho systémovým písmom.
  Čas obnovuje raz za minútu nebudiaci budík: kým displej nesvieti a zariadenie spí, nič nebeží
  a čas sa doplní hneď po rozsvietení. Aplikácia na to potrebuje povolenie presných budíkov
  (pri hodinách ho Android 13+ udelí automaticky).
- **Preklápací štýl:** čas kreslí systémový `TextClock` (presný bez budíkov); od Androidu 12
  dostane launcher presné rozloženie pre každú veľkosť, ktorú widget môže mať.
- Ťuknutie na počasie otvorí okno s počasím, rýchle ťukanie kdekoľvek inde vo widgete easter egg (počet ťuknutí 2 – 6, predvolene 3). Ťuk mimo počasia zároveň prezradí polohu widgetu pre *Farby podľa tapety*.
- **Animácie na ploche** (predvolene vypnuté): ikona počasia je slučka 18 snímok (6 s, bez švu)
  vo `ViewFlipper`-i, dvojbodka bliká raz za sekundu. Prehráva ich **launcher, iba keď je plocha
  na displeji**. Ak by sa snímky nezmestili do pamäte launchera, widget ostane statický.
- **Frekvencia animácií** (*Auto* / 30 / 60 / 90 / 120 Hz – iba tie, ktoré displej podporuje):
  *Auto* necháva frekvenciu na systéme; trvalé animácie v aplikácii kreslí najviac 60 snímok/s
  (na 90 Hz 45, na 120 Hz 60) a animácia pri odomknutí ide plnou frekvenciou displeja. Pevná
  hodnota si ju vyžiada aj od systému. Widget na ploche sa mení len pár ráz za sekundu a skladá
  ho launcher, takže ho frekvencia nezaťaží.
- **Väčší widget:** po pridaní sa dá roztiahnuť o 2 riadky / stĺpce viac (napr. 4×6, tablet 6×6);
  počasie, predpoveď a údaje vtedy zaberú voľné miesto. Koľko dovolí, určuje aj mriežka launchera.

> [!IMPORTANT]
> Na ploche sa nespúšťa vlastný kód (RemoteViews), preto preklápanie kariet a plynulý pohyb
> ako v aplikácii tam nie sú. **Vlastný súbor fontu** sa na ploche použiť nedá – widget vtedy
> použije Anton s tvojou šírkou písma.

</details>

---

## 🖼️ Galéria

<details>
<summary>Rozloženia a témy preklápacieho štýlu</summary>

![Rozloženia a témy](docs/screenshots/layouts.png)
![Preklápací štýl s rôznym obsahom](docs/screenshots/flip-content.png)

</details>

<details>
<summary>Sekvencia preklopenia karty</summary>

![Sekvencia preklopenia](docs/screenshots/flip-sequence.png)

Karta má 5 vrstiev: statická horná polovica (nová hodnota), statická spodná (stará), horná
klapka (0° → −90°), spodná klapka (rub = nová, 90° → 0°) a overlay so štrbinou a pántmi.
Pád je zrýchlený (`FastOutLinearIn`, 210 ms), dopad je pružina s prekmitom. Animačné hodnoty sa
čítajú iba v draw/layer fáze, takže sa neprekresľuje kompozícia.

</details>

<details>
<summary>Ikony všetkých typov počasia</summary>

![Počasie](docs/screenshots/conditions.png)

</details>

---

## 🔋 Šetrenie batérie

| Kedy | Čo beží |
|---|---|
| Displej **zhasnutý** | Nič: žiadne animácie, žiadne tikanie, sieť až keď je počasie staršie ako 90 min |
| **Zamknuté**, displej svieti | Obnova času widgetu raz za minútu (jeden malý obrázok) |
| **Odomknutie** | Animácia 3,4 s (ak je zapnutá), obnova počasia staršieho ako 20 min |
| Plocha na displeji | Launcher prehráva snímky widgetu (ak sú zapnuté animácie na ploche) |
| Interval prekvapenia, displej svieti | ~28 s snímky GIF-u (ak je zapnuté); pri zhasnutom displeji sa vynechá |
| Aplikácia otvorená | Animácie a náhľad iba pri viditeľnom okne |

- Žiadne wakelocky ani polling. Minútový budík času (jednoduchý štýl) zariadenie nebudí,
  polnočný budík je nepresný.
- WorkManager iba so sieťou, s exponenciálnym opakovaním; cache sa nesťahuje znova, ak je mladšia
  ako 10 min a poloha sa nezmenila o viac ako 2 km.
- Poloha iba na úrovni mesta (`BALANCED_POWER_ACCURACY`), na pozadí len posledná známa –
  netreba `ACCESS_BACKGROUND_LOCATION`.

---

## 🧱 Architektúra

```mermaid
flowchart LR
    subgraph Zdroje
        OM[Open-Meteo] --> R
        OWM[OpenWeatherMap<br/>záloha] -.-> R
        LOC[Poloha / mesto] --> R
    end
    R[WeatherRepository] <--> DS[(DataStore cache)]
    WM[WeatherRefreshWorker<br/>15–30 min] --> R
    R --> VM[WeatherViewModel] --> UI[SettingsScreen<br/>živý náhľad]
    R --> HW[HomeWidgets] --> RV[HomeWidgetRenderer<br/>RemoteViews]
    SET[(WidgetSettings)] --> UI & HW
    SPEC[HomeWidgetSpecs<br/>rozmery] --> UI & RV
    R --> OV[UnlockOverlayService] --> WIN[Overlay okno]
```

<details>
<summary><b>Štruktúra súborov</b></summary>

```
app/src/main/java/sk/bucala/flipweather/
├── FlipWeatherApp.kt / AppContainer.kt  # Application + jednoduché DI, plánovanie aktualizácií
├── MainActivity.kt                 # nastavenia so živým náhľadom
├── data/                           # WeatherRepository, modely, Open-Meteo / OWM / Geocoding, DataStore, poloha
├── settings/WidgetSettings.kt      # štýl, font, farby, rozloženie, obsah, telefón/tablet, animácie
├── work/                           # WeatherRefreshWorker, RefreshScheduler
├── homewidget/                     # App Widget: provider, aktualizácie, RemoteViews renderer, fonty, tapeta a poloha widgetu
├── overlay/                        # služba USER_PRESENT, overlay okno, oprávnenia, BootReceiver
└── ui/
    ├── settings/                   # SettingsScreen, ColorPicker, ClockFonts, sekcie plochy a odomknutia
    ├── flipclock/                  # FlipCard, FlipClock
    ├── weather/                    # procedurálna grafika počasia (aj slučky pre plochu)
    ├── homewidget/                 # HomeWidgetSpecs, WidgetContent, HomeWidgetArt, WallpaperBackdrop (farby podľa tapety)
    ├── overlay/                    # scény animácie po odomknutí, náhľad
    └── widget/                     # WeatherClockWidget, SimpleClockWeatherWidget, ClockWeatherWidget
app/src/main/res/layout/widget_*.xml # generované: tools/generate_widget_layouts.py
app/src/test/java/…                 # 105 JVM testov
fastlane/metadata/android/          # názov, popis a changelogy pre obchody (sk-SK, en-US)
```

</details>

---

## 🛠️ Build a vydanie

```mermaid
flowchart LR
    P[git push] --> CI[Android build<br/>testy · debug + release APK · lint] --> A[Artifacts]
    T[značka v1.0.0] --> REL[Release APK<br/>testy · podpis] --> GR[GitHub Release<br/>APK + poznámky z CHANGELOG]
```

<details open>
<summary><b>Lokálne</b> (Android Studio Ladybug+ alebo SDK 35, JDK 17)</summary>

```bash
tools/build_apk.sh release
```

```bash
tools/build_apk.sh debug
```

Výsledok: `app/build/outputs/apk/<typ>/MY-Clock-Weather-1.1.0-<typ>.apk`.
Iba testy:

```bash
./gradlew :app:testDebugUnitTest
```

</details>

<details>
<summary><b>Nové vydanie</b></summary>

1. Zmeň `appVersion` v [`app/build.gradle.kts`](app/build.gradle.kts) (`versionCode` sa dopočíta:
   major·10000 + minor·100 + patch).
2. Doplň sekciu do [`CHANGELOG.md`](CHANGELOG.md) a súbor
   `fastlane/metadata/android/{sk-SK,en-US}/changelogs/<versionCode>.txt`.
3. Vytvor a pushni značku – workflow *Release APK* zostaví APK a vytvorí GitHub Release:

```bash
git tag v1.1.0
```

```bash
git push origin v1.1.0
```

</details>

<details>
<summary><b>Vlastný podpis APK</b> (GitHub Secrets)</summary>

| Secret | Obsah |
|---|---|
| `SIGNING_KEYSTORE_BASE64` | keystore (`base64 -w0 release.jks`) |
| `SIGNING_STORE_PASSWORD` | heslo keystoru |
| `SIGNING_KEY_ALIAS` | alias kľúča |
| `SIGNING_KEY_PASSWORD` | heslo kľúča |

Bez nich sa release APK podpíše debug kľúčom – dá sa nainštalovať, ale každé zostavenie na
inom počítači má iný podpis (pred aktualizáciou treba starú verziu odinštalovať). Lokálne
stačí nastaviť rovnomenné premenné prostredia a `SIGNING_KEYSTORE_FILE` (cesta ku keystoru).

</details>

<details>
<summary><b>Layouty widgetu a OpenWeatherMap</b></summary>

RemoteViews nevedia meniť font ani orientáciu za behu, preto má každý font vlastný layout.
Po zmene generátora:

```bash
python3 tools/generate_widget_layouts.py
python3 tools/generate_app_icon.py        # ikona aplikácie (pip install fonttools pillow)
```

Voliteľná záloha OpenWeatherMap: do `local.properties` pridaj `owm.apiKey=...`.

</details>

---

## ❓ FAQ

<details>
<summary>Prečo na ploche nie je font z mojej zamykacej obrazovky?</summary>

Systémové fonty zamykacej obrazovky (HyperOS, One UI…) aplikácie načítať nemôžu. V aplikácii
sa dá vybrať vlastný súbor .ttf/.otf; widget na ploche ho však použiť nevie (RemoteViews), tam
sa použije najbližší pribalený font.

</details>

<details>
<summary>Spotrebúva animácia na ploche batériu, keď je displej zhasnutý?</summary>

Nie. Snímky prepína launcher a iba kým je jeho okno viditeľné. Pri zhasnutom displeji alebo
v inej aplikácii stoja a aplikácia nebeží.

</details>

<details>
<summary>Mám displej 90 / 120 Hz – mám nastaviť frekvenciu animácií?</summary>

Netreba, *Auto* je kompromis: plynulé animácie, ale nie viac ako 60 snímok/s pre tie, čo bežia
stále. Pevných 30 Hz šetrí batériu (napr. TV alebo starší tablet), 90 / 120 Hz je najplynulejšie
v aplikácii. Na widget na ploche nastavenie nemá vplyv.

</details>

<details>
<summary>Prečo aplikácia pýta „Prístup ku všetkým súborom“?</summary>

Iba pre *Farby podľa tapety*: od Androidu 13 systém vydá obrázok tapety len aplikácii s týmto
povolením (na 8.1 – 12 stačí čítanie fotiek a médií). Povolenie je dobrovoľné – bez neho widget
použije celkový tón tapety, ktorý systém zverejňuje každému. Aplikácia nečíta nič iné ako tapetu
a ani tapetu, ani jej zmenšenú kópiu nikam neodosiela – ostáva v jej súkromnom priečinku.

</details>

<details>
<summary>Farby widgetu nesedia s tapetou za ním.</summary>

Ťukni raz na widget (mimo počasia) – aplikácia sa tým naučí, kde na ploche leží. Na tablete to
urob v každej orientácii. Ak máš tapetu, ktorá sa pri listovaní posúva, farba sa môže na
okrajových plochách mierne líšiť.

</details>

<details>
<summary>Animácia po odomknutí sa po čase prestane zobrazovať.</summary>

Systém ukončil službu. Na Xiaomi / HyperOS povoľ *Autoštart* a batériu *Bez obmedzení*
(pozri [Inštalácia](#-inštalácia)).

</details>

<details>
<summary>Počasie sa neaktualizuje.</summary>

Skontroluj povolenie polohy alebo vyber mesto ručne. Obnova beží iba so sieťou; pri zhasnutom
displeji až keď sú dáta staršie ako 90 min. V aplikácii je tlačidlo *Obnoviť*.

</details>

---

<div align="center">

Zmeny: [`CHANGELOG.md`](CHANGELOG.md) ·
Fonty: SIL OFL 1.1 · Dáta: [Open-Meteo](https://open-meteo.com)

</div>
