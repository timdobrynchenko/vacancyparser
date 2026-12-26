# vacancyparser

Итоговый проект по курсу "Теория и практика многопоточности", вариант 3: многопоточный парсер вакансий hh.ru.

Spring Boot приложение загружает страницы вакансий в пуле потоков, достает название, компанию, зарплату, требования, город и дату публикации и сохраняет их в H2. Результаты отдаются через `/answer` с фильтрами, сортировкой и пагинацией.

На основе этого же проекта сделано итоговое задание по курсу "Управление производительностью приложений":
- [PERFORMANCE.md](PERFORMANCE.md) - отчет: метрики, графики Grafana, таблицы JMeter, VisualVM, GC, трейсы Jaeger, выводы и настройка инструментов;
- [docs/presentation.pdf](docs/presentation.pdf) - отчетная презентация;
- раздел [Производительность](#производительность-метрики-и-нагрузка) ниже в README - там рассказываю, что добавлено в код и как повторить замер.

## Стек

- Java 21, Spring Boot 4, Maven
- Spring Web MVC, Spring Data JPA, H2
- RestTemplate для запросов к hh.ru, jsoup для разбора HTML
- Actuator, Micrometer, Prometheus и Grafana, OpenTelemetry и Jaeger
- JMeter и JMH для замеров

## Запуск

```bash
./mvnw spring-boot:run
```

Или открыть проект в IntelliJ IDEA и запустить `VacancyparserApplication`. Порт `8080`, настраивать ничего не нужно.

Через 5 секунд после старта сам запускается сбор по расписанию: 15 вакансий по запросу "java" в Санкт-Петербурге. В логах видно, как потоки `vacancy-worker-N` ходят на hh.ru и как меняются статусы задач:

```
[vacancy-worker-1] GET https://hh.ru/vacancy/138962554
[vacancy-worker-1] задача #1 (вакансия 138962554): IN_PROGRESS
...
задача #1 (вакансия 138962554): DONE
Сбор (расписание) завершен: запрошено 15, сохранено 15, ошибок 0, потоки {vacancy-worker-1=3, ...}
```

После этого `/answer` уже возвращает данные.

## Эндпоинты

Все запросы есть в файле [`requests.http`](requests.http), в IntelliJ IDEA их можно запускать кнопкой рядом с запросом.

| Метод | URL | Что делает |
|---|---|---|
| POST | `http://localhost:8080/api/vacancies/collect` | собрать вакансии по ссылкам |
| POST | `http://localhost:8080/api/vacancies/search` | собрать первые вакансии из поиска hh.ru |
| GET | `http://localhost:8080/answer` | результаты из H2: фильтр, сортировка, страницы |
| GET | `http://localhost:8080/answer/{id}` | одна вакансия |
| GET | `http://localhost:8080/api/stats/skills` | самые частые навыки в вакансиях города |
| GET | `http://localhost:8080/api/tasks` | последние 50 задач и их статусы |
| GET | `http://localhost:8080/api/status` | состояние пула и последний запуск |

### POST /api/vacancies/collect

Тело запроса: список ссылок на вакансии hh.ru (до 50).

```json
{
  "urls": [
    "https://hh.ru/vacancy/128072467",
    "https://spb.hh.ru/vacancy/136231014?from=search"
  ]
}
```

```bash
curl -X POST http://localhost:8080/api/vacancies/collect \
  -H "Content-Type: application/json" \
  -d '{"urls":["https://hh.ru/vacancy/128072467","https://hh.ru/vacancy/136231014"]}'
```

Ответ:

```json
{
  "trigger": "запрос",
  "source": "hh.ru",
  "requested": 2,
  "saved": 2,
  "skipped": 0,
  "errors": [],
  "loadedByThread": { "vacancy-worker-1": 1, "vacancy-worker-2": 1 },
  "durationMs": 1077,
  "finishedAt": "2026-11-04T13:01:40.419"
}
```

Вакансии на hh.ru часто снимают с публикации. Если ссылка устарела, в `errors` будет `hh.ru ответил 404`.

### POST /api/vacancies/search

Тело запроса: текст поиска, регион hh.ru (`1` Москва, `2` Санкт-Петербург, `113` Россия) и сколько вакансий взять (до 50).

```json
{ "text": "java", "area": 2, "limit": 10 }
```

```bash
curl -X POST http://localhost:8080/api/vacancies/search \
  -H "Content-Type: application/json" \
  -d '{"text":"java","area":2,"limit":10}'
```

Ответ такой же, как у `/collect`.

### GET /answer

```
http://localhost:8080/answer
http://localhost:8080/answer?sort=salary&order=desc&page=0&size=5
http://localhost:8080/answer?city=Санкт-Петербург&minSalary=150000
http://localhost:8080/answer?text=spring
```

| Параметр | Описание | По умолчанию |
|---|---|---|
| `city` | город, название целиком: `Санкт-Петербург` | |
| `company` | компания, часть названия | |
| `text` | слово в названии или навыках | |
| `minSalary` | зарплата не ниже (сравнивается верхняя граница) | |
| `sort` | `date`, `salary`, `title`, `company` | `date` |
| `order` | `asc`, `desc` | `desc` |
| `page` | номер страницы с 0 | `0` |
| `size` | размер страницы, до 100 | `10` |

Ответ: `total` (сколько всего подошло), номер и размер страницы, сортировка и `items` (сами вакансии).

```json
{
  "total": 2,
  "page": 0,
  "size": 1,
  "sort": "date",
  "order": "desc",
  "items": [
    {
      "id": "900000106",
      "title": "Java-разработчик в команду платежей",
      "company": "ПАО Банк Пример",
      "city": "Санкт-Петербург",
      "salaryFrom": 200000,
      "salaryTo": 280000,
      "currency": "RUB",
      "salaryText": "от 200 000 до 280 000 ₽ за месяц, на руки",
      "skills": "Java, Spring Boot, Oracle",
      "requirements": "Требования: Java 17+, Spring Boot, опыт работы с БД, понимание транзакций.",
      "publishedAt": "2026-11-02T18:05:00",
      "url": null,
      "source": "пример",
      "collectedAt": "2026-12-25T13:47:45.921993",
      "collectedBy": "vacancy-worker-6"
    }
  ]
}
```

Это вакансия-пример, поэтому `url` пустой. У вакансий с hh.ru там ссылка на страницу.

Если `page` меньше 0 или `size` больше 100, придет `400 Bad Request`.

### GET /answer/{id}

```
http://localhost:8080/answer/128072467
```

Ответ: одна вакансия с теми же полями, что и в `items`. Если такой вакансии в базе нет, придет `404 Not Found`.

### GET /api/tasks

```
http://localhost:8080/api/tasks
http://localhost:8080/api/tasks?status=ERROR
```

Ответ: последние 50 задач, новые сверху. По каждой видно, какой поток ее выполнял и чем она закончилась:

```json
[
  {
    "id": 12,
    "vacancyId": "900000101",
    "url": "https://hh.ru/vacancy/900000101",
    "startedBy": "запрос",
    "status": "DONE",
    "worker": "vacancy-worker-1",
    "error": null,
    "createdAt": "2026-12-25T13:47:54.942505",
    "finishedAt": "2026-12-25T13:47:54.955915"
  }
]
```

### GET /api/status

```
http://localhost:8080/api/status
```

Ответ: сколько вакансий в базе, сколько задач в каждом статусе, чем сейчас занят пул и чем закончился последний сбор (`lastRun`, те же поля, что в ответе `/collect`):

```json
{
  "vacanciesInDatabase": 11,
  "tasksByStatus": { "NEW": 0, "IN_PROGRESS": 0, "DONE": 12, "ERROR": 0, "CANCELLED": 0 },
  "runs": 2,
  "inProgressNow": 0,
  "poolSize": 6,
  "activeThreads": 0,
  "queuedTasks": 0,
  "freeHhPermits": 3,
  "lastRun": { "trigger": "запрос", "source": "hh.ru", "requested": 1, "saved": 1, "...": "..." }
}
```

## Статусы задач

Каждая вакансия загружается отдельной задачей. Задача хранится в таблице `PARSE_TASKS` и проходит статусы:

```
NEW -> IN_PROGRESS -> DONE
                   -> ERROR
                   -> CANCELLED
```

- `NEW`: задача создана и отдана в пул
- `IN_PROGRESS`: поток пула начал загрузку (статус ставит сам поток)
- `DONE`: вакансия сохранена в `VACANCIES`
- `ERROR`: страница не загрузилась или на ней нет данных вакансии (текст ошибки в поле `error`)
- `CANCELLED`: задача не уложилась в таймаут 60 секунд, `invokeAll` ее отменил

Каждая смена статуса пишется в лог. Сколько задач в каждом статусе, видно в `/api/status`.

## Структура базы данных

База H2 в памяти: `http://localhost:8080/h2-console`, JDBC URL `jdbc:h2:mem:vacancies`, пользователь `sa`, пароль пустой.

Таблица `VACANCIES`:

| Колонка | Тип | Описание |
|---|---|---|
| `id` | varchar, PK | id вакансии на hh.ru |
| `title` | varchar | название |
| `company` | varchar | компания |
| `city` | varchar | город |
| `salary_from`, `salary_to` | integer | зарплата от и до |
| `currency` | varchar | `RUB`, `USD`, `EUR` |
| `salary_text` | varchar | зарплата как на сайте |
| `skills` | varchar(1000) | ключевые навыки |
| `requirements` | varchar(4000) | требования из описания |
| `published_at` | timestamp | дата публикации |
| `url` | varchar | ссылка |
| `source` | varchar | `hh.ru` или `пример` |
| `collected_at` | timestamp | когда загружена |
| `collected_by` | varchar | какой поток загрузил |

Таблица `PARSE_TASKS`:

| Колонка | Тип | Описание |
|---|---|---|
| `id` | bigint, PK | номер задачи |
| `vacancy_id` | varchar | id вакансии |
| `url` | varchar | ссылка |
| `started_by` | varchar | `запрос` или `расписание` |
| `status` | varchar | статус задачи |
| `worker` | varchar | поток, который выполнял задачу |
| `error` | varchar(1000) | текст ошибки |
| `created_at`, `finished_at` | timestamp | создание и завершение |

Таблица `VACANCY_SKILLS` (навыки отдельными строками, для статистики `/api/stats/skills`):

| Колонка | Тип | Описание |
|---|---|---|
| `id` | bigint, PK | номер строки |
| `vacancy_id` | varchar, FK | вакансия из `VACANCIES` |
| `name` | varchar | один навык: `Java`, `Docker` |

Индексы:

| Таблица | Колонки | Для чего |
|---|---|---|
| `VACANCIES` | `city, published_at` | фильтр по городу и новые сверху |
| `VACANCIES` | `published_at` | сортировка по дате без фильтра |
| `VACANCY_SKILLS` | `vacancy_id` | навыки одной вакансии |
| `VACANCIES` | `salary_to` | задел: сейчас фильтр по зарплате сравнивает `COALESCE(salary_to, salary_from)`, и этот индекс не используется |
| `VACANCY_SKILLS` | `name` | задел под подсчет навыков в базе через `GROUP BY`, сейчас навыки считаются в Java |

## Структура проекта

```
src/main/java/ru/netology/vacancyparser
├── VacancyparserApplication.java
├── config
│   ├── ExecutorConfig.java           пул потоков, RestTemplate, @EnableScheduling
│   └── LoadDataSeeder.java           5000 вакансий для нагрузочного теста (профиль load)
├── controller
│   ├── IngestionController.java      сбор: /api/vacancies/collect, /api/vacancies/search, /api/tasks, /api/status
│   └── CatalogController.java        каталог: /answer, /answer/{id}, /api/stats/skills
├── service
│   ├── VacancyCollectorService.java  раздает задачи пулу, собирает результаты и статусы
│   ├── VacancyPipeline.java          путь одной вакансии: этапы load и parse
│   ├── VacancyStore.java             запись результатов сбора в базу одной транзакцией
│   ├── ScheduledCollector.java       сбор по расписанию
│   ├── VacancyQueryService.java      фильтр, сортировка и страницы для /answer
│   └── SkillStatsService.java        самые частые навыки по городу
├── task
│   └── VacancyLoadTask.java          Callable: загрузка одной вакансии
├── client
│   ├── HhClient.java                 HTTP-запросы к hh.ru
│   ├── HhPageParser.java             разбор HTML страницы
│   ├── SampleVacancies.java          запасные данные
│   ├── SamplePages.java              страницы-примеры в разметке hh.ru для офлайн-режима
│   ├── TextMatch.java                поиск подстроки без учета регистра без новых строк
│   └── VacancyParseException.java
├── metrics
│   └── ParserMetrics.java            свои метрики Micrometer
├── tracing                           OpenTelemetry: этапы парсинга, какие трейсы записывать, X-Trace-Id
├── model                             Vacancy, VacancySkill, ParseTask, ParseStatus и объекты запросов/ответов
├── repository                        VacancyRepository, VacancySkillRepository, ParseTaskRepository
└── demo                              классы из домашних заданий, приложение их не запускает
src/main/resources
├── application.properties            настройки пула, расписания, hh.ru
├── application-load.properties       профиль для замеров: hh.ru выключен
└── sample/vacancies.json             12 вакансий-примеров
src/test/java/.../bench               бенчмарки JMH
monitoring                            настройки Prometheus и дашборд Grafana
jmeter, jmh                           план нагрузки и результаты замеров
scripts                               запуск приложения, JMeter, JMH и снимков JVM
docs                                  презентация, скриншоты, GC-логи, трейсы, ответы Actuator
```

## Многопоточность

| Что | Где |
|---|---|
| Свой ExecutorService | `ExecutorConfig`: `ThreadPoolExecutor` на 6 потоков `vacancy-worker-N`, очередь `ArrayBlockingQueue` на 100 задач, `CallerRunsPolicy` |
| Задачи с результатом | `VacancyLoadTask implements Callable<Vacancy>` |
| Таймаут | `invokeAll(tasks, 60, SECONDS)` в `VacancyCollectorService`: не успевшие задачи отменяются |
| Расписание | `ScheduledCollector`: `@Scheduled(fixedDelay)`, первый запуск через 5 секунд, дальше раз в 30 минут |
| Запросы к внешнему сервису | `HhClient`: `RestTemplate` с таймаутами |
| Ограничение нагрузки на hh.ru | `Semaphore` на 3 одновременных запроса и пауза 300 мс |
| Потокобезопасные структуры | `ConcurrentHashMap.newKeySet()` (вакансии в работе), `ConcurrentHashMap.merge` (сколько загрузил каждый поток), `AtomicLong` (число запусков), `AtomicReference` (последний отчет) |
| parallelStream | `VacancyQueryService`: фильтр, сортировка и пагинация в `/answer` в режиме ДО. Сейчас это делает база, см. [PERFORMANCE.md](PERFORMANCE.md) |

## Почему страницы, а не API hh.ru

API hh.ru с весны 2026 года без авторизации отвечает 403:

```bash
curl -s -o /dev/null -w "%{http_code}\n" "https://api.hh.ru/vacancies?text=java"
# 403
curl -s -o /dev/null -w "%{http_code}\n" -A "Mozilla/5.0" "https://hh.ru/search/vacancy?text=java"
# 200
```

Поэтому приложение загружает обычные страницы вакансий. Название, компания, город, дата и описание берутся из блока `<script type="application/ld+json">`, зарплата и навыки из элементов с атрибутом `data-qa`.

Если hh.ru недоступен или показал капчу и ни одна вакансия не загрузилась, сбор по поиску берет 12 вакансий-примеров из `sample/vacancies.json`. В ответе тогда `"source": "пример (hh.ru недоступен)"`.

## Настройки

`src/main/resources/application.properties`:

| Свойство | Значение |
|---|---|
| `collector.pool-size` | 6 потоков |
| `collector.queue-capacity` | 100 задач |
| `collector.task-timeout-seconds` | 60 |
| `collector.schedule.enabled` | `true`, сбор по расписанию |
| `collector.schedule.delay-ms` | 1800000 (30 минут) |
| `hh.max-parallel-requests` | 3 |
| `hh.fallback-to-sample` | `true` |
| `hh.offline` | `false`; `true` в профиле `load`, на hh.ru не ходим совсем |

## Производительность: метрики и нагрузка

Итоговое задание по курсу "Управление производительностью приложений".

### Что добавлено

- Spring Boot Actuator: `/actuator/health`, `/actuator/info`, `/actuator/metrics`, `/actuator/threaddump`, `/actuator/heapdump`, `/actuator/prometheus`.
- Свои метрики Micrometer (`metrics/ParserMetrics`):

| Метрика в Prometheus | Что считает |
|---|---|
| `vacancy_parse_duration_seconds` | время загрузки и разбора одной вакансии, гистограмма (p50, p95, p99) |
| `vacancy_parse_result_total{result=success\|error\|cancelled}` | сколько разборов прошло успешно и сколько с ошибкой |
| `vacancy_collect_duration_seconds` | время одного запуска сбора целиком |
| `vacancy_db_saved_total` | сколько вакансий сохранено в базу |
| `vacancy_db_rows` | сколько строк в таблице `vacancies` сейчас |
| `executor_*{name="vacancyPool"}` | пул потоков: активные потоки, очередь, выполненные задачи |
| `vacancy_stage_duration_seconds{stage=load\|parse\|save}` | время каждого этапа парсинга, гистограмма |
| `hibernate_*` | статистика Hibernate: SQL-запросы, сколько объектов загружено и сколько раз списки догружались отдельным запросом (видно N+1) |

- Профиль `load` для замеров: hh.ru выключен (чтобы мерить само приложение, а не скорость интернета и сайта hh.ru), в базе 5000 сгенерированных вакансий, лог только WARN.
- `docker-compose.yml`: Prometheus, Grafana и Jaeger, источник данных и дашборд подключаются сами.
- `jmeter/vacancyparser-load.jmx`: GET `/answer` (два варианта), GET `/api/stats/skills`, GET `/api/tasks`, POST `/api/vacancies/search`, POST `/api/vacancies/collect`; проверка кода 200 и содержимого ответа; 50 пользователей, плавный старт 30 секунд, 3 минуты, пауза пользователя 100-300 мс.
- Переключатель `perf.optimized` для замеров "до/после" на одном коде (`MODE=before|after ./scripts/run-app.sh`):

| Что | ДО (`perf.optimized=false`) | ПОСЛЕ (`perf.optimized=true`) |
|---|---|---|
| `/answer` | `findAll()` всех вакансий и фильтр `parallelStream` в памяти | фильтр, сортировка и страница в SQL (Specification), индексы. Запросов два: за страницей и за общим числом |
| `/api/stats/skills` | N+1: запрос за вакансиями и по запросу на навыки каждой | один запрос с `JOIN FETCH` (`@EntityGraph`) |
| запись сбора | `saveAll` с `SELECT` на каждую вакансию и задачу, без пакетов | один `SELECT ... IN`, пакетные `INSERT` и `UPDATE` |

- Индексы: `vacancies (city, published_at)`, `vacancies (published_at)`, `vacancies (salary_to)`, `vacancy_skills (vacancy_id)`, `vacancy_skills (name)`.
- Транзакции: запись результатов сбора (вакансии, навыки, статусы задач) - одна транзакция в `VacancyStore`; чтение в `VacancyQueryService` и `SkillStatsService` - `@Transactional(readOnly = true)`. Пока потоки ждут страницы, транзакция не открыта.
- Запись без лишних запросов (в режиме after): пакетная вставка и обновление (`hibernate.jdbc.batch_size=50`, id задач и навыков из последовательностей, а не IDENTITY); вакансии со своим id сохраняются без `SELECT` на каждую (`Persistable` и один `SELECT ... IN`), статус задачи в потоке пула - одним `UPDATE`. Сбор 10 вакансий: 139 спанов в Jaeger было, 51 стало.
- Меньше лишних объектов на каждую вакансию: таймеры Micrometer создаются один раз, поиск без учета регистра без новых строк (`TextMatch`), в разборе страницы нет лишних HTML-документов и копий строк.
- OpenTelemetry (`opentelemetry-spring-boot-starter`) и Jaeger: спаны HTTP-запросов, SQL и своих этапов `vacancy.collect` -> `vacancy.task` -> `vacancy.load`, `vacancy.parse`, `vacancy.save`. Контекст трассировки переходит в потоки пула через `Context.taskWrapping`. В логе у каждой строки `[trace_id,span_id]`, в ответе заголовок `X-Trace-Id`.
- JMH (`src/test/java/.../bench`): разбор 120 страниц через for, Stream, parallelStream, пул из 6 потоков и виртуальные потоки; сколько памяти выделяется до и после правок; что быстрее при 6 потоках, `synchronizedMap` или `ConcurrentHashMap`.

### Эндпоинт для N+1: GET /api/stats/skills

`/api/stats/skills?city=Москва&limit=10` - самые частые навыки в вакансиях города. Навыки хранятся отдельной таблицей `vacancy_skills` (связь многие-к-одному с `vacancies`).

```json
{"city":"Москва","vacanciesScanned":958,"mode":"join fetch: 1 запрос","top":[{"skill":"Java","vacancies":550},{"skill":"Docker","vacancies":263}]}
```

### Как запустить замер

```bash
docker compose up -d                 # Prometheus :9090, Grafana :3000 (admin / admin), Jaeger :16686
MODE=before ./scripts/run-app.sh     # приложение "до", GC-лог в logs/gc-before.log
./scripts/run-jmeter.sh              # в другом окне: нагрузка, отчет в jmeter/results/<время>_before/report/index.html
./scripts/jvm-snapshot.sh            # в третьем окне во время нагрузки: jstat, список классов в куче, дамп потоков
# остановить приложение (Ctrl+C) и то же самое для "после":
MODE=after ./scripts/run-app.sh
./scripts/run-jmeter.sh
./scripts/jvm-snapshot.sh
./scripts/trace-demo.sh              # запросы, которые точно попадут в Jaeger, и ссылки на их трейсы
./scripts/run-jmh.sh                 # бенчмарки JMH, ~5 минут, приложение должно быть остановлено
```

Дашборд Grafana "vacancyparser": запросы в секунду и время ответа (p95, среднее) по эндпоинтам, ошибки, свои метрики парсера, пул потоков, heap, как часто идет сборка мусора и сколько длятся паузы, выделение памяти, CPU, потоки.

### Результаты замера до и после (18.12.2026)

50 пользователей, 3 минуты, профиль `load`, куча 512 МБ, G1. Подробно - в [PERFORMANCE.md](PERFORMANCE.md), презентация - [docs/presentation.pdf](docs/presentation.pdf).

| Метрика | ДО | ПОСЛЕ |
|---|---|---|
| `/answer`, среднее время | 6,64 мс | 0,67 мс |
| `/answer` с фильтром, среднее время | 5,96 мс | 1,42 мс |
| все запросы, среднее / p99 | 3,86 / 9 мс | 2,02 / 7 мс |
| SQL-запросов за запуск приложения | 7 265 433 | 216 773 |
| спанов в трейсе `/api/stats/skills` | 963 | 2 |
| выделено памяти за запуск приложения | 212 ГБ | 77 ГБ |
| сборок мусора (young GC) / все паузы вместе | 676 / 1,15 с | 241 / 0,43 с |
| ошибки | 0 | 0 |
