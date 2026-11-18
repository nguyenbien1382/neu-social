-- Editing a sent text message
ALTER TABLE messages ADD COLUMN IF NOT EXISTS edited_at TIMESTAMP;

-- An admin hid the message after a report: everyone sees a placeholder instead
ALTER TABLE messages ADD COLUMN IF NOT EXISTS hidden_at TIMESTAMP;

-- Message requests: a direct chat started by someone who is not your friend waits in "Tin nhắn chờ"
-- until you accept it or reply. Only the recipient's row is flagged.
ALTER TABLE conversation_members ADD COLUMN IF NOT EXISTS request_pending BOOLEAN NOT NULL DEFAULT FALSE;

-- Searching inside a conversation (accent-insensitive, like the other searches)
CREATE INDEX IF NOT EXISTS ix_messages_content_trgm ON messages USING gin (norm_text(content) gin_trgm_ops);
