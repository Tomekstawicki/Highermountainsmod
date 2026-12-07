# Korekty do oryginalnej specyfikacji

Ten plik ma pierwszeństwo przed oryginalnym promptem tam, gdzie się różnią.

## 2026-12-07: rozmiar pasm zmniejszony o połowę

| Parametr | Było | Jest |
|---|---|---|
| Maksymalna długość pasma | 5000 | 2500 |
| Typowa szerokość pasma | 2000 | 1000 |
| Maksymalna szerokość pasma | 3000 | 1500 |

Bez zmian: minimalny odstęp 6000 bloków między krawędziami pasm oraz wszystkie wysokości
(Y=300 / 500 / 700 / 900), granice roślinności i śniegu. Jeśli odstęp też ma być mniejszy,
trzeba to wyraźnie zaznaczyć.

Wartości można zmienić w `config/highermountains.json`.
