-- One optional image per comment (uploaded first through POST /api/files, like post attachments).
ALTER TABLE comments ADD COLUMN IF NOT EXISTS image_file_id BIGINT REFERENCES files(id);

-- A comment may now be image-only, but never empty.
ALTER TABLE comments ALTER COLUMN content DROP NOT NULL;
ALTER TABLE comments ADD CONSTRAINT ck_comments_content_or_image
    CHECK (content IS NOT NULL OR image_file_id IS NOT NULL);

-- Lets FileAccessService find the comments that use a file
CREATE INDEX IF NOT EXISTS ix_comments_image_file_id ON comments (image_file_id) WHERE image_file_id IS NOT NULL;
