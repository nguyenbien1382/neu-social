-- Temporary suspension: a LOCKED account with locked_until set is unlocked automatically after that time.
ALTER TABLE accounts ADD COLUMN IF NOT EXISTS locked_until TIMESTAMP;

-- Deleted accounts are kept (their id is still referenced by old messages, reports, admin logs...)
-- but anonymised, and can never log in again.
ALTER TABLE accounts DROP CONSTRAINT IF EXISTS accounts_status_check;
ALTER TABLE accounts ADD CONSTRAINT accounts_status_check CHECK (status IN ('INACTIVE','ACTIVE','LOCKED','DELETED'));
