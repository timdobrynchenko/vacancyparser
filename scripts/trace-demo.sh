#!/usr/bin/env bash
# Делает несколько запросов и печатает ссылки на их трейсы в Jaeger.
# ?trace=1 - записать этот запрос обязательно
set -euo pipefail
cd "$(dirname "$0")/.."

BASE="http://localhost:8080"
CITY="%D0%9C%D0%BE%D1%81%D0%BA%D0%B2%D0%B0" # Москва

call() {
  local title="$1"; shift
  local trace_id
  trace_id="$(curl -s -o /dev/null -D - "$@" | awk 'tolower($1) == "x-trace-id:" {print $2}' | tr -d '\r')"
  if [[ -z "$trace_id" ]]; then
    echo "$title: нет X-Trace-Id - приложение запущено? Jaeger в docker compose работает?"
  else
    echo "$title -> http://localhost:16686/trace/$trace_id"
  fi
}

call "1. Поиск и сбор 10 вакансий (пул потоков, этапы load/parse/save)" \
  -X POST "$BASE/api/vacancies/search?trace=1" -H 'Content-Type: application/json' \
  -d '{"text":"java","area":2,"limit":10}'
call "2. Сбор по ссылкам, одна с ошибкой" \
  -X POST "$BASE/api/vacancies/collect?trace=1" -H 'Content-Type: application/json' \
  -d '{"urls":["https://hh.ru/vacancy/900000105","https://hh.ru/vacancy/900000107","https://hh.ru/vacancy/100000001"]}'
call "3. Навыки по городу (в режиме before - N+1)" "$BASE/api/stats/skills?city=$CITY&limit=10&trace=1"
call "4. /answer с фильтром" "$BASE/answer?city=$CITY&minSalary=150000&sort=salary&order=desc&size=20&trace=1"

echo
echo "Трейсы появляются в Jaeger через 2-5 секунд. Все трейсы: http://localhost:16686/search?service=vacancyparser"
