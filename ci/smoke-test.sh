#!/usr/bin/env bash
# Test dymny: uruchamia prawdziwy serwer Minecraft z modem, generuje swiat i wykonuje kilka sprawdzen.
# Wyniki trafiaja do logu; skrypt konczy sie bledem, jesli serwer sie nie uruchomi lub wystapi krytyczny blad.
set -u

RUN_DIR="run-server"
LOG="$RUN_DIR/smoke.log"
RCON_PORT=25575
RCON_PASS="smoketest"

mkdir -p "$RUN_DIR"
echo "eula=true" > "$RUN_DIR/eula.txt"
cat > "$RUN_DIR/server.properties" <<EOF
level-seed=1234567
online-mode=false
view-distance=4
simulation-distance=4
spawn-protection=0
enable-rcon=true
rcon.port=$RCON_PORT
rcon.password=$RCON_PASS
EOF

chmod +x ./gradlew
./gradlew runServer --stacktrace > "$LOG" 2>&1 &
SERVER_PID=$!

# Czekaj na start serwera (max ok. 8 minut: pierwsze uruchomienie pobiera Minecrafta)
STARTED=0
for i in $(seq 1 240); do
  if grep -q "Done (" "$LOG" 2>/dev/null; then STARTED=1; break; fi
  if ! kill -0 "$SERVER_PID" 2>/dev/null; then break; fi
  sleep 2
done

if [ "$STARTED" -ne 1 ]; then
  echo "BLAD: serwer nie uruchomil sie. Koniec logu:"
  tail -n 80 "$LOG"
  exit 1
fi
echo "Serwer uruchomiony."

run() { python3 ci/rcon.py "$RCON_PORT" "$RCON_PASS" "$@"; }

RESULT="$RUN_DIR/rcon-results.txt"
{
  run "forceload add 0 0"
  sleep 10
  run "execute in minecraft:overworld run setblock 0 1000 0 minecraft:stone"
  run "execute in minecraft:overworld run setblock 0 1100 0 minecraft:stone"
  for b in low_mountains medium_mountains high_mountains highest_mountains; do
    run "execute in minecraft:overworld run fillbiome 0 64 0 8 64 8 highermountains:$b"
  done
  run "execute in minecraft:overworld run locate biome minecraft:plains"
  run "execute in minecraft:overworld run highermountains locate highest"
  run "execute in minecraft:overworld run highermountains locate low"
} > "$RESULT" 2>&1

# Sprawdzenie szczytu najwyzszych gor: generujemy chunk na szczycie i mierzymy teren.
PEAK_LINE=$(grep -m1 "LOCATE type=highest_mountains" "$RESULT" || true)
if [ -n "$PEAK_LINE" ]; then
  PX=$(echo "$PEAK_LINE" | sed -E 's/.*peak=(-?[0-9]+),(-?[0-9]+).*/\1/')
  PZ=$(echo "$PEAK_LINE" | sed -E 's/.*peak=(-?[0-9]+),(-?[0-9]+).*/\2/')
  {
    run "forceload add $PX $PZ"
    sleep 15
    run "execute in minecraft:overworld run highermountains probe $PX $PZ"
    run "execute in minecraft:overworld run highermountains probe 0 0"
    run "stop"
  } >> "$RESULT" 2>&1
else
  run "stop" >> "$RESULT" 2>&1
fi

echo "=== Wyniki komend RCON ==="
cat "$RESULT"

wait "$SERVER_PID" 2>/dev/null

echo "=== Ostrzezenia i bledy z logu serwera ==="
grep -E "WARN|ERROR|Exception|Failed" "$LOG" | head -n 40 || true

# Kryteria zaliczenia
STATUS=0
if grep -qE "Exception in server tick loop|Failed to load|Encountered an unexpected exception|crash report" "$LOG"; then
  echo "BLAD: w logu wykryto krytyczny blad."
  STATUS=1
fi
if grep -q "Higher Mountains zaladowany" "$LOG"; then
  echo "OK: mod zglosil sie w logu serwera."
else
  echo "BLAD: w logu serwera nie ma wpisu o zaladowaniu moda."
  STATUS=1
fi
if ! grep -q "Changed the block at 0, 1000, 0" "$RESULT"; then
  echo "BLAD: nie udalo sie postawic bloku na Y=1000 (limit wysokosci nie dziala)."
  STATUS=1
fi
if grep -qiE "unknown biome|Unknown or incomplete" "$RESULT"; then
  echo "BLAD: ktorys z nowych biomow nie jest zarejestrowany."
  STATUS=1
fi
if grep -q "LOCATE type=highest_mountains" "$RESULT"; then
  echo "OK: znaleziono pasmo najwyzszych gor."
  PROBE_Y=$(grep -m1 "PROBE x=$PX " "$RESULT" | sed -E 's/.*surfaceY=(-?[0-9]+).*/\1/')
  echo "Wysokosc terenu na szczycie: ${PROBE_Y:-brak}"
  if [ -z "$PROBE_Y" ] || [ "$PROBE_Y" -lt 600 ]; then
    echo "OSTRZEZENIE: teren na szczycie nizszy niz oczekiwane ~650+ (do dostrojenia)."
  fi
  grep "PROBE x=$PX " "$RESULT" | grep -q "highest_mountains" || echo "OSTRZEZENIE: biom na szczycie nie jest highest_mountains."
else
  echo "BLAD: komenda locate nie znalazla pasma najwyzszych gor."
  STATUS=1
fi
exit $STATUS
