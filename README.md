# Release Batch Planner

Собственный сервис расчёта партий обновления приложения. Развитие ДЗ №1 и №2
по технологическому конвейеру: исходный Java CLI перенесён на Kotlin, добавлены
Ktor API, проверки безопасности, E2E и Ansible-деплой опубликованного образа.
Сервис рассчитывает план; реальное обновление сторонних приложений не выполняет.

## Запуск

Нужны JDK 17+ и Maven 3.9+. Зависимости и инструменты зафиксированы в `pom.xml`.

```sh
mvn --batch-mode --no-transfer-progress clean verify
java -jar target/release-batch-planner.jar
curl --fail http://localhost:8080/health
curl --fail -H 'Content-Type: application/json' \
  -d '{"version":"2.0.0","replicas":10,"batchSize":3}' \
  http://localhost:8080/api/plans
python3 scripts/e2e.py
```

Ответ: `{"version":"2.0.0","replicas":10,"batchSize":3,"batches":[3,3,3,1]}`.
`GET /health` возвращает `{"status":"ok"}`. `PORT` задаёт порт (по умолчанию 8080).
Некорректный запрос или параметры возвращают HTTP 400 с JSON-полем `error`.
Внутренняя ошибка возвращает HTTP 500 без внутренних подробностей.

Версия имеет вид MAJOR.MINOR.PATCH без ведущих нулей; replicas — 1..10000,
batchSize — 1..replicas. Последняя партия может быть неполной.
Расчёт не хранит данные и не обращается к БД, очередям или внешним API.

CLI сохранён для совместимости: три аргумента запускают расчёт вместо сервера.
Успех — stdout и код 0; неверные аргументы — stderr и код 2. Без аргументов
теперь запускается HTTP-сервер. Проверка неверного количества аргументов
использует один аргумент.

```sh
java -jar target/release-batch-planner.jar 1.0.0 10 3
python3 scripts/smoke.py -- java -jar target/release-batch-planner.jar
```

## Устройство

- `domain/model` — параметры релиза и план партий без HTTP и DI.
- `application` — контракт `IReleasePlanner` и реализация расчёта с `Result`.
- `presentation/model` — сериализуемые модели HTTP-контракта.
- `presentation/http` — маршруты Ktor и преобразование ошибок в HTTP.
- `presentation/cli` — отдельный адаптер CLI через тот же сервис расчёта.
- `di` — Koin-модуль с constructor injection; `Main` собирает приложение.

Бизнес-логика не зависит от Ktor, Koin или способа ввода. В HTTP-тестах сервис
можно заменить через `IReleasePlanner`, например для проверки скрытия внутренних
ошибок. Отдельный data-слой не нужен, поскольку приложение не хранит состояние.
Классы и интерфейсы находятся в отдельных файлах под `ru.onebeattrue.planner`.

## Тесты

`mvn clean verify` проверяет форматирование, 38 unit/HTTP/DI-тестов и создаёт JAR
и CycloneDX SBOM с прямыми и транзитивными зависимостями, включая тестовые.
Unit-тесты покрывают границы, неполную партию и сохранение суммы экземпляров.
HTTP-тесты проверяют успешный расчёт, неверный JSON, валидацию и обработку ошибок.
Внешних зависимостей нет; интеграция HTTP-адаптера с сервисом проверяется Ktor tests.

`scripts/e2e.py` выполняет 9 сквозных сценариев через настоящий сетевой HTTP API:
неполная и полные партии, минимальные и максимальные значения, неверная версия,
число экземпляров, размер партии, неполный и повреждённый JSON. Результат — JUnit XML.
`scripts/smoke.py` проверяет 8 CLI-сценариев отдельными процессами.

## Docker

```sh
docker build -t planner:local .
docker run --rm --read-only --tmpfs /tmp:rw,noexec,nosuid,size=64m \
  --cap-drop ALL --security-opt no-new-privileges:true --memory 256m \
  --pids-limit 128 -p 127.0.0.1:8082:8080 planner:local
python3 scripts/e2e.py --base-url http://127.0.0.1:8082
```

Multistage build компилирует Kotlin и запускает тесты в Maven/JDK stage.
В runtime копируется только JAR; нет Maven, javac или исходников.
Контейнер использует JRE 17 и UID/GID 10001, слушает порт 8080.
Временные файлы JVM размещаются в ограниченном tmpfs. Образ поддерживает amd64 и arm64.

## CI/CD

Workflow: [ci-cd.yml](.github/workflows/ci-cd.yml).
Триггеры: push в `main`, любой pull_request и ручной workflow_dispatch.

1. `sast` компилирует Kotlin под CodeQL с security-extended queries. SARIF
   публикуется в Code scanning и artifacts; любое найденное замечание блокирует доставку.
