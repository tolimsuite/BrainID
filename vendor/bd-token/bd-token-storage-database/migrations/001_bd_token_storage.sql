CREATE TABLE IF NOT EXISTS bd_token_storage (
    key         VARCHAR(512) PRIMARY KEY,
    value       TEXT NOT NULL,
    expire_at   TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_bd_token_storage_expire_at
    ON bd_token_storage (expire_at)
    WHERE expire_at IS NOT NULL;

COMMENT ON TABLE bd_token_storage IS 'Bd-Token 通用 KV 存储';
COMMENT ON COLUMN bd_token_storage.key IS '逻辑键（含 bd: 前缀）';
COMMENT ON COLUMN bd_token_storage.expire_at IS '过期时刻，NULL 表示永不过期';
