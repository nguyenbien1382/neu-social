-- Sort the conversation list without scanning messages
ALTER TABLE conversations ADD COLUMN IF NOT EXISTS last_message_at TIMESTAMP;
CREATE INDEX IF NOT EXISTS ix_conversations_last_message ON conversations (last_message_at DESC);

-- Message history is paged by id
CREATE INDEX IF NOT EXISTS ix_messages_conv_id ON messages (conversation_id, id DESC);
