CREATE TABLE user_memories (
    id UUID PRIMARY KEY,
    owner_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    category VARCHAR(32) NOT NULL,
    title VARCHAR(140) NOT NULL,
    content VARCHAR(1200) NOT NULL,
    source VARCHAR(32) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    content_hash VARCHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_user_memories_owner_hash UNIQUE (owner_user_id, content_hash)
);

CREATE INDEX idx_user_memories_owner_enabled
    ON user_memories (owner_user_id, enabled, updated_at DESC);
