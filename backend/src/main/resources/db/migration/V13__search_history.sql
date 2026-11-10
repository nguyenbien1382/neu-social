-- UC07: keywords a user searched for, newest first, at most 20 per user (trimmed by SearchHistoryService)
CREATE TABLE IF NOT EXISTS search_histories (
    id          BIGSERIAL    PRIMARY KEY,
    account_id  BIGINT       NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    keyword     VARCHAR(255) NOT NULL,
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS ix_search_histories_account_id ON search_histories (account_id, id DESC);
