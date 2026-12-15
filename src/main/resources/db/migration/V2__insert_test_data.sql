-- Тестовые пользователи:
-- admin / admin123 (роль ADMIN)
-- student / student123 (роль USER)
INSERT INTO users (username, email, password, role, created_at)
VALUES
    ('admin', 'admin@example.com', '$2a$10$LlO.aP00KFyQ6VfSNeovreIpCYM12oj1ovmzl7iVKGoHy.7sXDpsu', 'ADMIN', CURRENT_TIMESTAMP),
    ('student', 'student@example.com', '$2a$10$YkPACkoe9GtYcxH/IRM63.sp.hbMSg9HAmRXAHr2uosE58tRXpqRS', 'USER', CURRENT_TIMESTAMP);

INSERT INTO tasks (title, description, deadline, status, created_at, updated_at, user_id)
VALUES
    (
        'Настроить проект Spring Boot',
        'Создать базовую структуру проекта, подключить PostgreSQL и Flyway',
        TIMESTAMP '2026-12-20 18:00:00',
        'DONE',
        CURRENT_TIMESTAMP,
        CURRENT_TIMESTAMP,
        (SELECT id FROM users WHERE username = 'student')
    ),
    (
        'Реализовать JWT-аутентификацию',
        'Добавить регистрацию, вход и фильтр проверки токенов',
        TIMESTAMP '2026-12-28 20:00:00',
        'IN_PROGRESS',
        CURRENT_TIMESTAMP,
        CURRENT_TIMESTAMP,
        (SELECT id FROM users WHERE username = 'student')
    ),
    (
        'Написать тесты для сервиса задач',
        'Покрыть основные сценарии unit-тестами и интеграционными тестами',
        TIMESTAMP '2026-12-30 18:00:00',
        'TODO',
        CURRENT_TIMESTAMP,
        CURRENT_TIMESTAMP,
        (SELECT id FROM users WHERE username = 'student')
    ),
    (
        'Проверить права доступа администратора',
        'Убедиться, что эндпоинты Actuator закрыты для обычных пользователей',
        TIMESTAMP '2026-12-29 12:00:00',
        'TODO',
        CURRENT_TIMESTAMP,
        CURRENT_TIMESTAMP,
        (SELECT id FROM users WHERE username = 'admin')
    );
