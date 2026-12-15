# Hodiny s počasím – Flip-Clock & Live Weather widget

Android modul (Kotlin + Jetpack Compose) so skeuomorfnými **preklápacími hodinami s bočnými pántmi**,
**animovanou grafikou počasia prekrývajúcou spodnú tretinu kariet**, sklenenou základňou a
**3-dňovou predpoveďou** v oddelenom docku. Zadanie: `widget.md` (špecifikácia projektu).

![Rozloženia a témy](docs/screenshots/layouts.png)
![Sekvencia preklopenia](docs/screenshots/flip-sequence.png)

> Náhľady sú vyrenderované cez Compose Desktop so systémovým bezpätkovým fontom;
> na Androide sa používa `sans-serif-condensed` Bold (Roboto Condensed), ktorý je užší.

## Stav

| Fáza | Obsah | Stav |
|---|---|---|
| 1 | Štruktúra, modely, Open-Meteo + OpenWeatherMap fallback, DataStore cache, WorkManager, poloha, vyhľadávanie miest | ✅ |
| 2 | Flip karta s pántmi, štrbinou, 3D flip; sklenený layout s hero ikonou | ✅ |
| 3 | Widget na ploche (App Widget): Compact 4×2 / Standard 4×3 / Max Area 4×4 podľa výšky | ✅ |
| 4 | Fullscreen animácia počasia pri odomknutí (`ACTION_USER_PRESENT`) | ✅ |
| 5 | Nastavenia (štýl, veľkosť, téma, font, farby, rozloženie času, obsah widgetu, iba hodiny, telefón / tablet, poloha, interval, animácie), šetrenie batérie | ✅ |

## Štruktúra

```
app/src/main/java/sk/bucala/flipweather/
├── FlipWeatherApp.kt / AppContainer.kt   # Application + jednoduché DI, plánovanie aktualizácií
├── MainActivity.kt                 # demo: reálne/ukážkové dáta, výber polohy, layout, téma
├── data/
│   ├── WeatherRepository.kt        # jediný zdroj pravdy: cache → UI, sieť ju len aktualizuje
│   ├── SampleWeather.kt            # ukážkové dáta (bez siete)
│   └── local/WidgetSettingsStore.kt # uložené nastavenia vzhľadu
│   ├── model/                      # WeatherSnapshot, CurrentWeather, DailyForecast, GeoLocation, LocationSettings
│   ├── remote/                     # HttpFetcher, OpenMeteoClient, OpenWeatherMapClient, GeocodingClient
│   ├── local/                      # WeatherStore (rozhranie), DataStoreWeatherStore, SnapshotCodec (JSON + verzia)
│   └── location/                   # DeviceLocationSource, FusedDeviceLocationSource (+ Geocoder na názov mesta)
├── settings/WidgetSettings.kt     # štýl, font, šírka, farby, rozloženie času, obsah, telefón/tablet, animácie
├── work/                           # WeatherRefreshWorker, RefreshScheduler (15–30 min, iba so sieťou)
├── homewidget/                     # App Widget: ClockWeatherWidgetProvider, HomeWidgets (aktualizácie),
│                                   # HomeWidgetRenderer (RemoteViews), WidgetFonts (metriky fontov)
├── overlay/                        # UnlockOverlayService (USER_PRESENT), WeatherOverlayWindow,
│                                   # UnlockOverlay (oprávnenia), BootReceiver
└── ui/
    ├── WeatherViewModel.kt         # stav pre obrazovku: snapshot, nastavenia, obnovenie, vyhľadávanie
    ├── settings/                   # SettingsScreen (náhľad + nastavenia), ColorPicker, ClockFonts
    ├── theme/WidgetTheme.kt        # palety Light / Dark / Glass
    ├── flipclock/                  # FlipCard (jadro split-flap karty), FlipClock
    ├── weather/                    # procedurálna animovaná grafika počasia
    ├── homewidget/                 # HomeWidgetSpecs (rozmery widgetu, čistý Kotlin), WidgetContent (obsah,
    │                               # telefón/tablet), HomeWidgetArt (bitmapy, snímky animácie)
    ├── overlay/                    # UnlockOverlayScene (scény slnko/mesiac/oblaky/hmla/dážď/búrka/sneh), náhľad
    └── widget/                     # WeatherClockWidget (výber štýlu), SimpleClockWeatherWidget,
                                    # ClockWeatherWidget, WidgetLayout – rozmery z HomeWidgetSpecs
app/src/main/res/layout/widget_*.xml # vygenerované: tools/generate_widget_layouts.py
app/src/test/java/…                 # 46 JVM testov (dáta, nastavenia, obsah a rozmery widgetu, animácie, overlay)
```

