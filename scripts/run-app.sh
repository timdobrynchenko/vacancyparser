#!/usr/bin/env bash
# Сборка и запуск приложения для замеров: профиль load, GC-лог, фиксированная куча.
# Запуск из корня проекта: ./scripts/run-app.sh
set -euo pipefail
cd "$(dirname "$0")/.."

./mvnw -q -DskipTests package
mkdir -p logs

# -Xms/-Xmx 512m      - одинаковый размер кучи, чтобы замеры до и после были сравнимы
# -XX:+UseG1GC        - сборщик по умолчанию в Java 21, указываем явно для отчета
# -Xlog:gc*           - GC-лог в logs/gc.log (его потом смотрим в GCViewer или глазами)
# HeapDumpOnOutOfMemoryError - если память кончится, дамп кучи сам ляжет в logs/
exec java \
  -Xms512m -Xmx512m \
  -XX:+UseG1GC \
  -Xlog:gc*:file=logs/gc.log:time,uptime,level,tags:filecount=5,filesize=20m \
  -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=logs \
  -jar target/vacancyparser-0.0.1-SNAPSHOT.jar \
  --spring.profiles.active=load
