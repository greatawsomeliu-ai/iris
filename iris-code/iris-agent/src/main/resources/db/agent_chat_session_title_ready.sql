USE iris_agent;

SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = 'iris_agent' AND TABLE_NAME = 'agent_chat_session' AND COLUMN_NAME = 'title_ready'
);
SET @sql := IF(@col_exists = 0,
  'ALTER TABLE agent_chat_session ADD COLUMN title_ready TINYINT NOT NULL DEFAULT 0 COMMENT ''AI title ready: 0/1'' AFTER preview',
  'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
