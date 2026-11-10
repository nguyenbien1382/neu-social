CREATE EXTENSION IF NOT EXISTS unaccent;
CREATE EXTENSION IF NOT EXISTS pg_trgm;

-- Accent-insensitive, case-insensitive form of a text. IMMUTABLE so it can be indexed.
CREATE OR REPLACE FUNCTION norm_text(text) RETURNS text
    LANGUAGE sql IMMUTABLE PARALLEL SAFE STRICT
AS $$ SELECT lower(public.unaccent('public.unaccent', $1)) $$;

-- Trigram indexes make LIKE '%keyword%' fast
CREATE INDEX IF NOT EXISTS ix_profiles_name_trgm ON profiles     USING gin (norm_text(full_name) gin_trgm_ops);
CREATE INDEX IF NOT EXISTS ix_groups_name_trgm   ON study_groups USING gin (norm_text(name) gin_trgm_ops);
CREATE INDEX IF NOT EXISTS ix_posts_content_trgm ON posts        USING gin (norm_text(content) gin_trgm_ops);
CREATE INDEX IF NOT EXISTS ix_files_name_trgm    ON files        USING gin (norm_text(original_name) gin_trgm_ops);
