-- Harness de provedores: ledger duravel de cota por provedor+modelo+dia,
-- provedor que realmente respondeu em cada geracao e flag de projeto
-- sensivel (forca provedores que nao treinam com os dados).
CREATE TABLE provider_quota_ledger (
    provider_id VARCHAR(32) NOT NULL,
    model_id VARCHAR(160) NOT NULL,
    day_utc DATE NOT NULL,
    requests BIGINT NOT NULL DEFAULT 0,
    prompt_tokens BIGINT NOT NULL DEFAULT 0,
    completion_tokens BIGINT NOT NULL DEFAULT 0,
    failures BIGINT NOT NULL DEFAULT 0,
    last_used_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_provider_quota_ledger PRIMARY KEY (provider_id, model_id, day_utc),
    CONSTRAINT chk_provider_quota_ledger_non_negative CHECK (
        requests >= 0 AND prompt_tokens >= 0 AND completion_tokens >= 0 AND failures >= 0
    )
);

CREATE INDEX idx_provider_quota_ledger_day
    ON provider_quota_ledger (day_utc DESC, provider_id);

ALTER TABLE generations
    ADD COLUMN provider_id VARCHAR(32);

ALTER TABLE projects
    ADD COLUMN sensitive BOOLEAN NOT NULL DEFAULT FALSE;