2. `secrets` проверяет полную Git-историю Gitleaks. В отчёте значения скрыты через redaction.
3. `quality` проверяет Dockerfile через Hadolint и Ansible через production-профиль ansible-lint.
4. `tests` проверяет форматирование, тесты, CLI и формирует SBOM. Trivy проверяет
   прямые и транзитивные зависимости, включая тестовые; HIGH/CRITICAL блокируют доставку.
5. `container` после успешных тестов на нативных Linux amd64 и arm64 runners
   собирает образ, проверяет 9 E2E и 8 CLI-сценариев, non-root runtime и его состав.
   Trivy проверяет OS/JVM-компоненты образа; HIGH/CRITICAL блокируют доставку.
   Только успешно проверенные образы сохраняются для публикации.
6. `publish` ждёт все проверки. Только в `main`, кроме PR, загружает проверенные
   image archives без пересборки, публикует архитектурные образы и multiarch manifest
   в GHCR с тегом `sha-<полный SHA коммита>`. Отдельно сохраняется digest.
7. `deploy` получает digest из publish и через Ansible разворачивает его по SSH
   на `sysadmin-host`. Проверяет health и расчёт, повторяет playbook, требует
   `changed=0`, затем запускает 9 HTTP E2E к развёрнутому сервису.

Проверки независимых свойств выполняются параллельно; публикация и деплой доступны
только после прохождения всех gates. Ошибка обязательного этапа останавливает доставку.
Отчёты сохраняются даже при ошибке через `if: always()`; тестовые image archives —
1 день, отчёты и JAR — 90 дней. У всех jobs есть timeout. Одновременные запуски
одной ветки сериализованы, поэтому деплои не конкурируют.

PR выполняет проверки и container E2E, но не публикует образ и не получает SSH-секреты.
Actions зафиксированы SHA; registry login использует временный `GITHUB_TOKEN`.
`packages: write` выдано только publish, `security-events: write` — только SAST.

## Registry и запуск опубликованного образа

Пакет: [GHCR](https://github.com/1beattrue/release-batch-planner/pkgs/container/release-batch-planner).
Используйте тег из нужного workflow run или digest из артефакта `publication/image.txt`.
Старый тег `1.0.0` относится к CLI-версии; новые релизы идентифицируются SHA.

```sh
export PLANNER_IMAGE=ghcr.io/1beattrue/release-batch-planner:sha-<commit-sha>
docker pull "$PLANNER_IMAGE"
docker run --rm -p 127.0.0.1:8082:8080 "$PLANNER_IMAGE"
```

## Окружение деплоя

Цель — существующая Ubuntu 22.04 ARM VM `sysadmin-host` с Docker Engine.
Deploy runner работает в отдельной Ubuntu 24.04 VM `planner-runner`,
в той же приватной сети Multipass. GitHub-hosted runners выполняют сборку и проверки;
self-hosted runner выполняет только доверенный deploy из `main`.
Приложение развёртывается на другом хосте, не на runner.
Это локальные VM: для нового деплоя и проверки приложения компьютер и обе VM должны работать.

Метка runner: `release-planner-deploy`. Environment: `sysadmin-vm`,
разрешён деплой только из `main`. SSH host key проверяется по заранее доверенному
known_hosts; StrictHostKeyChecking не отключается. Registry публичный, поэтому
на целевом сервере не требуется registry password.

Environment Secrets:

| Имя | Значение |
| --- | --- |
| `DEPLOY_HOST` | SSH-адрес целевой VM |
| `DEPLOY_USER` | Пользователь с доступом к Docker |
| `DEPLOY_SSH_KEY` | Приватный ключ только для CI-деплоя, ограниченный IP runner |
| `DEPLOY_KNOWN_HOSTS` | Доверенная запись SSH host key целевой VM |

Inventory содержит только lookup переменных окружения. Ключ и known_hosts создаются
во временной папке job с ограниченными правами и удаляются при выходе.
Секреты не помещаются в репозиторий, образ или artifacts.

Ansible использует `community.docker.docker_container` с фиксированным digest,
постоянным именем контейнера и декларативными настройками. Повторный запуск
не пересоздаёт контейнер без изменения образа или конфигурации. Проверки HTTP
имеют `changed_when: false`. Порт на VM — 8082; старый сервис на 8080 не затрагивается.

Локальный запуск того же скрипта требует экспортировать значения таблицы, `APP_IMAGE`
с digest, `APP_PORT=8082` и `RUNNER_TEMP` с путём к временной директории:

```sh
bash scripts/deploy.sh
```

Результаты — `target/deploy/first-run.txt`, `second-run.txt`, `e2e-results.xml`, `image.txt`.
Для сдачи используется PDF со ссылкой на успешный workflow, точным digest,
результатами проверок и подтверждением идемпотентности и работы приложения.
