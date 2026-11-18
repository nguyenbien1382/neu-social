-- New notification types: being @mentioned, and having your answer chosen as the best one
ALTER TABLE notifications DROP CONSTRAINT IF EXISTS notifications_type_check;
ALTER TABLE notifications ADD CONSTRAINT notifications_type_check
    CHECK (type IN ('FRIEND_REQUEST','FRIEND_ACCEPTED','FOLLOW','LIKE','COMMENT','REPLY','SHARE',
                    'MESSAGE','GROUP','REPORT_RESULT','WARNING','MENTION','ANSWER_ACCEPTED'));

-- Grouped notifications ("A và 4 người khác đã thích..."): one unread row per recipient, type and target,
-- with every actor in notification_actors. actor_id stays the most recent actor; actor_count = how many.
ALTER TABLE notifications ADD COLUMN IF NOT EXISTS actor_count INT NOT NULL DEFAULT 1;

CREATE TABLE notification_actors (
    notification_id BIGINT    NOT NULL REFERENCES notifications(id) ON DELETE CASCADE,
    actor_id        BIGINT    NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (notification_id, actor_id)
);
CREATE INDEX ix_notification_actors_actor ON notification_actors (actor_id);

-- Finding the unread row to group into
CREATE INDEX IF NOT EXISTS ix_notif_group
    ON notifications (recipient_id, type, target_type, target_id) WHERE is_read = FALSE;

-- Notification settings: one row per type the user changed (no row = on)
CREATE TABLE notification_preferences (
    account_id BIGINT      NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    type       VARCHAR(30) NOT NULL,
    enabled    BOOLEAN     NOT NULL DEFAULT TRUE,
    PRIMARY KEY (account_id, type)
);
