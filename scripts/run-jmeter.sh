#!/usr/bin/env bash
# Нагрузочный тест JMeter: 50 пользователей, 3 минуты.
# Приложение уже должно работать в другом окне терминала (./scripts/run-app.sh).
# Другая нагрузка: USERS=100 DURATION=300 ./scripts/run-jmeter.sh
# Результат: jmeter/results/<дата>_<before|after>/report/index.html
set -euo pipefail
cd "$(dirname "$0")/.."

USERS="${USERS:-50}"
RAMPUP="${RAMPUP:-30}"
DURATION="${DURATION:-180}"

# режим спрашиваем у приложения
INFO="$(curl -s http://localhost:8080/actuator/info || true)"
if [[ "$INFO" == *'"optimized":"false"'* ]]; then
  MODE=before
elif [[ "$INFO" == *'"optimized":"true"'* ]]; then
  MODE=after
else
  echo "Приложение не отвечает на http://localhost:8080 - сначала запусти ./scripts/run-app.sh в другом окне"
  exit 1
fi
OUT="jmeter/results/$(date +%Y-%m-%d_%H-%M)_$MODE"
mkdir -p "$OUT"
echo "Режим приложения: $MODE, результаты: $OUT"

jmeter -n -t jmeter/vacancyparser-load.jmx \
  -Jusers="$USERS" -Jrampup="$RAMPUP" -Jduration="$DURATION" \
  -l "$OUT/results.jtl" -j "$OUT/jmeter.log" \
  -e -o "$OUT/report"

echo
echo "Готово. Отчет: $OUT/report/index.html"
