-- Warnings to users get their own notification type (decision 4)
ALTER TABLE notifications DROP CONSTRAINT IF EXISTS notifications_type_check;
ALTER TABLE notifications ADD CONSTRAINT notifications_type_check
    CHECK (type IN ('FRIEND_REQUEST','FRIEND_ACCEPTED','FOLLOW','LIKE','COMMENT','REPLY','SHARE',
                    'MESSAGE','GROUP','REPORT_RESULT','WARNING'));

-- One pending report per reporter and target (decision 3)
CREATE UNIQUE INDEX IF NOT EXISTS uq_reports_pending
    ON reports (reporter_id, target_type, target_id) WHERE status = 'PENDING';

-- "Which actions came from this report?"
CREATE INDEX IF NOT EXISTS ix_admin_logs_report ON admin_logs (report_id) WHERE report_id IS NOT NULL;
