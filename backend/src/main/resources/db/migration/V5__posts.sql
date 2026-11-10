-- Feed and profile lists read posts newest-first by author, group and status
-- (V2 only has (author_id, created_at) and (group_id, created_at); these order by id for keyset paging)
CREATE INDEX IF NOT EXISTS ix_posts_author_id ON posts (author_id, id DESC);
CREATE INDEX IF NOT EXISTS ix_posts_group_id  ON posts (group_id, id DESC) WHERE group_id IS NOT NULL;
CREATE INDEX IF NOT EXISTS ix_posts_status_id ON posts (status, id DESC);

-- Skipped: post_attachments(file_id) and post_tags(tag_id) already exist in V2
-- as idx_post_attachments_file and idx_post_tags_tag.

-- More tags (V3 already seeded 12; ON CONFLICT ignores the duplicates)
INSERT INTO tags (name) VALUES
    ('Hỏi đáp'), ('Tài liệu'), ('Bài tập'), ('Thi cử'), ('Lập trình'),
    ('Cơ sở dữ liệu'), ('Hệ thống thông tin'), ('Thực tập'), ('Việc làm'), ('Nhóm học tập')
ON CONFLICT (name) DO NOTHING;
