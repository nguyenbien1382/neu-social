-- Course pages: students follow courses, and public posts tagged with a followed course reach their feed.
CREATE TABLE course_follows (
    account_id BIGINT    NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    course_id  BIGINT    NOT NULL REFERENCES courses(id) ON DELETE CASCADE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (account_id, course_id)
);
CREATE INDEX ix_course_follows_course ON course_follows (course_id);

-- Course pages list a course's posts newest first
CREATE INDEX IF NOT EXISTS ix_posts_course_id ON posts (course_id, id DESC) WHERE course_id IS NOT NULL;

-- Q&A: the author of a QUESTION picks the best answer. A question counts as solved while that comment is VISIBLE.
ALTER TABLE posts ADD COLUMN IF NOT EXISTS accepted_comment_id BIGINT REFERENCES comments(id) ON DELETE SET NULL;
CREATE INDEX IF NOT EXISTS ix_posts_questions ON posts (id DESC) WHERE post_type = 'QUESTION';
