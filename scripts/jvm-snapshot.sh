#!/usr/bin/env bash
# Снимок памяти и потоков работающего приложения. Запускать во время нагрузки JMeter.
# Результат в docs/gc/<before|after>/:
#   jstat.txt           - заполнение кучи и число сборок GC, раз в секунду
#   class-histogram.txt - какие классы занимают больше всего памяти
#   threaddump.txt      - чем заняты потоки
set -euo pipefail
cd "$(dirname "$0")/.."

PID="$(jcmd | awk '/vacancyparser-0.0.1-SNAPSHOT.jar/ {print $1; exit}')"
if [[ -z "$PID" ]]; then
  echo "Приложение не запущено - сначала ./scripts/run-app.sh"
  exit 1
fi
INFO="$(curl -s http://localhost:8080/actuator/info || true)"
MODE=after
if [[ "$INFO" == *'"optimized":"false"'* ]]; then
  MODE=before
fi
OUT="docs/gc/$MODE"
mkdir -p "$OUT"
echo "PID $PID, режим $MODE. 30 секунд снимаю jstat..."

jstat -gcutil "$PID" 1000 30 > "$OUT/jstat.txt"
# -all - не запускать перед снимком полную сборку мусора
jcmd "$PID" GC.class_histogram -all | head -33 > "$OUT/class-histogram.txt"
jcmd "$PID" Thread.print > "$OUT/threaddump.txt"

echo "Готово: $OUT/jstat.txt, $OUT/class-histogram.txt, $OUT/threaddump.txt"
head -3 "$OUT/jstat.txt"
tail -1 "$OUT/jstat.txt"
