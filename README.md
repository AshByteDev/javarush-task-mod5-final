# Task Manager

REST API приложение на Spring Boot для управления задачами пользователей с JWT-аутентификацией, ролевым доступом, фильтрацией, статистикой, логированием и базовым мониторингом.

## Стек технологий

- Java 17
- Spring Boot 3.5.3 (Web, Data JPA, Security, Validation, Actuator)
- PostgreSQL 15 + Flyway
- JWT (`jjwt` 0.12.6)
- Logback + Micrometer
- JUnit 5, Mockito, MockMvc, H2 (для тестов)
- Maven, Docker, Docker Compose, GitHub Actions

## Структура проекта

- `config` — настройки Spring Security и фильтр логирования HTTP-запросов
- `controller` — REST-контроллеры (`/api/auth`, `/api/tasks`)
- `dto` — объекты запросов и ответов с валидацией
- `entity` — JPA-сущности `User`, `Task` и перечисления `Role`, `TaskStatus`
- `exception` — кастомные исключения и `GlobalExceptionHandler`
- `repository` — Spring Data JPA репозитории и `TaskSpecification` для фильтрации
- `security` — `JwtService`, фильтр JWT, `CustomUserDetailsService`, обработчики 401/403
- `service` — бизнес-логика аутентификации и работы с задачами
- `src/main/resources/db/migration` — SQL-миграции Flyway (`V1__init_schema.sql`, `V2__insert_test_data.sql`)

## Переменные окружения

Пример переменных окружения находится в файле `.env.example`. Перед запуском можно скопировать его в `.env` и при необходимости изменить значения:

```bash
cp .env.example .env
```

Основные переменные:
- `SERVER_PORT` — порт приложения (по умолчанию `8080`)
- `DB_NAME`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` — параметры подключения к PostgreSQL
- `JWT_SECRET` — секретный ключ в формате Base64 (минимум 32 байта)
- `JWT_EXPIRATION_MS` — время жизни JWT-токена в миллисекундах

## Запуск проекта

### Через Docker Compose

```bash
docker compose up --build
```

Приложение будет доступно по адресу `http://localhost:8080`. Flyway автоматически создаст таблицы и загрузит тестовые данные при первом запуске.

### Локально (IntelliJ IDEA / Maven)

1. Поднимите локальный PostgreSQL 15 и создайте базу `task_manager` (или задайте свои параметры в переменных окружения).
2. Запустите приложение из IntelliJ IDEA через класс `TaskManagerApplication` или командой:

```bash
mvn spring-boot:run
```

## Тестовые учётные записи

Миграция `V2__insert_test_data.sql` добавляет двух пользователей и несколько примеров задач:

| Логин | Пароль | Роль |
|---|---|---|
| `admin` | `admin123` | `ADMIN` |
| `student` | `student123` | `USER` |

## Основные эндпоинты API

### Аутентификация (открытые)
- `POST /api/auth/register` — регистрация нового пользователя (возвращает JWT)
- `POST /api/auth/login` — вход по логину и паролю (возвращает JWT)

Для остальных запросов к `/api/tasks/**` необходимо передавать заголовок:
`Authorization: Bearer <token>`

### Задачи
- `POST /api/tasks` — создать задачу
- `GET /api/tasks` — получить список задач с пагинацией и фильтрами (`status`, `deadlineFrom`, `deadlineTo`, `page`, `size`, `sort`). Обычный пользователь видит только свои задачи, `ADMIN` — все задачи.
- `GET /api/tasks/{id}` — получить задачу по ID (владелец или `ADMIN`)
- `PUT /api/tasks/{id}` — обновить задачу целиком (владелец или `ADMIN`)
- `PATCH /api/tasks/{id}/status` — изменить статус задачи (`TODO`, `IN_PROGRESS`, `DONE`)
- `DELETE /api/tasks/{id}` — удалить задачу (владелец или `ADMIN`)
- `GET /api/tasks/stats` — статистика по задачам текущего пользователя (всего, по статусам, завершено за последнюю неделю, просрочено)

## Мониторинг и логирование

- `GET /actuator/health` — доступен без авторизации
- `GET /actuator/info`, `GET /actuator/metrics` — доступны только пользователям с ролью `ADMIN`
- Пользовательские метрики Micrometer: `tasks.created`, `tasks.completed`
- Логи пишутся в консоль и в файл `logs/task-manager.log` с ротацией (настроено в `logback-spring.xml`). Каждый HTTP-запрос логируется с методом, URI, статусом и временем выполнения.

## Тестирование

Запуск всех unit- и интеграционных тестов (используется H2 в режиме совместимости с PostgreSQL и миграции Flyway, поэтому отдельный запущенный PostgreSQL для тестов не требуется):

```bash
mvn clean verify
```

---

Дементьев Дмитрий — Java University 61
