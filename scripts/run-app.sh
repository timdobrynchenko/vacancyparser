#!/usr/bin/env bash
# Сборка и запуск приложения для замеров:
#   ./scripts/run-app.sh               - после оптимизации
#   MODE=before ./scripts/run-app.sh   - до оптимизации
set -euo pipefail
cd "$(dirname "$0")/.."

MODE="${MODE:-after}"
case "$MODE" in
  before) OPTIMIZED=false; BATCH=1 ;;
  after)  OPTIMIZED=true; BATCH=50 ;;
  *) echo "MODE должен быть before или after, а не $MODE"; exit 1 ;;
esac

./mvnw -q -DskipTests package
mkdir -p logs
echo "Режим: $MODE (perf.optimized=$OPTIMIZED, batch_size=$BATCH), GC-лог: logs/gc-$MODE.log"

# ${@+"$@"} - остальные аргументы скрипта
exec java \
  -Xms512m -Xmx512m \
  -XX:+UseG1GC \
  -Xlog:gc*:file=logs/gc-$MODE.log:time,uptime,level,tags:filecount=5,filesize=20m \
  -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=logs \
  -jar target/vacancyparser-0.0.1-SNAPSHOT.jar \
  --spring.profiles.active=load \
  --perf.optimized=$OPTIMIZED \
  --spring.jpa.properties.hibernate.jdbc.batch_size=$BATCH \
  ${@+"$@"}
