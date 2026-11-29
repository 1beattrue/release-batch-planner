# Release Batch Planner

Учебный Java 17 CLI-проект для ДЗ №1 и №2 по основам технологического конвейера.
Программа рассчитывает последовательность партий обновления: версия, число
экземпляров приложения, максимальное число экземпляров в одной партии.
Она только выводит план; реальные системы не меняет. Код приложения написан
для этой работы и не копирует учебный пример из модуля.

## Структура кода

- `RolloutPlan` - неизменяемая модель результата.
- `ReleasePlanner` - проверка параметров и расчёт партий без ввода-вывода.
- `Main` - разбор аргументов, вывод результата и коды завершения.
- `ReleasePlannerTest` и `MainTest` проверяют расчёт и консольный контракт отдельно.

## Сборка и запуск Java

Нужны JDK 17+, Maven 3.9+ и Python 3 для smoke-проверок.

```sh
mvn --batch-mode --no-transfer-progress clean verify
java -jar target/release-batch-planner.jar 1.0.0 10 3
python3 scripts/smoke.py -- java -jar target/release-batch-planner.jar
```

Ожидаемый вывод программы:

```text
Release: 1.0.0
Replicas: 10
Batch size: 3
Batches: [3, 3, 3, 1]
```

Версия: три неотрицательных целых компонента без ведущих нулей.
Количество экземпляров: 1..10000. Размер партии: 1..число экземпляров.
Успех: stdout и код 0. Ошибка ввода: stderr и код 2. Без трёх аргументов
выводится инструкция использования, код 2. Предварительные версии SemVer
и метаданные сборки в контракт этой небольшой программы не входят.
JUnit проверяет остаток партии, деление нацело, границы, сохранение суммы,
неизменяемость результата, неверные значения и CLI. Smoke-скрипт проверяет
8 сценариев через отдельные процессы и применяется и к JAR, и к контейнеру.

## GitHub Actions

Файл: [ci-cd.yml](.github/workflows/ci-cd.yml).
События: каждый `push`, каждый `pull_request`, ручной `workflow_dispatch`.

1. `build`: checkout, Temurin 17, кэш Maven по хэшу `pom.xml`, `clean verify`,
   8 CLI smoke-проверок, SHA-256, загрузка JAR и отчётов Surefire в артефакт.
   При попадании в кэш Maven запускается с `--offline`: зависимости
   действительно не скачиваются повторно. Изменение `pom.xml` создаёт новый ключ.
   Артефакт хранится 90 дней и скачивается на странице завершённого запуска Actions.
2. `docker`: зависит от успешного `build`; работает только для ветки `main`,
   кроме PR. Получает исходники, настраивает Buildx, входит в GHCR с временным
   `GITHUB_TOKEN`, собирает Dockerfile, тегирует и публикует образ одним шагом
   `docker/build-push-action`. Затем скачивает образ по digest и выполняет
   8 smoke-проверок и проверку состава runtime.

Используются официальные `actions/checkout`, `actions/setup-java`,
`actions/upload-artifact`, `docker/setup-buildx-action`, `docker/login-action`
и `docker/build-push-action`. Версии зафиксированы полными SHA. У build только `contents: read`; `packages: write`
выдано только job публикации. Долгоживущий PAT в секретах не требуется.

## Docker: локальная сборка

```sh
docker build -t release-batch-planner:local .
docker run --rm release-batch-planner:local 1.0.0 10 3
python3 scripts/smoke.py -- docker run --rm release-batch-planner:local
```

Dockerfile содержит два этапа. `build` использует Maven и JDK 17, запускает
сборку с тестами. `runtime` основан на `eclipse-temurin:17-jre-jammy`:
из build-stage копируется только JAR. Maven, javac и исходники в финальный
образ не копируются. Контейнер работает от UID/GID 10001, не от root.
ENTRYPOINT запускает JAR; аргументы передаются явно. Без аргументов программа
выводит инструкцию и завершается с кодом 2, как и при запуске JAR.
`.dockerignore` пропускает в контекст только `pom.xml` и `src`.

## Скачивание и запуск опубликованного образа

Registry: GitHub Container Registry (GHCR). Публичный образ `linux/amd64`.
Тег `1.0.0` соответствует версии приложения в pom.xml; тег `sha-<полный SHA>`
указывает конкретный коммит. В отчёте дополнительно указан точный digest.
Для запуска на ARM Mac явно используется эмуляция amd64.

```sh
docker pull --platform linux/amd64 ghcr.io/1beattrue/release-batch-planner:1.0.0
docker run --rm --platform linux/amd64 ghcr.io/1beattrue/release-batch-planner:1.0.0 1.0.0 10 3
python3 scripts/smoke.py -- docker run --rm --platform linux/amd64 ghcr.io/1beattrue/release-batch-planner:1.0.0
```

Результат совпадает с примером запуска Java выше.
Проверка runtime после скачивания:

```sh
docker run --rm --platform linux/amd64 --entrypoint sh ghcr.io/1beattrue/release-batch-planner:1.0.0 -c 'id -u; command -v java; command -v mvn || true; command -v javac || true; ls -la /app'
```

Ссылки: [репозиторий](https://github.com/1beattrue/release-batch-planner),
[Actions](https://github.com/1beattrue/release-batch-planner/actions),
[пакет GHCR](https://github.com/1beattrue/release-batch-planner/pkgs/container/release-batch-planner).

## Документация используемых инструментов

- [Кэш Maven в setup-java](https://github.com/actions/setup-java#caching)
- [Артефакты Actions](https://github.com/actions/upload-artifact)
- [Docker build-push-action](https://github.com/docker/build-push-action)
- [Многоэтапные сборки](https://docs.docker.com/build/building/multi-stage/)
- [GHCR](https://docs.github.com/en/packages/working-with-a-github-packages-registry/working-with-the-container-registry)
