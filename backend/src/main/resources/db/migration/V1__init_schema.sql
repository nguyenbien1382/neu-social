-- V1__init_schema.sql
-- NEU student social network: 25 tables (thesis section 3.3.3)

CREATE EXTENSION IF NOT EXISTS unaccent;
CREATE EXTENSION IF NOT EXISTS pg_trgm;

-- =========================================================
-- 1. Academic reference data
-- =========================================================

CREATE TABLE faculties (
                           id          BIGSERIAL PRIMARY KEY,
                           code        VARCHAR(20)  NOT NULL UNIQUE,
                           name        VARCHAR(150) NOT NULL,
                           created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE majors (
                        id          BIGSERIAL PRIMARY KEY,
                        faculty_id  BIGINT       NOT NULL REFERENCES faculties(id),
                        code        VARCHAR(20)  NOT NULL UNIQUE,
                        name        VARCHAR(150) NOT NULL,
                        created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE courses (
                         id          BIGSERIAL PRIMARY KEY,
                         code        VARCHAR(20)  NOT NULL UNIQUE,
                         name        VARCHAR(200) NOT NULL,
                         faculty_id  BIGINT       NOT NULL REFERENCES faculties(id),
                         credits     SMALLINT     NOT NULL CHECK (credits > 0),
                         created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE tags (
                      id          BIGSERIAL PRIMARY KEY,
                      name        VARCHAR(50)  NOT NULL UNIQUE,
                      created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- =========================================================
-- 2. Accounts, profiles, verification
-- =========================================================

CREATE TABLE accounts (
                          id            BIGSERIAL PRIMARY KEY,
                          email         VARCHAR(255) NOT NULL UNIQUE,
                          password_hash VARCHAR(255) NOT NULL,
                          role          VARCHAR(20)  NOT NULL DEFAULT 'USER'
                              CHECK (role IN ('USER','ADMIN')),
                          status        VARCHAR(20)  NOT NULL DEFAULT 'INACTIVE'
                              CHECK (status IN ('INACTIVE','ACTIVE','LOCKED')),
                          created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
                          updated_at    TIMESTAMP
);

CREATE TABLE profiles (
                          account_id   BIGINT PRIMARY KEY REFERENCES accounts(id) ON DELETE CASCADE,
                          full_name    VARCHAR(100) NOT NULL,
                          student_code VARCHAR(20)  UNIQUE,
                          avatar_url   VARCHAR(500),
                          bio          VARCHAR(500),
                          major_id     BIGINT REFERENCES majors(id),
                          class_name   VARCHAR(50),
                          cohort       SMALLINT,
                          visibility   VARCHAR(20)  NOT NULL DEFAULT 'PUBLIC'
                              CHECK (visibility IN ('PUBLIC','FRIENDS','PRIVATE')),
                          updated_at   TIMESTAMP
);

CREATE TABLE verification_codes (
                                    id          BIGSERIAL PRIMARY KEY,
                                    account_id  BIGINT       NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
                                    code_hash   VARCHAR(255) NOT NULL,
                                    type        VARCHAR(20)  NOT NULL
                                        CHECK (type IN ('ACTIVATION','RESET_PASSWORD')),
                                    expires_at  TIMESTAMP    NOT NULL,
                                    status      VARCHAR(20)  NOT NULL DEFAULT 'UNUSED'
                                        CHECK (status IN ('UNUSED','USED')),
                                    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- =========================================================
-- 3. Social relationships
-- =========================================================

CREATE TABLE friendships (
                             id          BIGSERIAL PRIMARY KEY,
                             sender_id   BIGINT      NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
                             receiver_id BIGINT      NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
                             status      VARCHAR(20) NOT NULL DEFAULT 'PENDING'
                                 CHECK (status IN ('PENDING','ACCEPTED')),
                             created_at  TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
                             accepted_at TIMESTAMP,
                             CHECK (sender_id <> receiver_id)
);

-- One record per pair of users, no matter who sent the request first
CREATE UNIQUE INDEX uq_friendship_pair
    ON friendships (LEAST(sender_id, receiver_id), GREATEST(sender_id, receiver_id));

CREATE TABLE follows (
                         follower_id  BIGINT    NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
                         following_id BIGINT    NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
                         created_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                         PRIMARY KEY (follower_id, following_id),
                         CHECK (follower_id <> following_id)
);

CREATE TABLE blocks (
                        blocker_id  BIGINT    NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
                        blocked_id  BIGINT    NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
                        created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        PRIMARY KEY (blocker_id, blocked_id),
                        CHECK (blocker_id <> blocked_id)
);

-- =========================================================
-- 4. Study groups
-- =========================================================

CREATE TABLE study_groups (
                              id                BIGSERIAL PRIMARY KEY,
                              name              VARCHAR(150) NOT NULL,
                              description       TEXT,
                              avatar_url        VARCHAR(500),
                              course_id         BIGINT REFERENCES courses(id),
                              major_id          BIGINT REFERENCES majors(id),
                              cohort            SMALLINT,
                              privacy           VARCHAR(20)  NOT NULL DEFAULT 'PUBLIC'
                                  CHECK (privacy IN ('PUBLIC','PRIVATE')),
                              requires_approval BOOLEAN      NOT NULL DEFAULT FALSE,
                              status            VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
                                  CHECK (status IN ('ACTIVE','LOCKED','DELETED')),
                              created_by        BIGINT       NOT NULL REFERENCES accounts(id),
                              created_at        TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE group_members (
                               group_id    BIGINT      NOT NULL REFERENCES study_groups(id) ON DELETE CASCADE,
                               account_id  BIGINT      NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
                               role        VARCHAR(20) NOT NULL DEFAULT 'MEMBER'
                                   CHECK (role IN ('OWNER','MEMBER')),
                               status      VARCHAR(20) NOT NULL DEFAULT 'JOINED'
                                   CHECK (status IN ('PENDING','JOINED')),
                               joined_at   TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
                               PRIMARY KEY (group_id, account_id)
);

-- =========================================================
-- 5. Files and posts
-- =========================================================

CREATE TABLE files (
                       id            BIGSERIAL PRIMARY KEY,
                       uploader_id   BIGINT       NOT NULL REFERENCES accounts(id),
                       original_name VARCHAR(255) NOT NULL,
                       storage_path  VARCHAR(500) NOT NULL,
                       file_type     VARCHAR(20)  NOT NULL
                           CHECK (file_type IN ('IMAGE','DOCUMENT')),
                       size          BIGINT       NOT NULL CHECK (size > 0),
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Posts are soft-deleted (status = 'DELETED'), never removed from the table
CREATE TABLE posts (
                       id               BIGSERIAL PRIMARY KEY,
                       author_id        BIGINT      NOT NULL REFERENCES accounts(id),
                       course_id        BIGINT      REFERENCES courses(id),
                       group_id         BIGINT      REFERENCES study_groups(id),
                       original_post_id BIGINT      REFERENCES posts(id),
                       post_type        VARCHAR(20) NOT NULL DEFAULT 'NORMAL'
                           CHECK (post_type IN ('NORMAL','QUESTION','SHARE')),
                       content          TEXT,
                       visibility       VARCHAR(20) NOT NULL DEFAULT 'PUBLIC'
                           CHECK (visibility IN ('PUBLIC','FRIENDS','ONLY_ME')),
                       status           VARCHAR(20) NOT NULL DEFAULT 'VISIBLE'
                           CHECK (status IN ('VISIBLE','HIDDEN','DELETED')),
                       created_at       TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
                       updated_at       TIMESTAMP,
    -- A SHARE post must point to an original post, other types must not
                       CHECK ((post_type = 'SHARE') = (original_post_id IS NOT NULL))
);

CREATE TABLE post_attachments (
                                  post_id  BIGINT NOT NULL REFERENCES posts(id) ON DELETE CASCADE,
                                  file_id  BIGINT NOT NULL REFERENCES files(id) ON DELETE CASCADE,
                                  PRIMARY KEY (post_id, file_id)
);

CREATE TABLE post_tags (
                           post_id  BIGINT NOT NULL REFERENCES posts(id) ON DELETE CASCADE,
                           tag_id   BIGINT NOT NULL REFERENCES tags(id) ON DELETE CASCADE,
                           PRIMARY KEY (post_id, tag_id)
);

-- =========================================================
-- 6. Interactions
-- =========================================================

CREATE TABLE comments (
                          id          BIGSERIAL PRIMARY KEY,
                          post_id     BIGINT      NOT NULL REFERENCES posts(id) ON DELETE CASCADE,
                          author_id   BIGINT      NOT NULL REFERENCES accounts(id),
                          parent_id   BIGINT      REFERENCES comments(id) ON DELETE CASCADE,
                          content     TEXT        NOT NULL,
                          status      VARCHAR(20) NOT NULL DEFAULT 'VISIBLE'
                              CHECK (status IN ('VISIBLE','HIDDEN','DELETED')),
                          created_at  TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
                          updated_at  TIMESTAMP
);

CREATE TABLE post_likes (
                            post_id     BIGINT    NOT NULL REFERENCES posts(id) ON DELETE CASCADE,
                            account_id  BIGINT    NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
                            created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                            PRIMARY KEY (post_id, account_id)
);

-- =========================================================
-- 7. Messaging
-- =========================================================

CREATE TABLE conversations (
                               id          BIGSERIAL PRIMARY KEY,
                               type        VARCHAR(20)  NOT NULL DEFAULT 'DIRECT'
                                   CHECK (type IN ('DIRECT','GROUP')),
                               direct_key  VARCHAR(50)  UNIQUE,
                               name        VARCHAR(150),
                               avatar_url  VARCHAR(500),
                               created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    -- DIRECT chats need direct_key (e.g. '12_45'), GROUP chats must not have one
                               CHECK ((type = 'DIRECT') = (direct_key IS NOT NULL))
);

CREATE TABLE conversation_members (
                                      conversation_id BIGINT      NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
                                      account_id      BIGINT      NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
                                      role            VARCHAR(20) NOT NULL DEFAULT 'MEMBER'
                                          CHECK (role IN ('ADMIN','MEMBER')),
                                      last_read_at    TIMESTAMP,
                                      is_muted        BOOLEAN     NOT NULL DEFAULT FALSE,
                                      joined_at       TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                      PRIMARY KEY (conversation_id, account_id)
);

CREATE TABLE messages (
                          id              BIGSERIAL PRIMARY KEY,
                          conversation_id BIGINT      NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
                          sender_id       BIGINT      NOT NULL REFERENCES accounts(id),
                          file_id         BIGINT      REFERENCES files(id),
                          post_id         BIGINT      REFERENCES posts(id),
                          message_type    VARCHAR(20) NOT NULL DEFAULT 'TEXT'
                              CHECK (message_type IN ('TEXT','FILE','POST')),
                          content         TEXT,
                          created_at      TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    -- Each message type must carry the data it needs
                          CHECK (
                              (message_type = 'TEXT' AND content IS NOT NULL) OR
                              (message_type = 'FILE' AND file_id IS NOT NULL) OR
                              (message_type = 'POST' AND post_id IS NOT NULL)
                              )
);

-- =========================================================
-- 8. Notifications, reports, admin, search
-- =========================================================

CREATE TABLE notifications (
                               id           BIGSERIAL PRIMARY KEY,
                               recipient_id BIGINT       NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
                               actor_id     BIGINT       REFERENCES accounts(id) ON DELETE SET NULL,
                               type         VARCHAR(30)  NOT NULL
                                   CHECK (type IN ('FRIEND_REQUEST','FRIEND_ACCEPTED','FOLLOW','LIKE',
                                                   'COMMENT','REPLY','SHARE','MESSAGE','GROUP',
                                                   'REPORT_RESULT')),
                               target_type  VARCHAR(30),
                               target_id    BIGINT,
                               content      VARCHAR(500) NOT NULL,
                               is_read      BOOLEAN      NOT NULL DEFAULT FALSE,
                               created_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE reports (
                         id          BIGSERIAL PRIMARY KEY,
                         reporter_id BIGINT       NOT NULL REFERENCES accounts(id),
                         target_type VARCHAR(20)  NOT NULL
                             CHECK (target_type IN ('POST','COMMENT','GROUP','USER','MESSAGE')),
                         target_id   BIGINT       NOT NULL,
                         reason      VARCHAR(100) NOT NULL,
                         description TEXT,
                         status      VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
                             CHECK (status IN ('PENDING','RESOLVED','REJECTED')),
                         handler_id  BIGINT       REFERENCES accounts(id),
                         note        VARCHAR(500),
                         created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
                         handled_at  TIMESTAMP
);

CREATE TABLE admin_logs (
                            id          BIGSERIAL PRIMARY KEY,
                            admin_id    BIGINT       NOT NULL REFERENCES accounts(id),
                            action      VARCHAR(50)  NOT NULL,
                            target_type VARCHAR(20)  NOT NULL,
                            target_id   BIGINT       NOT NULL,
                            report_id   BIGINT       REFERENCES reports(id),
                            note        VARCHAR(500),
                            created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE search_histories (
                                  id          BIGSERIAL PRIMARY KEY,
                                  account_id  BIGINT       NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
                                  keyword     VARCHAR(255) NOT NULL,
                                  created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);