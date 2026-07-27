-- Ticket multi-file: file_ids comma-separated; file_id kept as first attachment for compat
ALTER TABLE rev_ticket
    ADD COLUMN file_ids VARCHAR(512) NULL COMMENT 'attachment ids, comma-separated' AFTER file_id;

UPDATE rev_ticket
SET file_ids = CAST(file_id AS CHAR)
WHERE file_id IS NOT NULL
  AND (file_ids IS NULL OR file_ids = '');