## Dáta a aktualizácie (fáza 1)

- **Zdroje:** Open-Meteo (primárny, bez kľúča) → OpenWeatherMap (fallback, iba ak je v
  `local.properties` nastavené `owm.apiKey=...`). Ak zlyhajú všetky, widget ďalej zobrazuje cache.
- **Cache:** posledný snímok počasia a nastavenia polohy v Preferences DataStore (JSON s verziou;
  poškodená/stará cache sa ticho zahodí). Widget teda funguje aj offline.
- **Obnovenie:** `WorkManager` každých 30 min (nastaviteľné 15–30) len pri dostupnej sieti,
  s exponenciálnym opakovaním. V popredí sa obnovuje pri návrate do aplikácie. Repozitár
  nesťahuje znova, ak je cache mladšia ako 10 min a poloha sa nezmenila o viac než 2 km.
- **Poloha:** iba `ACCESS_COARSE_LOCATION` a `PRIORITY_BALANCED_POWER_ACCURACY` (úroveň mesta,
  nízka spotreba). Na pozadí sa nevyžaduje čerstvá poloha ani `ACCESS_BACKGROUND_LOCATION`:
  worker použije poslednú známu polohu, inak poslednú uloženú.
- **Ručná poloha:** vyhľadávanie cez Open-Meteo Geocoding; vybrané mestá sa ukladajú do
  zoznamu nedávnych (max 8) a sú dostupné offline.

## Štýly widgetu a nastavenia

Aplikácia sa otvára ako konfiguračná obrazovka so živým náhľadom hore; každá zmena sa hneď
uloží (DataStore) a prejaví.

- **Preklápacie karty** – pôvodný skeuomorfný dizajn so sklenenou doskou (témy Svetlá / Tmavá / Sklo).
- **Jednoduchý** (predvolený) – bez skla a kariet. Veľký čas vo fonte v štýle zamykacej
  obrazovky, počasie priamo na tapete, čitateľnosť drží jemný tieň.
  - **Font hodín:** „Zamykacia obrazovka" (Anton zúžený na 58 %), Anton, Bebas Neue, League Gothic,
    Big Shoulders, Oswald, Teko, Barlow Condensed, Saira Extra Condensed, Orbitron (digitálny),
    systémový úzky alebo **vlastný súbor .ttf/.otf**. Systémový font zamykacej
    obrazovky (napr. HyperOS) aplikácie nemôžu načítať – presný font sa dá pridať ako vlastný súbor.
  - **Šírka písma:** posuvník 45–100 % (zúženie cez layout, funguje s každým fontom).
  - **Farby:** samostatne pre hodiny a minúty (predvoľby + odtieň/sýtosť/jas).
  - **Rozloženie času:** na stred · vľavo · vľavo + vpravo menším písmom deň a dátum · pod sebou
    (hodiny nad minútami).
  - Voliteľná dvojbodka medzi hodinami a minútami.
- Spoločné: veľkosť (4×2 / 4×3 / 4×4), 24 h formát, poloha (zariadenie / vyhľadané mesto),
  interval aktualizácie (15 / 20 / 30 min).

### Obsah widgetu a iba hodiny

![Doplnky pod hodinami v rôznych kombináciách](docs/screenshots/widget-content.png)

V sekcii *Obsah widgetu* sa pre **Počasie**, **Predpoveď** a **Detaily** volí *Auto / Zobraziť /
Skryť* – v ľubovoľnej veľkosti a v oboch štýloch (aj na ploche). *Auto* = podľa veľkosti
(Kompakt: počasie, Štandard: + predpoveď, Max: + detaily). Prepínač **Iba hodiny** skryje všetko
ostatné a hodiny vyplnia celý widget; **Veľkosť hodín** (40–100 %) zmenší iba hodiny, doplnky
ostanú rovnako veľké.

