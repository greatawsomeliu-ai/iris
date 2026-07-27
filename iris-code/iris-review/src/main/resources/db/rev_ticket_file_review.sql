CREATE TABLE IF NOT EXISTS rev_ticket_file_review (
    id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    ticket_id     BIGINT       NOT NULL COMMENT 'ticket id',
    review_id     BIGINT       NOT NULL COMMENT 'first-review id',
    file_id       BIGINT       NOT NULL COMMENT 'iris-file id',
    file_name     VARCHAR(255) NULL COMMENT 'file name',
    result        VARCHAR(16)  NOT NULL COMMENT 'PASS/FAIL/SKIP',
    opinion       TEXT         NULL COMMENT 'AI opinion',
    relevance_ok  TINYINT(1)   NULL COMMENT 'related to ticket 1/0',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_ticket_file_review_review (review_id),
    KEY idx_ticket_file_review_ticket (ticket_id)
) COMMENT='ticket attachment AI first-review opinions';