# Explore With Me

Приложение-афиша: пользователи публикуют события, подают заявки на участие, оценивают события,
администраторы модерируют события и собирают подборки. Проект разбит на микросервисы
на базе Spring Cloud (Eureka, Config Server, Gateway, OpenFeign, Resilience4j).

## Архитектура

```mermaid
flowchart LR
    client([Клиент]) -->|:8080| gateway[gateway-server]
    gateway --> user[user-service]
    gateway --> event[event-service]
    gateway --> request[request-service]
    gateway --> rating[rating-service]

    event -. Feign .-> user
    event -. Feign .-> request
    event -. Feign .-> rating
    event -. StatsClient .-> stats[stats-server]
    request -. Feign .-> user
    request -. Feign .-> event
    rating -. Feign .-> user
    rating -. Feign .-> event

    user --> db[(ewm-db: ewm_users)]
    event --> db2[(ewm-db: ewm_events)]
    request --> db3[(ewm-db: ewm_requests)]
    rating --> db4[(ewm-db: ewm_ratings)]
    stats --> sdb[(stats-db)]
```

Все сервисы регистрируются в **discovery-server** (Eureka, порт `8761`) и получают настройки
из **config-server**. Порты всех сервисов, кроме Eureka и шлюза, случайные: адреса берутся из реестра.

| Модуль | Назначение | Внешние пути (через шлюз) |
|---|---|---|
| `infra/discovery-server` | Eureka, порт 8761 | — |
| `infra/config-server` | централизованная конфигурация (профиль `native`) | — |
| `infra/gateway-server` | API-шлюз, единая точка входа, порт 8080 | все ниже |
| `core/user-service` | администрирование пользователей | `/admin/users/**` |
| `core/event-service` | события, категории, подборки | `/events/**`, `/categories/**`, `/compilations/**`, `/admin/events/**`, `/admin/categories/**`, `/admin/compilations/**`, `/users/{userId}/events/**` (кроме заявок) |
| `core/request-service` | заявки на участие | `/users/{userId}/requests/**`, `/users/{userId}/events/{eventId}/requests` |
| `core/rating-service` | доп. функциональность: лайки и дизлайки | `/user/{userId}/event/{eventId}/like`, `/user/{userId}/event/{eventId}/dislike` |
| `core/interaction-api` | общий контракт: Feign-клиенты, внутренние DTO, исключения, обработчик ошибок | — |
| `stats/stats-server` | сервис статистики просмотров | — |
| `stats/stats-client`, `stats/stats-dto` | клиент и DTO статистики | — |

### Хранение данных

Сервисы core используют один контейнер PostgreSQL `ewm-db`, но у каждого своя база:
`ewm_users`, `ewm_events`, `ewm_requests`, `ewm_ratings`. Базы создаёт скрипт
`infra/ewm-db/init-databases.sql`, таблицы — `schema.sql` в ресурсах каждого сервиса.
Связи между данными разных сервисов хранятся только как идентификаторы (`initiator_id`,
`event_id`, `requester_id`, `user_id`) без внешних ключей. Статистика хранится в отдельном
контейнере `stats-db`.

Каскадное удаление между базами не выполняется: при удалении пользователя его события,
заявки и оценки в других сервисах остаются.

### Где лежат настройки

| Файл | Что настраивает |
|---|---|
| `<модуль>/src/main/resources/application.yaml` | только имя приложения, адрес Eureka и подключение к config-server |
| `infra/config-server/src/main/resources/application.yaml` | сам config-server и `search-locations` |
| `infra/config-server/src/main/resources/config/core/application.yaml` | общие настройки сервисов core: Feign, Resilience4j, JPA, кэш балансировщика |
| `infra/config-server/src/main/resources/config/core/<сервис>/application.yaml` | порт и база данных конкретного сервиса |
| `infra/config-server/src/main/resources/config/stats/stats-server/application.yaml` | stats-server |
| `infra/config-server/src/main/resources/config/infra/gateway-server/application.yaml` | шлюз и маршруты |

## Внутренний API

Используется только для взаимодействия сервисов через OpenFeign (адреса — из Eureka),
шлюз пути `/internal/**` наружу не публикует. Контракт описан интерфейсами
`UserClient`, `EventClient`, `RequestClient`, `RatingClient` в модуле `core/interaction-api`
(пакет `ru.practicum.ewm.api.client`); контроллеры сервисов-владельцев реализуют эти же интерфейсы.

| Сервис | Метод и путь | Тело / параметры | Ответ |
|---|---|---|---|
| user-service | `GET /internal/users/{userId}` | — | `UserShortDto {id, name}`; 404, если пользователя нет |
| user-service | `GET /internal/users?ids=1&ids=2` | список id | `List<UserShortDto>` (несуществующие id пропускаются) |
| event-service | `GET /internal/events/{eventId}` | — | `EventInternalDto {id, initiatorId, state, participantLimit, requestModeration}`; 404, если события нет |
| request-service | `POST /internal/requests/confirmed-counts` | JSON-массив id событий | `{eventId: число подтверждённых заявок}` |
| rating-service | `POST /internal/ratings/sums` | JSON-массив id событий | `{eventId: рейтинг (лайки − дизлайки)}` |

Пакетные методы принимают сразу все id страницы, поэтому число межсервисных запросов
на один внешний запрос фиксировано (нет проблемы N+1). Ошибки 400/404/409 другого сервиса
передаются клиенту с тем же кодом (`FeignErrorDecoder`).

### Отказоустойчивость

Каждый вызов Feign-клиента выполняется через Resilience4j CircuitBreaker с fallback,
сетевые ошибки повторяются (`feign.Retryer`, 3 попытки). Если зависимый сервис недоступен:

| Недоступен | Поведение |
|---|---|
| request-service | `confirmedRequests = 0` в событиях |
| rating-service | `rating = 0` в событиях |
| user-service | инициатор события возвращается только с `id`; операции, где нужно убедиться в существовании пользователя (создание события, заявки, оценки), отвечают `503` |
| stats-server | `views = 0` |
| event-service | заявки и оценки отвечают `503` — без данных о событии их нельзя проверить |

Публичный API событий, категорий и подборок продолжает работать, даже когда запущен только event-service.

## Внешний API

- основной сервис: [ewm-main-service-spec.json](ewm-main-service-spec.json)
- сервис статистики: [ewm-stats-service-spec.json](ewm-stats-service-spec.json)
- дополнительная функциональность (лайки): Postman-коллекция [postman/feature.json](postman/feature.json)

Все запросы выполняются через шлюз: `http://localhost:8080`.

## Запуск

```bash
mvn clean package
docker compose up -d --build
```

Или скриптом `run-services.sh` (тесты, сборка, запуск и ожидание готовности).
При переходе со старой версии проекта, где была одна база `ewm`, том `ewm-core-db-data`
создаётся заново, поэтому init-скрипт отработает автоматически.

## Групповой проект

Групповой проект Explore with me

Авторы:
Георгий Перевалов
Рустам Икрамов
Владислав Кичатов
Иван Горбик

![DB Schema](docs/ewm.png)

https://dbdiagram.io/d/ewm-6a6c6ff6c3a90dd98df8527e