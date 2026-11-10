-- V2__indexes.sql
-- Indexes for frequent lookups (FK columns and common sort orders)

-- Academic data
CREATE INDEX idx_majors_faculty          ON majors(faculty_id);
CREATE INDEX idx_courses_faculty         ON courses(faculty_id);

-- Accounts and profiles
CREATE INDEX idx_profiles_major          ON profiles(major_id);
CREATE INDEX idx_profiles_cohort         ON profiles(cohort);
CREATE INDEX idx_verif_account_type      ON verification_codes(account_id, type);

-- Social relationships
-- (follows and blocks are already indexed by their PK on the first column)
CREATE INDEX idx_friendships_sender      ON friendships(sender_id, status);
CREATE INDEX idx_friendships_receiver    ON friendships(receiver_id, status);
CREATE INDEX idx_follows_following       ON follows(following_id);
CREATE INDEX idx_blocks_blocked          ON blocks(blocked_id);

-- Groups
CREATE INDEX idx_groups_course           ON study_groups(course_id);
CREATE INDEX idx_groups_major            ON study_groups(major_id);
CREATE INDEX idx_groups_created_by       ON study_groups(created_by);
CREATE INDEX idx_group_members_account   ON group_members(account_id, status);

-- Files and posts
CREATE INDEX idx_files_uploader          ON files(uploader_id);
CREATE INDEX idx_posts_author_created    ON posts(author_id, created_at DESC);
CREATE INDEX idx_posts_group_created     ON posts(group_id, created_at DESC);
CREATE INDEX idx_posts_course            ON posts(course_id);
CREATE INDEX idx_posts_original          ON posts(original_post_id);
CREATE INDEX idx_post_attachments_file   ON post_attachments(file_id);
CREATE INDEX idx_post_tags_tag           ON post_tags(tag_id);

-- Interactions
CREATE INDEX idx_comments_post_created   ON comments(post_id, created_at);
CREATE INDEX idx_comments_parent         ON comments(parent_id);
CREATE INDEX idx_comments_author         ON comments(author_id);
CREATE INDEX idx_post_likes_account      ON post_likes(account_id);

-- Messaging
CREATE INDEX idx_conv_members_account    ON conversation_members(account_id);
CREATE INDEX idx_messages_conv_created   ON messages(conversation_id, created_at DESC);
CREATE INDEX idx_messages_sender         ON messages(sender_id);

-- Notifications (list newest first, and count unread quickly)
CREATE INDEX idx_notif_recipient_created ON notifications(recipient_id, created_at DESC);
CREATE INDEX idx_notif_unread            ON notifications(recipient_id) WHERE is_read = FALSE;

-- Reports and admin
CREATE INDEX idx_reports_status_created  ON reports(status, created_at);
CREATE INDEX idx_reports_target          ON reports(target_type, target_id);
CREATE INDEX idx_admin_logs_admin        ON admin_logs(admin_id, created_at DESC);

-- Search history (latest keywords per user)
CREATE INDEX idx_search_account_created  ON search_histories(account_id, created_at DESC);