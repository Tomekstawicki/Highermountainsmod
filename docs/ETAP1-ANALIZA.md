# Etap 1 – analiza techniczna (stan na 2026-12-07)

## Co zostalo potwierdzone w sieci

| Element | Wynik | Zrodlo |
|---|---|---|
| Minecraft 26.3 ("Wilderness Bound") | Wydany 15 wrzesnia 2026 | wpis Fabric 2026/09/15 |
| Fabric Loader | 0.19.5 (najnowszy stabilny w dniu wpisu) | fabricmc.net/2026/09/15/263.html |
| Loom | 1.17 z Gradle 9.6.0 | ten sam wpis |
| Plugin Loom | `net.fabricmc.fabric-loom` (bez remapowania; wersje 26.1+ sa nieobfuskowane) | docs.fabricmc.net, wpis 26.1 |
| Java | minimum 25 (potwierdzone dla 26.1; dla 26.3 nie znalazlem odrebnej informacji) | docs.fabricmc.net |
| Mapowania | Mojang (Yarn nieoficjalnie wspierany) | wpis Fabric 26.1 |

## Czego NIE udalo sie potwierdzic

- Dokladnej wersji Fabric API dla finalnego 26.3. Znalazlem tylko wersje oznaczone jako beta
  (np. 0.157.2+26.3 dla snapshot-9). Wersje do wpisania w `gradle.properties` trzeba potwierdzic
  na stronie Fabric (generator szablonu) albo przy pierwszej kompilacji.
- Limitow pol dimension type (min_y, height, logical_height) dla 26.3 z dokumentacji.
  Wiadomo, ze mod/datapack "Higher Heights" deklaruje limit budowania 4064 w Overworld i dziala
  do 26.3, wiec podniesienie do ok. 1024-1280 jest realne.

## Wazne zmiany w 26.3 dotyczace worldgenu

- `configured_feature` -> `feature`, `configured_carver` -> `carver`.
- Funkcje gestosci licza w pojedynczej precyzji (moze lekko zmienic wyniki generowania!).
- Format datapacka 121.0 (duze zmiany, stare poradniki nie dzialaja).
- Zmiany w surface rules i spawn settings biomow.

## Ocena wykonalnosci wymagan

- Cztery nowe biomy (dane JSON + rejestracja): wykonalne.
- Podniesienie limitu wysokosci: wykonalne, ale najwiekszy problem to warunek "reszta swiata
  identyczna z Vanilla". Zmiana dimension type i noise settings dotyczy calego Overworldu.
  Trzeba udowodnic (testem porownawczym na tym samym seedzie), ze poza gorami teren sie nie zmienil.
  Uwaga: zmiana precyzji funkcji gestosci w 26.3 jest po stronie Mojang i nie zalezy od moda.
- Makroskalowe pasma (min. 6000 blokow miedzy krawedziami): wykonalne przez wlasna funkcje
  gestosci / wlasne zrodlo biomow oparte na seedzie (siatka komorek + przesuniecie + zaburzenie granic).
- Istniejace swiaty: zmiana wysokosci wymiaru w zapisanym swiecie jest ryzykowna.
  Rekomendacja: pierwsza wersja testowana na NOWYM swiecie.

## Proponowana architektura

- `config/` – wczytywanie i walidacja konfiguracji (bezpieczne wartosci domyslne).
- `worldgen/range/` – deterministyczne rozmieszczanie pasm (komorki makro, minimalny odstep).
- `worldgen/density/` – wlasne funkcje gestosci (maska gor, podnoza, grzbiety, szczyty).
- `worldgen/biome/` – definicje czterech biomow.
- `data/` – JSON: biomy, noise settings, dimension type, features.
- Mixiny tylko jesli dane/API nie wystarcza (np. limit plynow, struktury, jaskinie).

## Kolejnosc prac

1. Szkielet projektu Gradle + fabric.mod.json (Etap 2).
2. Wysokosc swiata + 4 biomy (Etap 3), z testem "Vanilla poza gorami".
3. Pasma (Etap 4), potem szczegoly (Etap 5), optymalizacja (Etap 6), dostawa (Etap 7).

## Ograniczenia srodowiska

Srodowisko pracy Claude nie ma sieci dla Gradle, wiec kompilacja i uruchomienie gry musza
isc przez GitHub Actions lub Twoj komputer. Nic nie zostalo jeszcze skompilowane ani uruchomione.
