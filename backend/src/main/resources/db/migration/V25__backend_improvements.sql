-- V25__backend_improvements.sql
-- Security, data integrity, concurrency, and index improvements

-- 1. Token revocation & OTP attempt tracking
ALTER TABLE accounts ADD COLUMN IF NOT EXISTS token_version INT NOT NULL DEFAULT 0;
ALTER TABLE verification_codes ADD COLUMN IF NOT EXISTS attempts INT NOT NULL DEFAULT 0;

-- 2. Immutable report snapshot & optimistic locking
ALTER TABLE reports ADD COLUMN IF NOT EXISTS target_preview VARCHAR(500);
ALTER TABLE reports ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;

-- 3. Public avatar flag so non-avatar images require signed URLs
ALTER TABLE files ADD COLUMN IF NOT EXISTS public_asset BOOLEAN NOT NULL DEFAULT FALSE;
CREATE UNIQUE INDEX IF NOT EXISTS uq_files_storage_path ON files (storage_path);
UPDATE files f
SET public_asset = TRUE
WHERE EXISTS (SELECT 1 FROM profiles p WHERE p.avatar_url = '/uploads/' || f.storage_path)
   OR EXISTS (SELECT 1 FROM study_groups g WHERE g.avatar_url = '/uploads/' || f.storage_path)
   OR EXISTS (SELECT 1 FROM conversations c WHERE c.avatar_url = '/uploads/' || f.storage_path);

-- 4. Track cascade-hidden replies separately from independently hidden comments
ALTER TABLE comments ADD COLUMN IF NOT EXISTS cascade_hidden BOOLEAN NOT NULL DEFAULT FALSE;

-- 5. Exact message-id read cursor for chat unread counts
ALTER TABLE conversation_members
    ADD COLUMN IF NOT EXISTS last_read_message_id BIGINT REFERENCES messages(id) ON DELETE SET NULL;
UPDATE conversation_members cm
SET last_read_message_id = (
    SELECT MAX(m.id)
    FROM messages m
    WHERE m.conversation_id = cm.conversation_id
      AND cm.last_read_at IS NOT NULL
      AND m.created_at <= cm.last_read_at
)
WHERE cm.last_read_at IS NOT NULL AND cm.last_read_message_id IS NULL;

-- 6. Strictly monotonic cursor ids for saved_posts and post_likes (eliminates timestamp ties)
ALTER TABLE saved_posts ADD COLUMN IF NOT EXISTS id BIGSERIAL;
ALTER TABLE post_likes  ADD COLUMN IF NOT EXISTS id BIGSERIAL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_saved_posts_id ON saved_posts (id);
CREATE UNIQUE INDEX IF NOT EXISTS uq_post_likes_id  ON post_likes  (id);
CREATE INDEX IF NOT EXISTS ix_saved_posts_account_id ON saved_posts (account_id, id DESC);
CREATE INDEX IF NOT EXISTS ix_post_likes_account_id  ON post_likes  (account_id, id DESC);

-- 7. Catalog data integrity: case-insensitive tag uniqueness & RESTRICT on post_tags.tag_id
CREATE UNIQUE INDEX IF NOT EXISTS uq_tags_name_lower ON tags (lower(name));
ALTER TABLE post_tags DROP CONSTRAINT IF EXISTS post_tags_tag_id_fkey;
ALTER TABLE post_tags ADD CONSTRAINT post_tags_tag_id_fkey
    FOREIGN KEY (tag_id) REFERENCES tags(id) ON DELETE RESTRICT;

-- 8. Missing indexes for frequent queries
CREATE INDEX IF NOT EXISTS ix_messages_file_id
    ON messages (file_id) WHERE file_id IS NOT NULL;
CREATE INDEX IF NOT EXISTS ix_notifications_target
    ON notifications (target_type, target_id) WHERE target_type IS NOT NULL;
CREATE INDEX IF NOT EXISTS ix_profiles_student_code_lower
    ON profiles (lower(student_code)) WHERE student_code IS NOT NULL;
CREATE INDEX IF NOT EXISTS ix_posts_visible_created
    ON posts (created_at DESC) WHERE status = 'VISIBLE';
CREATE INDEX IF NOT EXISTS ix_accounts_locked_until
    ON accounts (locked_until) WHERE status = 'LOCKED' AND locked_until IS NOT NULL;

-- 9. Drop duplicate/redundant indexes created in earlier migrations
DROP INDEX IF EXISTS ux_friendships_pair;
DROP INDEX IF EXISTS ix_friendships_receiver_status;
DROP INDEX IF EXISTS ix_friendships_sender_status;
DROP INDEX IF EXISTS ix_follows_following;
DROP INDEX IF EXISTS ix_blocks_blocked;
DROP INDEX IF EXISTS idx_posts_course;
DROP INDEX IF EXISTS idx_post_likes_account;
