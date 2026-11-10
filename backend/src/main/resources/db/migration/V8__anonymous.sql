-- Anonymous posts and comments inside groups.
-- The author is still stored (for edit/delete and moderation); the API just never exposes it.
ALTER TABLE posts    ADD COLUMN IF NOT EXISTS is_anonymous BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE comments ADD COLUMN IF NOT EXISTS is_anonymous BOOLEAN NOT NULL DEFAULT FALSE;

-- A post can only be anonymous inside a group.
-- (Comments can't be checked here because the group lives on the post; CommentService enforces it.)
ALTER TABLE posts ADD CONSTRAINT ck_posts_anonymous_in_group
    CHECK (NOT is_anonymous OR group_id IS NOT NULL);
