#!/usr/bin/env bash
# Бенчмарки JMH, около 5 минут.
#   ./scripts/run-jmh.sh                       - все
#   ./scripts/run-jmh.sh CounterMapBenchmark   - только один
# Результат: jmh/results/<дата>/jmh.txt и jmh.json
set -euo pipefail
cd "$(dirname "$0")/.."

FILTER="${1:-ru.netology.vacancyparser.bench}"
OUT="jmh/results/$(date +%Y-%m-%d_%H-%M)"
mkdir -p "$OUT"

./mvnw -q -DskipTests test-compile
./mvnw -q dependency:build-classpath -Dmdep.outputFile=target/jmh-classpath.txt -Dmdep.includeScope=test
CP="target/test-classes:target/classes:$(cat target/jmh-classpath.txt)"

# -prof gc - сколько памяти ушло на одну операцию
java -cp "$CP" org.openjdk.jmh.Main "$FILTER" \
  -prof gc \
  -rf json -rff "$OUT/jmh.json" \
  2>&1 | tee "$OUT/jmh-full.log"

# в jmh.txt оставляем только итоговую таблицу
awk '/^Benchmark /{p=1} p' "$OUT/jmh-full.log" > "$OUT/jmh.txt"
echo
echo "Готово: $OUT/jmh.txt и $OUT/jmh.json"
