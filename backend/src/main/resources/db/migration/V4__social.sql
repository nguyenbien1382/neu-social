-- Unique friendship per pair, whoever sent first.
-- Skip this line if V1 already has an equivalent index.
CREATE UNIQUE INDEX IF NOT EXISTS ux_friendships_pair
    ON friendships (LEAST(sender_id, receiver_id), GREATEST(sender_id, receiver_id));

-- Indexes for the request lists and counts
CREATE INDEX IF NOT EXISTS ix_friendships_receiver_status ON friendships (receiver_id, status);
CREATE INDEX IF NOT EXISTS ix_friendships_sender_status   ON friendships (sender_id, status);
CREATE INDEX IF NOT EXISTS ix_follows_following           ON follows (following_id);
CREATE INDEX IF NOT EXISTS ix_blocks_blocked              ON blocks (blocked_id);

-- Allow the new FRIEND_ACCEPTED type.
-- If Step 1 showed a different constraint name, use that name in DROP.
ALTER TABLE notifications DROP CONSTRAINT IF EXISTS notifications_type_check;
ALTER TABLE notifications ADD CONSTRAINT notifications_type_check CHECK (type IN
                                                                         ('FRIEND_REQUEST', 'FRIEND_ACCEPTED', 'FOLLOW', 'LIKE', 'COMMENT', 'REPLY',
                                                                          'SHARE', 'MESSAGE', 'GROUP', 'REPORT_RESULT'));
