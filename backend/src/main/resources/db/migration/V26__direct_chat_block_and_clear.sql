-- Direct chat per-member clear ("Xóa đoạn chat phía tôi"):
-- messages with id <= cleared_message_id are hidden for that member while the peer keeps their history.
ALTER TABLE conversation_members ADD COLUMN IF NOT EXISTS cleared_at TIMESTAMP;
ALTER TABLE conversation_members ADD COLUMN IF NOT EXISTS cleared_message_id BIGINT;

-- Message-only blocks ("Chặn tin nhắn"): blocks 1-1 chat only, without affecting profile, posts, or friendship.
CREATE TABLE IF NOT EXISTS chat_blocks (
    blocker_id BIGINT NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    blocked_id BIGINT NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (blocker_id, blocked_id),
    CHECK (blocker_id <> blocked_id)
);

CREATE INDEX IF NOT EXISTS ix_chat_blocks_blocked ON chat_blocks (blocked_id);
