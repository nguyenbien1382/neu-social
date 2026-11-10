-- Comment lists page by id (keyset), so these order by id.
-- V2 only has (post_id, created_at) and (parent_id).

-- Level-1 comments of a post
CREATE INDEX IF NOT EXISTS ix_comments_post_top ON comments (post_id, id) WHERE parent_id IS NULL;

-- Replies of a comment
CREATE INDEX IF NOT EXISTS ix_comments_parent_id ON comments (parent_id, id) WHERE parent_id IS NOT NULL;

-- Skipped (already exist):
--  * comments.updated_at          -> V1 comments table (UC06 "đã chỉnh sửa")
--  * post_likes(account_id)       -> V2 idx_post_likes_account
--  * posts(original_post_id)      -> V2 idx_posts_original (full index; also serves the share-count lookup)