![Iba hodiny a rozloženie pod sebou](docs/screenshots/clock-only.png)
![Preklápací štýl s rôznym obsahom](docs/screenshots/flip-content.png)

### Telefón / tablet

![Tablet: hodiny vľavo, počasie a predpoveď vpravo](docs/screenshots/tablet.png)

*Zariadenie: Auto / Telefón / Tablet* (Auto = najkratšia strana displeja ≥ 600 dp). V režime
tablet má drobný text väčšie minimum (12 dp) a na širokom widgete (šírka ≥ 1,4 × výška) sú
hodiny vľavo a počasie, predpoveď a detaily v stĺpci vpravo; preklápací štýl dá predpoveď do
docku vedľa skla. Náhľad v aplikácii má skutočný pomer bunky danej veľkosti a na širokom displeji
(≥ 700 dp) je obrazovka rozdelená: náhľad vľavo, nastavenia vpravo.

Pribalené fonty sú pod licenciou SIL OFL 1.1 – pozri `third_party/fonts/`.

## Ako funguje preklopenie

Karta má 5 vrstiev: statická horná polovica (nová hodnota), statická spodná polovica (stará),
horná klapka (stará, `rotationX` 0° → −90° okolo stredovej osi), spodná klapka (rub = nová,
90° → 0°) a overlay so štrbinou a pántmi. Progres 0 → 1 zodpovedá uhlu 0° → −180°.
Pád je zrýchlený (`FastOutLinearIn`, 210 ms), dopad je pružina s prekmitom = mechanické doklepnutie.
Počas pádu sa dynamicky tieňuje klapka, odkrývaná horná polovica aj spodná karta (vrhnutý tieň).
Animačné hodnoty sa čítajú iba v draw/layer fáze, takže animácia neprekresľuje kompozíciu.

## Widget na ploche (fáza 3)

![Widget na ploche – jednoduchý a preklápací štýl](docs/screenshots/home-widget.png)

Pridanie: dlhé podržanie plochy → Widgety → *Hodiny s počasím*, alebo tlačidlo v nastaveniach
aplikácie. Widget preberá štýl, font, farby a rozloženie času z aplikácie.

- **Veľkosť sa vyberá podľa výšky** widgetu: < 165 dp Compact (len čas + počasie),
  < 255 dp Standard (+ 3-dňová predpoveď), inak Max Area (+ pocitová teplota, vietor, vlhkosť).
  Od Androidu 12 launcher dostane presné rozloženie pre každú veľkosť, ktorú widget môže mať.
- **Čas kreslí systémový `TextClock`**, takže je vždy presný na minútu bez budíkov a bez
  prebúdzania aplikácie. Aplikácia widget prekresľuje len pri novom počasí, zmene nastavení,
  o polnoci, pri zmene času/pásma/jazyka.
- Karty, sklo, ikony počasia a pánty sú vopred vyrenderované bitmapy z rovnakého kódu ako
  aplikácia (`HomeWidgetArt`), rozmery počíta `HomeWidgetSpecs` (pokryté testami).
- Ťuknutie na čas otvorí budíky, inde otvorí aplikáciu.

**Animácie na ploche** (prepínač v sekcii *Widget na ploche*, predvolene vypnuté):

![Slučka snímok animovanej ikony (18 snímok, 6 s)](docs/screenshots/home-animation-frames.png)

- Ikona počasia je slučka 18 snímok (6 s) vo `ViewFlipper`-i, ktoré sa prelínajú. Frekvencie
  pohybu sú zaokrúhlené na dĺžku slučky, takže nemá šev (overené po pixeloch).
- Dvojbodka v hodinách (ak je zapnutá) bliká raz za sekundu.
- Prehráva ich **launcher sám a iba kým je plocha viditeľná** – `ViewFlipper` sa zastaví, keď
  okno launchera nie je na displeji (zhasnutý displej, zamknutie, iná aplikácia). Aplikácia pri
  tom nebeží, nemá budíky ani službu.
