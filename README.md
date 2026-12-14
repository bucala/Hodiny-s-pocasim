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
| 3 | Compact 4×2 / Standard 4×3 / Max Area 4×4 | ✅ v Compose · ⏳ napojenie na App Widget |
| 4 | Fullscreen overlay pri odomknutí (`ACTION_USER_PRESENT`) | ⏳ |
| 5 | Nastavenia (téma, overlay, manuálna poloha), pauza animácií pri zhasnutom displeji | ⏳ (`rememberAnimationClock(running)` je pripravený) |

## Štruktúra

```
app/src/main/java/sk/bucala/flipweather/
├── FlipWeatherApp.kt / AppContainer.kt   # Application + jednoduché DI, plánovanie aktualizácií
├── MainActivity.kt                 # demo: reálne/ukážkové dáta, výber polohy, layout, téma
├── data/
│   ├── WeatherRepository.kt        # jediný zdroj pravdy: cache → UI, sieť ju len aktualizuje
│   ├── SampleWeather.kt            # ukážkové dáta (bez siete)
│   ├── model/                      # WeatherSnapshot, CurrentWeather, DailyForecast, GeoLocation, LocationSettings
│   ├── remote/                     # HttpFetcher, OpenMeteoClient, OpenWeatherMapClient, GeocodingClient
│   ├── local/                      # WeatherStore (rozhranie), DataStoreWeatherStore, SnapshotCodec (JSON + verzia)
│   └── location/                   # DeviceLocationSource, FusedDeviceLocationSource (+ Geocoder na názov mesta)
├── work/                           # WeatherRefreshWorker, RefreshScheduler (15–30 min, iba so sieťou)
└── ui/
    ├── WeatherViewModel.kt         # stav pre obrazovku: snapshot, obnovenie, vyhľadávanie s debounce
    ├── theme/WidgetTheme.kt        # palety Light / Dark / Glass
    ├── flipclock/                  # FlipCard (jadro split-flap karty), FlipClock
    ├── weather/                    # procedurálna animovaná grafika počasia
    └── widget/                     # ClockWeatherWidget, ForecastDock, GlassPanel, WidgetLayout
app/src/test/java/…                 # 22 JVM testov dátovej vrstvy (bez Androidu)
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

## Ako funguje preklopenie

Karta má 5 vrstiev: statická horná polovica (nová hodnota), statická spodná polovica (stará),
horná klapka (stará, `rotationX` 0° → −90° okolo stredovej osi), spodná klapka (rub = nová,
90° → 0°) a overlay so štrbinou a pántmi. Progres 0 → 1 zodpovedá uhlu 0° → −180°.
Pád je zrýchlený (`FastOutLinearIn`, 210 ms), dopad je pružina s prekmitom = mechanické doklepnutie.
Počas pádu sa dynamicky tieňuje klapka, odkrývaná horná polovica aj spodná karta (vrhnutý tieň).
Animačné hodnoty sa čítajú iba v draw/layer fáze, takže animácia neprekresľuje kompozíciu.

## Dôležité architektonické rozhodnutie (fáza 3)

Klasický **App Widget** beží cez `RemoteViews` (aj Jetpack Glance) a **nedokáže** spúšťať vlastné
Compose/Canvas animácie pri 60 FPS ani rozmazať tapetu za sebou. Plán:

- **Launcher modul / vlastná obrazovka** – tento Compose komponent beží 1:1 so všetkými animáciami.
- **App Widget** – `AppWidgetProvider` vyrenderuje rovnaký layout do bitmapy (statický snímok
  s aktuálnou minútou), preklopenie minúty sa simuluje krátkou sekvenciou snímok / `ViewFlipper`
  s animáciou; permanentná animácia oblakov je v app widgete obmedzená.

## Build

Požiadavky: Android Studio (Ladybug+) alebo Android SDK 35, JDK 17.

```bash
./gradlew :app:installDebug
```

```bash
./gradlew :app:testDebugUnitTest
```

Stack: AGP 8.7.3, Kotlin 2.1.0, Compose BOM 2024.12.01, minSdk 26.
