# Higher Mountains Mod

Mod do Minecraft Java 26.3 (Fabric), który ma dodać cztery nowe biomy górskie
(niskie, średnie, wysokie i najwyższe) tworzące rzadkie, rozległe pasma.
Poza tymi biomami świat ma pozostać taki jak w Vanilla.

**Stan projektu: Etap 2 z 7 (szkielet). Mod się ładuje i wczytuje konfigurację,
ale jeszcze nie zmienia generowania świata.**

## Wymagania

- Minecraft Java Edition 26.3
- Java 25 (potrzebna do uruchomienia gry)
- Fabric Loader 0.19.5 lub nowszy
- Fabric API (wersja dla 26.3)

## Jak pobrać gotowy plik JAR (bez instalowania niczego do budowania)

1. Wejdź na stronę repozytorium na GitHubie i kliknij zakładkę **Actions**.
2. Kliknij najnowszy przebieg o nazwie **Build** (zielony znaczek = się udało).
3. Na dole strony, w sekcji **Artifacts**, kliknij **highermountains-jar**.
4. Rozpakuj pobrany plik ZIP. W środku jest plik `highermountains-0.1.0.jar`.

Jeśli przy przebiegu jest czerwony krzyżyk, otwórz go, skopiuj tekst błędu
i wklej w rozmowie z Claude. Błąd zostanie naprawiony.

## Instalacja moda

1. Zainstaluj Fabric dla Minecrafta 26.3 (instalator ze strony fabricmc.net).
2. Otwórz folder gry: naciśnij `Win + R`, wpisz `%appdata%\.minecraft` i naciśnij Enter.
3. Wejdź do folderu `mods` (jeśli go nie ma, utwórz go).
4. Skopiuj tam plik `highermountains-0.1.0.jar` oraz plik Fabric API (pobrany z modrinth.com).
5. Uruchom Minecrafta profilem **Fabric**.

## Konfiguracja

Przy pierwszym uruchomieniu powstaje plik `config/highermountains.json` w folderze gry.
Znajdziesz tam częstość pasm, odległości, wysokości i granice roślinności.
Błędne wartości są automatycznie poprawiane na bezpieczne, więc nie powinny psuć świata.

## Dokumentacja

- [Analiza techniczna (Etap 1)](docs/ETAP1-ANALIZA.md)

## Budowanie na własnym komputerze (opcjonalnie)

Wymaga Javy 25. W folderze projektu uruchom `gradlew build` (Windows) lub `./gradlew build`.
Gotowy plik pojawi się w `build/libs`.

## Licencja

Na razie wszelkie prawa zastrzeżone. Licencję można dodać później.
