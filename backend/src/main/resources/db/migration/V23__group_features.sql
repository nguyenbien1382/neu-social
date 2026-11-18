-- Moderators (co-admins): manage members, requests, posts, announcements and deadlines
ALTER TABLE group_members DROP CONSTRAINT IF EXISTS group_members_role_check;
ALTER TABLE group_members ADD CONSTRAINT group_members_role_check CHECK (role IN ('OWNER','MODERATOR','MEMBER'));

-- Invitations from members to their friends
CREATE TABLE group_invites (
    group_id   BIGINT    NOT NULL REFERENCES study_groups(id) ON DELETE CASCADE,
    invitee_id BIGINT    NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    inviter_id BIGINT    NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (group_id, invitee_id)
);
CREATE INDEX ix_group_invites_invitee ON group_invites (invitee_id, created_at DESC);

-- Banned people cannot join, ask to join or be invited again until they are unbanned
CREATE TABLE group_bans (
    group_id   BIGINT       NOT NULL REFERENCES study_groups(id) ON DELETE CASCADE,
    account_id BIGINT       NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    banned_by  BIGINT       REFERENCES accounts(id) ON DELETE SET NULL,
    reason     VARCHAR(500),
    created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (group_id, account_id)
);

-- Pinned announcements: group posts pinned by the owner or a moderator
ALTER TABLE posts ADD COLUMN IF NOT EXISTS pinned_at TIMESTAMP;
CREATE INDEX IF NOT EXISTS ix_posts_group_pinned ON posts (group_id, pinned_at DESC) WHERE pinned_at IS NOT NULL;

-- Deadlines (assignments, exams...) shown to the group's members
CREATE TABLE group_deadlines (
    id          BIGSERIAL    PRIMARY KEY,
    group_id    BIGINT       NOT NULL REFERENCES study_groups(id) ON DELETE CASCADE,
    title       VARCHAR(200) NOT NULL,
    description VARCHAR(2000),
    due_at      TIMESTAMP    NOT NULL,
    created_by  BIGINT       NOT NULL REFERENCES accounts(id),
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX ix_group_deadlines_group_due ON group_deadlines (group_id, due_at);

-- Polls attached to a post
CREATE TABLE polls (
    id              BIGSERIAL PRIMARY KEY,
    post_id         BIGINT    NOT NULL UNIQUE REFERENCES posts(id) ON DELETE CASCADE,
    multiple_choice BOOLEAN   NOT NULL DEFAULT FALSE,
    closes_at       TIMESTAMP
);

CREATE TABLE poll_options (
    id       BIGSERIAL    PRIMARY KEY,
    poll_id  BIGINT       NOT NULL REFERENCES polls(id) ON DELETE CASCADE,
    text     VARCHAR(200) NOT NULL,
    position SMALLINT     NOT NULL
);
CREATE INDEX ix_poll_options_poll ON poll_options (poll_id, position);

CREATE TABLE poll_votes (
    option_id  BIGINT    NOT NULL REFERENCES poll_options(id) ON DELETE CASCADE,
    account_id BIGINT    NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    poll_id    BIGINT    NOT NULL REFERENCES polls(id) ON DELETE CASCADE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (option_id, account_id)
);
CREATE INDEX ix_poll_votes_poll_account ON poll_votes (poll_id, account_id);
