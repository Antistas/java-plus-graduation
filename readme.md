# Explore With Me Приложение-афиша

Авторы исходного группового проекта:
Рустам Икрамов
Георгий Перевалов
Владислав Кичатов
Иван Горбик

Создано на базе Spring Cloud (Eureka, Config Server, Gateway, OpenFeign, Resilience4j).

Пользователи
1) публикуют события,  
2) подают заявки на участие,
3) ставят лайки посещённым событиям и получают рекомендации.

Администраторы:
1) модерируют события
2) собирают подборки

## Архитектура проекта
```mermaid
flowchart LR
    client([Клиент]) -->|:8080| gateway[gateway-server]
    gateway --> user[user-service]
    gateway --> event[event-service]
    gateway --> request[request-service]

    event -. Feign .-> user
    event -. Feign .-> request
    event -. gRPC .-> collector[collector]
    event -. gRPC .-> analyzer[analyzer]
    request -. gRPC .-> collector
    request -. Feign .-> user
    request -. Feign .-> event

    collector -->|stats.user-actions.v1| kafka{{Kafka}}
    kafka --> aggregator[aggregator]
    aggregator -->|stats.events-similarity.v1| kafka
    kafka --> analyzer

    user --> db[(ewm-db: ewm_users)]
    event --> db2[(ewm-db: ewm_events)]
    request --> db3[(ewm-db: ewm_requests)]
    analyzer --> db4[(ewm-db: ewm_analyzer)]
```

Все сервисы регистрируются в **discovery-server** (порт `8761`) и получают настройки  из **config-server**. 
Порты всех сервисов, кроме Eureka и шлюза, случайные.

| Модуль | БД | Назначение |
|---|--|---|
| `infra/discovery-server` |  | Eureka, порт 8761 |
| `infra/config-server` |  | централизованная конфигурация |
| `infra/gateway-server` |  | API-шлюз, единая точка входа, порт 8080 |
| `core/user-service` |  `ewm_users` | администрирование пользователей |
| `core/event-service` | `ewm_events` | события, категории, подборки |
| `core/request-service` |  `ewm_requests` | заявки на участие |
| `core/interaction-api` |  | общий контракт: Feign-клиенты, внутренние DTO, исключения, обработчик ошибок |
| `stats/stats-avro`, `stats/stats-proto` |  | Avro-схемы сообщений Kafka и gRPC-контракты рекомендательной системы |
| `stats/collector` |  | принимает действия пользователей по gRPC и отправляет их в Kafka |
| `stats/aggregator` |  | считает сходство событий по действиям пользователей |
| `stats/analyzer` | `ewm_analyzer` | хранит оценки и сходство, отдаёт рейтинг и рекомендации по gRPC |
| `stats/stats-client` |  | gRPC-клиенты Collector и Analyzer |
| `stats/stats-server` | `stats-db` | прежний сервис статистики просмотров (будет удалён) |

### Хранение данных

Сервисы core используют один контейнер PostgreSQL `ewm-db`, но у каждого своя база.  Статистика хранится в отдельном
контейнере `stats-db`. Каскадное удаление между базами не выполняется: при удалении пользователя его события,
заявки и оценки в других сервисах остаются.

![DB Schema](docs/ewm.png)

https://dbdiagram.io/d/ewm-6a6c6ff6c3a90dd98df8527e

### Где лежат настройки

| Файл | Предназначение                                                              |
|---|-----------------------------------------------------------------------------|
| `<модуль>/src/main/resources/application.yaml` | только имя приложения, адрес Eureka и подключение к config-server           |
| `infra/config-server/src/main/resources/application.yaml` | сам config-server и `search-locations`                                      |
| `infra/config-server/src/main/resources/config/core/application.yaml` | общие настройки сервисов core: Feign, Resilience4j, JPA, кэш балансировщика |
| `infra/config-server/src/main/resources/config/core/<сервис>/application.yaml` | порт и база данных конкретного сервиса                                      |
| `infra/config-server/src/main/resources/config/stats/stats-server/application.yaml` | stats-server                                                                |
| `infra/config-server/src/main/resources/config/infra/gateway-server/application.yaml` | шлюз и маршруты                                                             |

## Внутренний API

Используется только для взаимодействия сервисов через OpenFeign.

| Сервис | Метод и путь | Тело / параметры | Ответ |
|---|---|---|---|
| user-service | `GET /internal/users/{userId}` | — | `UserShortDto {id, name}`; 404, если пользователя нет |
| user-service | `GET /internal/users?ids=1&ids=2` | список id | `List<UserShortDto>` (несуществующие id пропускаются) |
| event-service | `GET /internal/events/{eventId}` | — | `EventInternalDto {id, initiatorId, state, participantLimit, requestModeration}`; 404, если события нет |
| request-service | `POST /internal/requests/confirmed-counts` | JSON-массив id событий | `{eventId: число подтверждённых заявок}` |

### Отказоустойчивость

Каждый вызов Feign-клиента выполняется через Resilience4j CircuitBreaker с fallback, 
сетевые ошибки повторяются (`feign.Retryer`, 3 попытки). Если зависимый сервис недоступен:

| Недоступен | Поведение |
|---|---|
| request-service | `confirmedRequests = 0` в событиях |
| analyzer | `rating = 0` в событиях, `GET /events/recommendations` отвечает `503` |
| collector | лайк отвечает `503`; просмотры и регистрации не ломают основной запрос, ошибка только логируется |
| user-service | инициатор события возвращается только с `id`; операции, где нужно убедиться в существовании пользователя (создание события, заявки, оценки), отвечают `503` |
| event-service | заявки и оценки отвечают `503` — без данных о событии их нельзя проверить |

Публичный API событий, категорий и подборок продолжает работать, даже когда запущен только event-service.

## Внешний API

- основной сервис: [ewm-main-service-spec.json](ewm-main-service-spec.json)
- сервис статистики: [ewm-stats-service-spec.json](ewm-stats-service-spec.json)
- рекомендации и лайки: Postman-коллекция [postman/feature.json](postman/feature.json)

Для рекомендательной системы добавлены эндпоинты event-service (заголовок `X-EWM-USER-ID` с id пользователя обязателен, иначе `400`):

| Метод и путь | Назначение |
|---|---|
| `GET /events/{id}` | событие; просмотр отправляется как действие `VIEW` |
| `GET /events/recommendations?maxResults=10` | рекомендованные события для пользователя |
| `PUT /events/{eventId}/like` | лайк; только при подтверждённой заявке на участие, иначе `400` |

Поле `rating` в событии заменило `views`. Вес действий: просмотр `0.4`, регистрация `0.8`, лайк `1.0`;
рейтинг события — сумма максимальных весов по пользователям. Сортировка `sort=VIEWS` и `sort=RATING` работает по рейтингу.
Заявка на участие (`POST /users/{userId}/requests`) отправляет действие `REGISTER`.

Все запросы выполняются через шлюз: `http://localhost:8080`.

## Запуск

```bash
mvn clean package
docker compose up -d --build
```

Или скриптом `run-services.sh` (тесты, сборка, запуск и ожидание готовности).