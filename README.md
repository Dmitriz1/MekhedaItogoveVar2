# Price Parser

Spring Boot-приложение для получения каталога товаров, извлечения названия и цены, сохранения результатов в H2 и мониторинга производительности.

## Требования

- JDK 17
- Maven 3.9+
- Docker и Docker Compose
- Apache JMeter 5.6+ (нагрузочное тестирование)
- VisualVM (профилирование JVM)

## Сборка и запуск

Команды выполняются из корневой папки проекта.

```bash
mvn clean test
mvn spring-boot:run
```

Приложение: `http://localhost:8080`.

## API

Запуск парсинга каталога:

```bash
curl -X POST http://localhost:8080/api/parse-catalog \
  -H 'Content-Type: application/json' \
  -d '{"urls":["https://xn---72-9cd9bqh6aic.xn--p1ai/katalog/noutbuki-i-netbuki/"]}'
```

Асинхронный запуск:

```bash
curl -X POST http://localhost:8080/api/parse-simple-thread \
  -H 'Content-Type: application/json' \
  -d '{"urls":["https://xn---72-9cd9bqh6aic.xn--p1ai/katalog/noutbuki-i-netbuki/"]}'
```

Получение данных:

```bash
curl http://localhost:8080/api/products
curl http://localhost:8080/api/answer
curl 'http://localhost:8080/api/answer/filter?minPrice=50000&sortDesc=true'
```

Служебные endpoints:

- `http://localhost:8080/actuator/health`
- `http://localhost:8080/actuator/metrics`
- `http://localhost:8080/actuator/prometheus`
- `http://localhost:8080/actuator/threaddump`
- `http://localhost:8080/h2-console` — JDBC URL: `jdbc:h2:mem:prices`, пользователь `sa`, пароль пустой.

## Prometheus, Grafana и Jaeger

Запуск сервисов мониторинга:

```bash
docker compose up -d
```

| Сервис | Адрес | Учётные данные |
|---|---|---|
| Prometheus | http://localhost:9090 | — |
| Grafana | http://localhost:3000 | `admin` / `admin` |
| Jaeger | http://localhost:16686 | — |

Prometheus опрашивает `host.docker.internal:8080/actuator/prometheus` с интервалом 5 секунд. В Grafana источник Prometheus и дашборд Price Parser подключаются автоматически.

Остановка:

```bash
docker compose down
```

Остановка с удалением данных Prometheus и Grafana:

```bash
docker compose down -v
```

### PromQL для Grafana

Готовый дашборд находится в `grafana/dashboards/price-parser.json`. Запросы ниже можно вставлять в поле Query редактора панели Grafana.

Средняя длительность обработки каталога:

```promql
rate(parser_catalog_duration_seconds_sum[5m]) / rate(parser_catalog_duration_seconds_count[5m])
```

Средняя длительность обработки одного товара:

```promql
rate(parser_product_duration_seconds_sum[5m]) / rate(parser_product_duration_seconds_count[5m])
```

Успешно обработанные товары в секунду:

```promql
rate(parser_products_success_total[1m])
```

Ошибки обработки товаров в секунду:

```promql
rate(parser_products_errors_total[1m])
```

Количество новых записей в БД за последние 5 минут:

```promql
increase(parser_db_saved_total[5m])
```

Средняя длительность поиска существующих записей в БД:

```promql
rate(parser_db_lookup_duration_seconds_sum[5m]) / rate(parser_db_lookup_duration_seconds_count[5m])
```

Средняя длительность сохранения записей в БД:

```promql
rate(parser_db_save_duration_seconds_sum[5m]) / rate(parser_db_save_duration_seconds_count[5m])
```

Использование Heap:

```promql
jvm_memory_used_bytes{area="heap"}
```

Скорость накопления времени GC-пауз:

```promql
rate(jvm_gc_pause_seconds_sum[5m])
```

