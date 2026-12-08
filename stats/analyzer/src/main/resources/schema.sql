-- Последний (максимальный) вес действий пользователя с мероприятием.
-- Пользователь и мероприятие хранятся в других сервисах, поэтому только их id без внешних ключей
CREATE TABLE IF NOT EXISTS user_interactions (
    user_id BIGINT NOT NULL,
    event_id BIGINT NOT NULL,
    weight DOUBLE PRECISION NOT NULL,
    -- Время последнего действия: по нему выбираются недавние взаимодействия
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,

    PRIMARY KEY (user_id, event_id)
);

CREATE INDEX IF NOT EXISTS idx_user_interactions_event_id
    ON user_interactions (event_id);

-- Коэффициент сходства пары мероприятий. Пара хранится один раз: event_a < event_b
CREATE TABLE IF NOT EXISTS event_similarities (
    event_a BIGINT NOT NULL,
    event_b BIGINT NOT NULL,
    score DOUBLE PRECISION NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,

    PRIMARY KEY (event_a, event_b),
    CONSTRAINT chk_event_similarities_order CHECK (event_a < event_b)
);

CREATE INDEX IF NOT EXISTS idx_event_similarities_event_b
    ON event_similarities (event_b);
