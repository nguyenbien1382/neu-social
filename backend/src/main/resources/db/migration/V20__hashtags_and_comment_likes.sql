-- #hashtags written in a post's text, lower-cased, one row per distinct tag. Rewritten on every edit.
CREATE TABLE post_hashtags (
    post_id BIGINT       NOT NULL REFERENCES posts(id) ON DELETE CASCADE,
    tag     VARCHAR(100) NOT NULL,
    PRIMARY KEY (post_id, tag)
);
CREATE INDEX ix_post_hashtags_tag ON post_hashtags (tag, post_id DESC);

-- Likes on comments
CREATE TABLE comment_likes (
    comment_id BIGINT    NOT NULL REFERENCES comments(id) ON DELETE CASCADE,
    account_id BIGINT    NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (comment_id, account_id)
);
CREATE INDEX ix_comment_likes_account ON comment_likes (account_id);
