# Changelog – MY Clock & Weather

Všetky významné zmeny projektu. Formát vychádza z [Keep a Changelog](https://keepachangelog.com/sk/1.1.0/),
verzie z [Semantic Versioning](https://semver.org/lang/cs/).
`versionCode` = major·10000 + minor·100 + patch.

## [1.7.0] – 2026-12-22

### Opravené
- **Čas po odomknutí** (jednoduchý štýl) meškal. Doteraz sa hneď obnovil iba so zapnutou
  animáciou pri odomknutí, inak widget čakal na odložený minútový budík. Teraz sa správny čas
  pošle už pri rozsvietení displeja. Zaručuje to malá služba – nastavenie *Okamžitý čas po
  rozsvietení* (Správanie → Widget na ploche), predvolene zapnuté. Služba beží, iba kým je na
  ploche widget s jednoduchým štýlom, nič nepočíta ani nesťahuje a má tichú notifikáciu.
- Minútový budík ide v prednostnom rade, ďalší sa plánuje vopred (chyba reťaz nepretrhne) a čas
  sa odošle ešte pred kontrolou tapety.
- Widget sa už neprekresľuje celý po každom štarte procesu, po štarte launchera bez zmeny
  veľkosti ani dvakrát po stiahnutí počasia – iba keď sa zmení niečo, čo zobrazuje.
- Celé prekreslenie a minútová zmena času sa už nemôžu predbehnúť (starší čas neprepíše novší).
- Posuvníky počas ťahania neskáču späť a nezaokrúhľujú vždy nadol; výber farby si pamätá odtieň
  aj po stiahnutí jasu na nulu.

### Zmenené
- **Aplikácia v Material 3:** svetlá alebo tmavá podľa systému, farby z tapety (Android 12+),
  segmentové tlačidlá, karty a prepínače na celý riadok.
- **Štyri skupiny nastavení** namiesto jedného dlhého zoznamu: *Hodiny*, *Farby*, *Počasie*,
  *Správanie*. Náhľad je stále viditeľný a veľkosť náhľadu sa prepína priamo pod ním. Na tablete
  a TV je lišta vľavo, náhľad v strede a voľby vpravo.
- **Výber fontu** ukazuje číslice priamo v danom fonte.
- Rovnaký vzhľad má aj obrazovka pri pridaní widgetu.

## [1.6.0] – 2026-12-20

### Pridané
- **Farby podľa tapety** (Nastavenia → *Farby podľa tapety*, predvolene zapnuté): widget zistí,
  čo je na tapete presne za ním, a ako hodiny zamykacej obrazovky prepne čas, deň, dátum,
  počasie a predpoveď na tmavé so svetlou žiarou (svetlá tapeta) alebo svetlé s tieňom (tmavá).
  Hodiny a minúty si nechajú odtieň a iba sa stmavia / zosvetlia na kontrast aspoň 3 : 1.
  Hodiny a doplnky sa rozhodujú každé podľa svojej časti tapety; v preklápacom štýle texty na
  doske podľa dosky zloženej s tapetou pod ňou.
- **Poloha widgetu na ploche:** ťuk na widget (mimo počasia) prezradí jeho obdĺžnik na obrazovke;
  pamätá sa pre každú orientáciu zvlášť. Po otočení tabletu sa widget prekreslí podľa časti
  tapety, ktorá je za ním teraz; kým v novej orientácii neťukneš, poloha sa odvodí z druhej.
- **Skutočná tapeta v náhľade:** za náhľadom widgetu v nastaveniach (aj pri pridávaní widgetu)
  je výrez tapety, ktorý je za ním na ploche.
- Povolenie na obrázok tapety (Android 8.1 – 12 *Fotky a médiá*, 13+ *Prístup ku všetkým
  súborom*) je dobrovoľné – bez neho sa farby riadia celkovým tónom tapety, ktorý systém
  zverejňuje bez povolenia. Zmenšená kópia tapety (640 px) ostáva v súkromnom priečinku aplikácie.

### Zlepšené
- **Material You** na svetlej tapete používa tmavšie odtiene tej istej farby.
- Widget sa prekreslí do 2 s po zmene tapety a pri otočení displeja.

## [1.5.0] – 2026-12-20

### Pridané
- **Frekvencia animácií** (Nastavenia → Widget na ploche): *Auto* alebo pevne 30 / 60 / 90 /
  120 Hz – v ponuke sú iba frekvencie, ktoré displej podporuje (TV 60 Hz, tablet 90 Hz,
  telefón 120 Hz). *Auto* nechá frekvenciu na systéme, trvalé animácie (ikony počasia v aplikácii
  a v okne s počasím) kreslí najviac 60 snímok/s, animácia pri odomknutí a jej ukážka idú plnou
  frekvenciou displeja. Pevná hodnota platí pre všetky animácie a okná si ju vyžiadajú aj od
  systému. Snímky sa iba vynechávajú (vždy na vsync), takže pohyb ostáva rovnomerný.
- **Väčší widget:** dá sa roztiahnuť o 2 riadky aj stĺpce viac (`maxResizeWidth/Height`,
  napr. 4×6, tablet 6×6). Vo vysokom widgete sa počasie, predpoveď a údaje zväčšia do voľného
  miesta (až 1,6×), menšie hodiny ich nezväčšia. Na tablete na šírku sa zmestia aj údaje.

### Zlepšené (audit výkonu)
- Zmena nastavení, ktoré widget nepoužíva (okno s počasím, interval, animácia pri odomknutí,
  frekvencia), už widget na ploche ani náhľad neprekreslí – na HyperOS by sa zbytočne vytvoril
  nanovo.
- Snímky animovanej ikony počasia sa pamätajú (posledné 2 veľkosti) – celé prekreslenie widgetu
  a minútová obnova náhľadu ich nekreslia znova (36 kreslení scény). Pri nedostatku pamäte sa
  uvoľnia.
- Animácia pri odomknutí sa plánuje cez `Choreographer` s vynechávaním snímok; pri nízkej
  frekvencii medzi snímkami spí.

## [1.4.4] – 2026-12-19

### Opravené
- **Spodok hodín bol orezaný:** obrázok času má okraje pre tieň a oblé spodky číslic, ktoré sú
  zápornými okrajmi vtiahnuté do rámca – rodičovské layouty ich však orezávali na účiari
  (aj v náhľade). Jednoduchý dizajn má teraz orezávanie vypnuté (`clipChildren="false"`).

### Zlepšené
- **Väčšie počasie na tablete:**
  - Na šírku (doplnky vedľa hodín) sa počasie a predpoveď zväčšia, kým nevyplnia stĺpec
    na výšku aj na šírku (až 2,4×). Popis je v dvoch riadkoch (stav / miesto), ikona
    predpovede je nad textom.
  - Na výšku (doplnky pod hodinami) je počasie o 30 % väčšie; hodiny sa podľa potreby zmenšia.

## [1.4.3] – 2026-12-19

### Opravené
- **Ikona počasia v slučke mizla (~2 s z každých 6 s):** snímky animácie boli vnorené RemoteViews
  a launcher HyperOS ich bitmapy pri každej čiastočnej aktualizácii (každú minútu čas) strácal.
  Snímky sú teraz pevné ImageView priamo v rozložení – pri prepoužití sa iba vymenia bitmapy,
  nič sa neskladá nanovo.

### Zlepšené (audit widgetu)
- Skrytá animácia ikony sa už neprepína každú sekundu (launcher zbytočne prepočítaval rozloženie).
- Po reštarte procesu (na HyperOS časté) sa čas obnoví čiastočne – widget sa nevytvára nanovo
  a nebliká.
- Snímky GIF-u (niekoľko MB) sa po prehraní uvoľnia z pamäte.
- Pri menšom pamäťovom limite sa rovnaká bitmapa ikony použije pre viac snímok (prenesie sa raz).
- Opravené zastarané komentáre v kóde (čas jednoduchého dizajnu je bitmapa, nie TextClock).

## [1.4.2] – 2026-12-19

### Opravené
- **GIF po každom odomknutí:** budík hodinového prekvapenia systém pri zhasnutom displeji
  odloží a doručí až po rozsvietení – zmeškané prehranie sa teraz vynechá a naplánuje sa ďalšie.
- **„Aplikácia nereaguje":** pri prehrávaní GIF-u sa broadcast držal celých ~16 s; s otvoreným
  oknom aplikácie (napr. detail počasia) to systém po 10 s ohlásil ako nereagovanie. Drží sa
  najviac 8 s, snímky bežia ďalej.

## [1.4.1] – 2026-12-18

### Opravené
- **Poskakovanie widgetu počas GIF-u (napr. po odomknutí):** launcher HyperOS pri každej snímke
  GIF-u znova použil celý widget vrátane 36 snímok animovanej ikony počasia – hodiny a dátum
  preto skákali hore-dole. Počas GIF-u je ikona statická (widget sa pred ním prekreslí bez
  nového vytvárania) a animácia ikony sa vráti až po skončení.
- **Starý čas po odomknutí:** pred GIF-om sa vykreslí aktuálny čas a pri zapnutej animácii po
  odomknutí sa čas obnoví hneď pri odomknutí (minútový budík systém po prebudení oneskoril).

## [1.4.0] – 2026-12-18

### Zmenené
- **Prehľadnejšie nastavenia:** dlhé vysvetlivky nahradila ikona „i“, ktorá ukáže vysvetlenie
  v okne. Doplnkové funkcie (GIF animácia, animácia po odomknutí) majú v hlavičke prepínač
  a po vypnutí sa ich voľby zbalia.
- **Náhľad je vždy skutočný widget** so skutočným počasím a animáciami (keď prší, prší).
  Voľba „Skutočný widget / Animovaný návrh“, ukážkové počasie a ukážka sekúnd sú preč.
- **Bez výberu upravovaného widgetu:** nastavenia upravujú widget, ktorý máš na ploche.
- **Animácia po odomknutí – nová grafika:** oblaky majú tieňované, vrstvené kopy, ktoré pomaly
  plávajú; hmla sú pomalé pásy oparu s orosenými okrajmi; dážď a búrka majú oblačný strop
  a kvapky na skle. Blesk rozsvieti oblaky namiesto bieleho záblesku celej obrazovky.
  Slnko má kotúč s korónou, mäkké lúče a zlatisto presvetlené oblaky; jasná noc tmavú oblohu,
  trblietavé hviezdy, mesiac s halo a padajúcu hviezdu.

## [1.3.2] – 2026-12-18

### Opravené
- **Začiatok GIF-u na ploche:** vrstva sa pripraví čiastočnou aktualizáciou (widget sa nevytvára
  nanovo) a snímky sa dekódujú vopred. Prvé sekundy už nepreblikávajú ani netrhajú.
- **Koniec GIF-u:** animácia sa vždy dohrá vrátane miznutia a vrstva sa hneď skryje. Už nezostane
  stáť na jednej snímke, kým ju po pár sekundách neodstráni koncové prekreslenie.
- **Animovaná ikona počasia:** 36 snímok namiesto 18 (6 za sekundu), pohyb je plynulejší, bez skokov.

## [1.3.1] – 2026-12-18

### Opravené
- **GIF na ploche (easter egg aj hodinové prekvapenie):** v jednoduchom štýle snímky posiela do
  widgetu priamo aplikácia, rovnakou cestou ako každú minútu čas. Prehranie už nezávisí od toho,
  či launcher (napr. HyperOS) rozbehne ViewFlipper. V nastaveniach diagnostika ukáže, koľko
  snímok sa na plochu poslalo.
- **Blikanie animovanej ikony počasia:** snímky sa už neprelínajú. Dve prekryté polopriehľadné
  snímky (mraky, dážď) na chvíľu zhustli a potom skočili späť.
- **Preblikávanie náhľadu v nastaveniach:** pri prekreslení sa widget aktualizuje na mieste,
  prípadne sa nový vloží skôr, než zmizne starý, takže už nezostane prázdny rám.

## [1.3.0] – 2026-12-17

### Pridané
- **Vzhľad okna s počasím:** farba pozadia a textu, krytie pozadia, rozmazanie plochy za oknom
  (Android 12+) a predvoľby Čierne, Sklo, Grafit, Nočná modrá, Svetlé; tlačidlo *Vyskúšať okno*.

## [1.2.0] – 2026-12-17

### Pridané
- **Obloha podľa počasia a dennej doby** pre štýl Sklo a nový panel v jednoduchom štýle.
- **Material You:** farby hodín a minút z tapety (Android 12+).
- **Nočný režim:** stlmený alebo červený widget od západu do východu slnka.
- **Sady ikon:** súčasná, plochá, čiarová a retro lesklá (vo widgete aj v okne s počasím);
  posuvníky **zaoblenie** a **priehľadnosť** dosky.
- **Presný náhľad** v nastaveniach – skutočný widget z plochy, prekreslený pri každej zmene.
- **Konfigurácia pri pridaní widgetu** a vlastné nastavenie vzhľadu pre každý widget.
- **Export a import nastavení** do súboru JSON.
- **Dlaždica v rýchlych nastaveniach** na okamžitú aktualizáciu počasia.
- **Radar zrážok** (RainViewer) ako animovaná mapa v okne s počasím.
- **Šetrič obrazovky** s hodinami a počasím (náhrada Always-On); widget označený aj pre
  zamknutú obrazovku (Xiaomi HyperOS to nepodporuje).
- **Wear OS dlaždica** (samostatné APK) s farbami hodín z widgetu a počasím z telefónu.

## [1.1.0] – 2026-12-15

### Pridané
- **Okno s kompletným počasím:** ťuk na počasie alebo predpoveď vo widgete už neotvára
  nastavenia, ale vyskakovacie okno na 75 % výšky displeja so záložkami *Dnes / Zajtra / 7 dní*.
  Veľká teplota s animovanou ikonou, pocitová teplota, deň/noc, graf teplôt po hodinách
  s pravdepodobnosťou zrážok a dlaždice s vetrom (aj smer a nárazy), vlhkosťou, tlakom,
  UV indexom, zrážkami a východom/západom slnka. Okno je čierno-biele (čierne pozadie,
  biely text). Ťuk mimo okna alebo na × ho zavrie.
- **Hodinové prekvapenie (GIF):** vo voľnom mieste widgetu (predvolene vpravo dole) sa objaví
  animácia z vlastného GIF-u. Za 2 s sa vynorí z priehľadnej, odohrá 6 cyklov a za 2 s zmizne.
  Hrá sa iba pri svietiacom displeji (nebudiaci budík). Vlastná sekcia nastavení: zapnutie /
  úplné vypnutie, poloha (vpravo dole, dole v strede, vľavo dole, vpravo hore), veľkosť,
  dĺžka objavenia a zmiznutia, počet cyklov, interval (30 min – 3 h) a „Prehrať teraz".
  Pri zmene polohy alebo veľkosti (aj pri „Prehrať teraz") sa animácia ukáže v náhľade widgetu.
- **Easter egg:** rýchle ťuknutia na widget (mimo počasia) prehrajú GIF hneď. Počet ťuknutí
  sa nastavuje (2 – 6, predvolene 3), medzera medzi nimi najviac 1 s. Ťuky sa počítajú cez
  broadcast, nič neprekrýva plochu, takže funguje aj rýchle klikanie. Dá sa vypnúť.
  Widget sa pri každom plnom prekreslení striedavo kreslí do jednej z dvoch identických kópií
  rozloženia, takže ho launcher vždy vytvorí nanovo a animácie (GIF aj ikona počasia) sa
  spoľahlivo rozbehnú – pri prepoužití pohľadov sa na niektorých launcheroch (Xiaomi/HyperOS)
  GIF ukázal až v režime úprav plochy. V nastaveniach je diagnostika: posledný ťuk na widget
  (séria x/y) a výsledok posledného spustenia GIF-u.
  GIF sa importuje skriptom `tools/import_fun_gif.py` (odstráni biele pozadie spojené
  s okrajom, oreže, zmenší a prevzorkuje snímky).
- **Ikona aplikácie:** aplikácia doteraz nemala vlastnú ikonu. Nová adaptívna ikona v štýle
  jednoduchých hodín (úzke tučné číslice Anton, hodiny biele, minúty broskyňové, tmavé teplé
  pozadie), s jednofarebnou vrstvou pre tematické ikony Androidu 13+ a 512 px verziou pre obchody.
  Generuje ju `tools/generate_app_icon.py`.

### Zmenené
- Widget má iba dve akcie: ťuk na počasie otvorí okno s počasím, ťuk kdekoľvek inde slúži
  na easter egg. **Neotvára už budíky** (na niektorých systémoch to padalo) ani aplikáciu –
  tá sa otvára ikonou aplikácie.
- Predpoveď sa sťahuje podrobnejšie (Open-Meteo: 48 h po hodinách, 7 dní, UV, zrážky,
  východ/západ slnka, tlak, smer a nárazy vetra; OpenWeatherMap: 3-hodinové kroky a 5 dní).
  Staršia cache bez týchto údajov sa načíta naďalej – okno zobrazí, čo má, a doplní sa
  po najbližšej aktualizácii.

## [1.0.1] – 2026-12-15

### Opravené
- **Widget na ploche v jednoduchom štýle** používal namiesto zvoleného fontu systémové písmo
  (launcher font pribalený v aplikácii nenačíta). Čas sa preto roztiahol cez celú šírku,
  deň a dátum vypadli za okraj a ikona počasia nesedela s rozložením z náhľadu.
  Čas, deň, dátum a teplota sa teraz kreslia do obrázka zvoleným fontom presne podľa náhľadu.
- Obrázky widgetu majú presný rozmer v pixeloch, nezávisle od hustoty, ktorú používa launcher.

### Zmenené
- Na widgete na ploche funguje aj **vlastný súbor fontu** (predtým náhrada Antonom).
- Čas jednoduchého štýlu obnovuje raz za minútu nebudiaci presný budík (v spánku nič nebeží);
  aplikácia žiada povolenie presných budíkov (`USE_EXACT_ALARM` / `SCHEDULE_EXACT_ALARM`).

## [1.0.0] – 2026-12-15

Prvé verejné vydanie pod názvom **MY Clock & Weather**.

### Pridané
- Proces na zostavenie APK: GitHub Actions zostaví a otestuje aplikáciu pri každom pushi
  a pri značke `v*` vytvorí GitHub Release s podpísaným APK a poznámkami z tohto súboru.
- Skript `tools/build_apk.sh` na lokálne zostavenie (debug aj release).
- Podpis vydania cez premenné prostredia / GitHub Secrets; bez nich sa APK podpíše debug kľúčom.
- Interaktívne README (obsah, rozbaľovacie sekcie, diagram architektúry, návod na inštaláciu).
- Changelogy pre obchody (`fastlane/metadata/android/*/changelogs/`).
- Verzia aplikácie v spodnej časti nastavení.

### Zmenené
- Názov aplikácie aj widgetu: **MY Clock & Weather** (predtým „Hodiny s počasím“ / „Hodiny a počasie“).
- Release build zmenšuje aj nepoužité zdroje (`shrinkResources`).
- Názov súboru APK: `MY-Clock-Weather-<verzia>-<typ>.apk`.

### Opravené
- Ak launcher odmietne widget s animovanými snímkami (limit pamäte), vykreslí sa statický widget
  namiesto prázdneho.

## [0.5.0] – 2026-12-15

### Pridané
- **Obsah widgetu:** Počasie, Predpoveď a Detaily – *Auto / Zobraziť / Skryť* v každej veľkosti
  a v oboch štýloch, aj na ploche.
- **Iba hodiny:** hodiny vyplnia celý widget; posuvník **Veľkosť hodín** (40–100 %).
- Rozloženie času **Pod sebou** (hodiny nad minútami).
- **Režim telefón / tablet** (Auto podľa displeja ≥ 600 dp): väčšie písmo, na širokom widgete
  hodiny vľavo a doplnky vpravo; preklápací štýl s dockom predpovede vedľa skla.
- Náhľad v skutočnom pomere bunky widgetu, na širokom displeji delená obrazovka.
- Fonty hodín **Oswald, Teko, Barlow Condensed, Saira Extra Condensed, Orbitron** (SIL OFL).
- **Animácie na ploche:** slučka 18 snímok ikony počasia (bez švu) a blikajúca dvojbodka;
  launcher ich zastaví, keď plocha nie je na displeji.
- Animácia pri odomknutí: **prvé ťuknutie ju do 0,4 s plynulo skryje**, dotyk prejde ďalej.
- Testy obsahu widgetu, rozložení, animácií a obnovy pri zhasnutom displeji (46 testov).

### Zmenené
- Náhľad v aplikácii a widget na ploche počítajú rozmery jedným kódom (`HomeWidgetSpecs`).
- Min / max v predpovedi vo formáte „x° / y°“.

### Výkon a batéria
- Animácie a tikanie času v aplikácii bežia iba pri viditeľnom okne.
- Pri zhasnutom displeji worker nesťahuje počasie, kým nie je staršie ako 90 min;
  po odomknutí sa zastarané dáta (> 20 min) obnovia hneď.

## [0.4.0] – 2026-12-15

### Pridané
- **Widget na ploche** (App Widget, RemoteViews): Compact 4×2 / Standard 4×3 / Max 4×4 podľa výšky,
  presné rozloženie pre každú veľkosť (Android 12+), čas cez systémový `TextClock`.
- Každý font má vlastný layout (`tools/generate_widget_layouts.py`).
- **Fullscreen animácia počasia pri odomknutí** (3,4 s): slnko, mesiac, oblaky, hmla, mrholenie,
  dážď s kvapkami na skle, búrka, sneženie; okno priehľadné pre dotyky.
- Služba v popredí s tichou notifikáciou, štart po reštarte, tipy pre Xiaomi / HyperOS.

## [0.3.0] – 2026-12-15

### Pridané
- Konfiguračná obrazovka so živým náhľadom; všetky zmeny sa hneď ukladajú.
- **Jednoduchý štýl** bez skla a kariet, font v štýle zamykacej obrazovky, tieň pre čitateľnosť.
- Fonty Anton, Bebas Neue, League Gothic, Big Shoulders, systémový úzky a vlastný súbor .ttf/.otf.
- Šírka písma 45–100 %, samostatná farba hodín a minút, voliteľná dvojbodka.
- Rozloženie času: na stred · vľavo · vľavo + deň a dátum.

## [0.2.0] – 2026-12-14

### Pridané
- Dátová vrstva: Open-Meteo (bez kľúča) s fallbackom na OpenWeatherMap.
- Cache v DataStore – widget funguje aj offline.
- WorkManager obnova každých 15–30 min iba so sieťou, s opakovaním.
- Poloha na úrovni mesta (bez polohy na pozadí), vyhľadávanie miest, nedávne mestá.

## [0.1.0] – 2026-12-14

### Pridané
- Jadro widgetu: preklápacie karty s bočnými pántmi, štrbinou a 3D preklopením s doklepnutím.
- Sklenený layout s hero ikonou počasia prekrývajúcou spodnú tretinu kariet.
- Procedurálna animovaná grafika počasia, 3-dňová predpoveď v docku.
- Témy Svetlá / Tmavá / Sklo, rozloženia Compact / Standard / Max.

[1.3.0]: https://github.com/bucala/Hodiny-s-pocasim/releases/tag/v1.3.0
[1.2.0]: https://github.com/bucala/Hodiny-s-pocasim/releases/tag/v1.2.0
[1.1.0]: https://github.com/bucala/Hodiny-s-pocasim/releases/tag/v1.1.0
[1.0.1]: https://github.com/bucala/Hodiny-s-pocasim/releases/tag/v1.0.1
[1.0.0]: https://github.com/bucala/Hodiny-s-pocasim/releases/tag/v1.0.0
[0.5.0]: https://github.com/bucala/Hodiny-s-pocasim/commit/c511c60
[0.4.0]: https://github.com/bucala/Hodiny-s-pocasim/commit/e374584
[0.3.0]: https://github.com/bucala/Hodiny-s-pocasim/commit/eca8177
[0.2.0]: https://github.com/bucala/Hodiny-s-pocasim/commit/c5b9018
[0.1.0]: https://github.com/bucala/Hodiny-s-pocasim/commit/d228cae
