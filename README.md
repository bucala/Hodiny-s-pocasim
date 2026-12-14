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
| 1 | Štruktúra projektu, modely, Open-Meteo klient | ✅ modely + klient · ⏳ cache (DataStore/Room), `WorkManager`, poloha |
| 2 | Flip karta s pántmi, štrbinou, 3D flip; sklenený layout s hero ikonou | ✅ |
| 3 | Compact 4×2 / Standard 4×3 / Max Area 4×4 | ✅ v Compose · ⏳ napojenie na App Widget |
| 4 | Fullscreen overlay pri odomknutí (`ACTION_USER_PRESENT`) | ⏳ |
| 5 | Nastavenia (téma, overlay, manuálna poloha), pauza animácií pri zhasnutom displeji | ⏳ (`rememberAnimationClock(running)` je pripravený) |

## Štruktúra

```
app/src/main/java/sk/bucala/flipweather/
├── MainActivity.kt                 # demo obrazovka: tapeta + prepínače layoutu/témy/počasia
├── data/
│   ├── SampleWeather.kt            # ukážkové dáta (bez siete)
│   ├── model/Weather.kt            # WeatherCondition (+ mapovanie WMO kódov), CurrentWeather, DailyForecast, WeatherSnapshot
│   └── remote/OpenMeteoClient.kt   # aktuálne počasie + 3 dni, bez API kľúča
└── ui/
    ├── theme/WidgetTheme.kt        # palety Light / Dark / Glass (karty, pánty, sklo, texty)
    ├── flipclock/
    │   ├── FlipCard.kt             # jadro: split-flap karta (štrbina, pánty, 3D flip s doklepnutím)
    │   └── FlipClock.kt            # HH + MM, 12/24 h s AM/PM štítkom, demo režim MM:SS
    ├── weather/
    │   ├── AnimationClock.kt       # plynulé, zastaviteľné animačné hodiny
    │   ├── WeatherArt.kt           # procedurálne slnko, mesiac, oblaky, dážď, sneh, blesk, hmla
    │   └── WeatherHeroIcon.kt
    └── widget/
        ├── ClockWeatherWidget.kt   # vrstvený layout (karty → hero ikona → texty) + responzívne varianty
        ├── ForecastDock.kt         # sklenený dock s 3 stĺpcami
        ├── GlassPanel.kt           # glassmorphism doska
        ├── TextStyles.kt           # texty s drop shadow, auto-zmenšovanie
        └── WidgetLayout.kt         # COMPACT / STANDARD / MAX_AREA
```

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

Stack: AGP 8.7.3, Kotlin 2.1.0, Compose BOM 2024.12.01, minSdk 26.