- Snímky sú v nižšom rozlíšení (max. 128 px) a ich počet sa prispôsobí pamäťovému limitu
  launchera; ak by sa nezmestilo aspoň 8 snímok, ikona ostane statická.

**Obmedzenia launchera (RemoteViews):** vlastný kód sa na ploche nespúšťa, takže preklápanie
kariet a plynulý pohyb ako v aplikácii tam nie sú – animácia je iba prepínanie hotových snímok.
Font sa v RemoteViews nedá nastaviť z kódu, preto má každý pribalený font vlastný layout
(`tools/generate_widget_layouts.py`). **Vlastný súbor fontu** sa na ploche použiť nedá – widget
vtedy použije Anton s vašou šírkou písma.

## Animácia pri odomknutí (fáza 4)

![Scény animácie pri odomknutí (4 snímky z priebehu)](docs/screenshots/unlock-overlay.png)

Po odomknutí telefónu prebehne cez celú obrazovku 3,4 s animácia podľa aktuálneho počasia
(slnečné lúče a odlesk, mesiac a hviezdy, rozostupujúce sa oblaky/hmla, dážď s kvapkami na skle,
búrka s bleskami, sneženie) a plynulo zmizne. Okno je priehľadné pre dotyky a nezoberie fokus,
takže telefón sa dá hneď ovládať. Scéna je čistá funkcia času, kreslí sa hardvérovo akcelerovane.

**Prvé ťuknutie** (napr. na ikonu aplikácie) prejde normálne do launchera a animácia do 0,4 s
plynulo zmizne. Ťuknutie zachytí neviditeľné okno 1 × 1 px (`FLAG_WATCH_OUTSIDE_TOUCH`), ktoré
dostane iba správu „dotyk mimo" – dotyk nijako nezdrží ani nezablokuje.

- Zapína sa v nastaveniach (*Animácia pri odomknutí*), kde sa dá aj vyskúšať každá scéna.
- Vyžaduje oprávnenie **Zobrazenie cez iné aplikácie**.
- `ACTION_USER_PRESENT` sa od Androidu 8 nedá prijímať z manifestu, preto beží nenápadná
  služba v popredí s **tichou trvalou notifikáciou** (dá sa skryť v nastaveniach notifikácií
  kanála). Po reštarte telefónu sa spustí sama.
- **Xiaomi / HyperOS:** povoľte aplikácii *Autoštart* a batériu nastavte na *Bez obmedzení*,
  inak systém službu po čase ukončí.

## Šetrenie batérie

- **Pri zhasnutom displeji nebeží nič:** animácie v aplikácii (ikony, preklápanie, tikanie času)
  bežia iba pri viditeľnom okne (lifecycle ≥ STARTED); animácie na ploche zastaví launcher;
  animácia pri odomknutí sa pri zhasnutí displeja hneď ukončí.
- **Žiadne wakelocky, budíky na minúty ani polling.** Čas na ploche prekresľuje systémový
  `TextClock`; aplikácia sa budí iba pri novom počasí a raz o polnoci (nepresný budík).
- **Sieť šetrne:** periodická práca (WorkManager, iba so sieťou) pri zhasnutom displeji
  nesťahuje, kým nie sú dáta staršie ako 90 min. Po odomknutí sa zastarané (> 20 min) počasie
  obnoví hneď (ak je zapnutá animácia pri odomknutí, inak pri ďalšom behu workera alebo pri
  otvorení aplikácie).
- Poloha iba na úrovni mesta (`BALANCED_POWER_ACCURACY`), na pozadí len posledná známa.
- Služba pre animáciu pri odomknutí nerobí nič okrem čakania na `USER_PRESENT` / `SCREEN_OFF`.

## Build

Požiadavky: Android Studio (Ladybug+) alebo Android SDK 35, JDK 17.

```bash
./gradlew :app:installDebug
```

```bash
./gradlew :app:testDebugUnitTest
```

Po zmene `tools/generate_widget_layouts.py` treba layouty vygenerovať znova:

```bash
python3 tools/generate_widget_layouts.py
```

Stack: AGP 8.7.3, Kotlin 2.1.0, Compose BOM 2024.12.01, minSdk 26.
