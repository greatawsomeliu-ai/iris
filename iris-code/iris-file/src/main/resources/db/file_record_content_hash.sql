-- Same-user content dedup: content_hash + index
-- Run on existing DB; new installs use updated file_record.sql

ALTER TABLE file_record
    ADD COLUMN content_hash VARCHAR(64) NULL COMMENT 'SHA-256 hex of file content' AFTER file_suffix;

ALTER TABLE file_record
    ADD KEY idx_uploader_content_hash (uploader_id, content_hash);