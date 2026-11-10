-- Reply, forward, recall (for everyone) and pin live on the message itself
ALTER TABLE messages
    ADD COLUMN IF NOT EXISTS reply_to_id  BIGINT    REFERENCES messages(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS is_forwarded BOOLEAN   NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS recalled_at  TIMESTAMP,
    ADD COLUMN IF NOT EXISTS pinned_at    TIMESTAMP,
    ADD COLUMN IF NOT EXISTS pinned_by    BIGINT    REFERENCES accounts(id) ON DELETE SET NULL;

CREATE INDEX IF NOT EXISTS ix_messages_pinned
    ON messages (conversation_id, pinned_at DESC) WHERE pinned_at IS NOT NULL;

-- One reaction per person per message; choosing another emoji replaces it
CREATE TABLE IF NOT EXISTS message_reactions (
    message_id BIGINT      NOT NULL REFERENCES messages(id) ON DELETE CASCADE,
    account_id BIGINT      NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    emoji      VARCHAR(16) NOT NULL,
    created_at TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (message_id, account_id)
);

-- "Delete for me": the message stays for everyone else
CREATE TABLE IF NOT EXISTS message_hidden (
    message_id BIGINT    NOT NULL REFERENCES messages(id) ON DELETE CASCADE,
    account_id BIGINT    NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (message_id, account_id)
);
CREATE INDEX IF NOT EXISTS ix_message_hidden_account ON message_hidden (account_id, message_id);
