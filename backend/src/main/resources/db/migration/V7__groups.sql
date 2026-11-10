-- Member and request lists, member counts
CREATE INDEX IF NOT EXISTS ix_group_members_group_status ON group_members (group_id, status);

-- Group discovery, newest first
CREATE INDEX IF NOT EXISTS ix_study_groups_status_id ON study_groups (status, id DESC);

-- Decision 2: at most one OWNER per group
CREATE UNIQUE INDEX IF NOT EXISTS ux_group_members_one_owner ON group_members (group_id) WHERE role = 'OWNER';

-- Decision 1: private groups always require approval
UPDATE study_groups SET requires_approval = TRUE WHERE privacy = 'PRIVATE';

-- Skipped (already exist):
--  * group_members(account_id, status) -> V2 idx_group_members_account (my groups, "is this account a member?")
--  * group_members(group_id, account_id) -> V1 primary key
