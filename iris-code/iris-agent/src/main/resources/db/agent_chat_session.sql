CREATE DATABASE IF NOT EXISTS iris_agent DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE iris_agent;

CREATE TABLE IF NOT EXISTS agent_chat_session (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
    session_id      VARCHAR(64)  NOT NULL COMMENT '会话业务ID（前端/接口传递）',
    user_id         BIGINT       NOT NULL COMMENT '所属用户ID，按用户隔离',
    preview         VARCHAR(128)          COMMENT '会话标题（首轮后由AI生成）',
    title_ready     TINYINT      NOT NULL DEFAULT 0 COMMENT '是否已生成AI标题：0否1是',
    last_active_at  DATETIME     NOT NULL COMMENT '最近活跃时间',
    is_deleted      TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-否，1-是',
    create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（淘汰按此最早优先）',
    update_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    UNIQUE KEY uk_user_session (user_id, session_id),
    KEY idx_user_create (user_id, is_deleted, create_time),
    KEY idx_user_active (user_id, is_deleted, last_active_at)
) COMMENT='文档助手会话索引（每用户最多15个，消息内容存Redis）';
