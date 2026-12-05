#!/usr/bin/env bash
# Нагрузочный тест без интерфейса JMeter: 50 пользователей, плавный старт 30 секунд, 3 минуты.
# Сначала запустить приложение (./scripts/run-app.sh) в другом окне терминала.
# Запуск из корня проекта: ./scripts/run-jmeter.sh   (можно поменять: USERS=100 DURATION=300 ./scripts/run-jmeter.sh)
# Результат: jmeter/results/<время>/report/index.html - HTML-отчет, таблица Statistics = Summary Report
set -euo pipefail
cd "$(dirname "$0")/.."

USERS="${USERS:-50}"
RAMPUP="${RAMPUP:-30}"
DURATION="${DURATION:-180}"
OUT="jmeter/results/$(date +%Y-%m-%d_%H-%M)"
mkdir -p "$OUT"

jmeter -n -t jmeter/vacancyparser-load.jmx \
  -Jusers="$USERS" -Jrampup="$RAMPUP" -Jduration="$DURATION" \
  -l "$OUT/results.jtl" -j "$OUT/jmeter.log" \
  -e -o "$OUT/report"

echo
echo "Готово. Отчет: $OUT/report/index.html"
