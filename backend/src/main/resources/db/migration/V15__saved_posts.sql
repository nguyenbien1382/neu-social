-- Posts a user bookmarked ("Lưu bài viết")
CREATE TABLE saved_posts (
    account_id  BIGINT    NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    post_id     BIGINT    NOT NULL REFERENCES posts(id) ON DELETE CASCADE,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (account_id, post_id)
);

-- "Saved" and "Liked" feeds: one account's rows, newest first
CREATE INDEX ix_saved_posts_account_time ON saved_posts (account_id, created_at DESC, post_id DESC);
CREATE INDEX ix_post_likes_account_time  ON post_likes  (account_id, created_at DESC, post_id DESC);
