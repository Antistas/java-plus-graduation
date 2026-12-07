-- Каждый сервис группы core хранит данные в своей базе внутри общего контейнера PostgreSQL.
-- Скрипт выполняется только при первом запуске контейнера (пустой том данных).
CREATE DATABASE ewm_users OWNER ewm;
CREATE DATABASE ewm_events OWNER ewm;
CREATE DATABASE ewm_requests OWNER ewm;
CREATE DATABASE ewm_ratings OWNER ewm;
CREATE DATABASE ewm_analyzer OWNER ewm;
