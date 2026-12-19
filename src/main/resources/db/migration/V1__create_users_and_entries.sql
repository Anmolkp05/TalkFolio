-- V1: first version of the TalkFolio schema.
-- Flyway runs each V<number>__*.sql file once, in order, and remembers it.

CREATE TABLE users (
    id          BIGSERIAL PRIMARY KEY,
    username    VARCHAR(40)  NOT NULL UNIQUE,   -- used in the public URL: /u/anmol
    name        VARCHAR(100) NOT NULL,
    headline    VARCHAR(200),                   -- "B.Tech CSE student", "Video editor"
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE entries (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    type        VARCHAR(20)  NOT NULL,          -- PROJECT, ACHIEVEMENT, LEARNING, TASK
    title       VARCHAR(200) NOT NULL,
    description TEXT,
    link        VARCHAR(500),
    tags        TEXT[]       NOT NULL DEFAULT '{}',   -- Postgres array: {java,spring}
    status      VARCHAR(20),                    -- only for tasks: TODO, IN_PROGRESS, DONE
    is_public   BOOLEAN      NOT NULL DEFAULT false,
    entry_date  DATE         NOT NULL DEFAULT CURRENT_DATE,
    extra       JSONB        NOT NULL DEFAULT '{}',   -- profession-specific fields
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Most queries are "entries of user X, maybe of type Y, newest first"
CREATE INDEX idx_entries_user_type_date ON entries (user_id, type, entry_date DESC);
