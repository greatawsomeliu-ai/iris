-- user profile columns (ignore errors if already exist)
ALTER TABLE sys_user ADD COLUMN avatar_file_id BIGINT NULL COMMENT 'avatar file id';
ALTER TABLE sys_user ADD COLUMN phone VARCHAR(32) NULL COMMENT 'phone';
ALTER TABLE sys_user ADD COLUMN email VARCHAR(128) NULL COMMENT 'email';