HTTP-запросы к endpoint запуска парсинга в секунду:

```promql
rate(http_server_requests_seconds_count{uri="/api/parse-catalog"}[1m])
```

Размер очереди файлового сохранения:

```promql
parser_file_queue_size
```

Метрики появляются после запуска приложения и выполнения соответствующих операций. Если график пустой, проверьте статус target `spring-boot-app` в Prometheus: `http://localhost:9090/targets`.

## JMeter

План нагрузки: `jmeter/price-parser-load-test.jmx`. В нём настроены 50 виртуальных пользователей и 5 циклов.

Запуск в графическом интерфейсе: откройте JMeter и выберите `File → Open`, затем укажите JMX-файл.

Запуск из Bash без GUI:

```bash
mkdir -p "$HOME/price-parser-results"
jmeter -n \
  -t jmeter/price-parser-load-test.jmx \
  -l "$HOME/price-parser-results/jmeter-results.jtl" \
  -e -o "$HOME/price-parser-results/jmeter-report"
```

Перед запуском убедитесь, что приложение работает и тестируемый endpoint доступен.

## JMH

Сборка JMH-профиля:

```bash
mvn -Pjmh clean package -DskipTests
```

Запуск бенчмарков:

```bash
java -jar target/benchmarks.jar
```

Запуск бенчмарков обработки HTML:

```bash
java -jar target/benchmarks.jar HtmlParsingBenchmark
```

Профилирование аллокаций и GC:

```bash
java -jar target/benchmarks.jar HtmlParsingBenchmark -prof gc
```

## VisualVM и диагностика JVM

1. Запустите приложение и откройте VisualVM.
2. Выберите процесс `ParserApplication`.
3. На вкладке Monitor наблюдайте CPU, Heap, классы и потоки.
4. Во время нагрузки используйте Sampler/Profiler для анализа CPU и памяти.
5. Снимите Thread Dump и Heap Dump для анализа потоков и объектов.

Получение PID приложения в Bash:

```bash
jcmd -l
```

Укажите найденный PID и выполните команды:

```bash
PID=<PID_ПРИЛОЖЕНИЯ>
mkdir -p "$HOME/price-parser-results"
jcmd "$PID" Thread.print > "$HOME/price-parser-results/thread-dump.txt"
jcmd "$PID" GC.heap_dump "$HOME/price-parser-results/heapdump.hprof"
jcmd "$PID" GC.class_histogram > "$HOME/price-parser-results/class-histogram.txt"
```

Для включения GC-логирования при запуске JVM:

```bash
java -Xlog:gc*,safepoint:file=price-parser-gc.log:time,uptime,level,tags -jar target/*.jar
```

## OpenTelemetry и Jaeger

Jaeger принимает OTLP traces на `http://localhost:4318/v1/traces`. Запустите приложение и выполните запрос на парсинг, затем откройте `http://localhost:16686` и выберите сервис `price-parser`.

## Структура проекта

- `src/main/java` — исходный код приложения.
- `src/main/resources` — настройки Spring Boot.
- `src/test/java` — автоматические тесты.
- `src/jmh/java` — JMH-бенчмарки.
- `jmeter` — JMeter-сценарий нагрузки.
- `grafana/dashboards` — дашборд Grafana.
- `grafana/provisioning` — автоматическая настройка источника данных и дашборда.
- `prometheus.yml` — конфигурация сбора метрик.
- `docker-compose.yml` — запуск Prometheus, Grafana и Jaeger.

Экспериментальные отчёты, дампы и локальные результаты сохраняются вне репозитория. Сводные результаты экспериментов размещаются в презентации.

## Технологии

Java 17, Spring Boot, Spring Web, Spring Data JPA, H2, Hibernate, Jsoup, Micrometer, Spring Boot Actuator, Prometheus, Grafana, Micrometer Tracing, OpenTelemetry, Jaeger, Apache JMeter, JMH, VisualVM.
