CREATE TABLE IF NOT EXISTS sys_user (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    username VARCHAR(64) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    nickname VARCHAR(64) NOT NULL,
    avatar_file_id BIGINT NULL,
    phone VARCHAR(32) NULL,
    email VARCHAR(128) NULL,
    status TINYINT NOT NULL DEFAULT 1,
    is_deleted TINYINT NOT NULL DEFAULT 0,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS sys_role (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    role_code VARCHAR(64) NOT NULL UNIQUE,
    role_name VARCHAR(64) NOT NULL,
    status TINYINT NOT NULL DEFAULT 1,
    is_deleted TINYINT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS sys_permission (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    permission_code VARCHAR(128) NOT NULL UNIQUE,
    permission_name VARCHAR(128) NOT NULL,
    status TINYINT NOT NULL DEFAULT 1,
    is_deleted TINYINT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS sys_user_role (
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    is_deleted TINYINT NOT NULL DEFAULT 0,
    PRIMARY KEY (user_id, role_id)
);

CREATE TABLE IF NOT EXISTS sys_role_permission (
    role_id BIGINT NOT NULL,
    permission_id BIGINT NOT NULL,
    is_deleted TINYINT NOT NULL DEFAULT 0,
    PRIMARY KEY (role_id, permission_id)
);

-- 默认账号: admin / 12345678
INSERT INTO sys_user (id, username, password, nickname, status) VALUES (1, 'admin', '$2a$10$p4nsDQBeBnkRgrU85qbibOqZ51aDqGEcwtYik/cFpXH7tztbkKPxK', '管理员', 1)
ON DUPLICATE KEY UPDATE username = VALUES(username), password = VALUES(password);

INSERT INTO sys_role (id, role_code, role_name, status) VALUES
(1, 'ADMIN', '管理员', 1),
(2, 'SUBMITTER', '提交人', 1),
(3, 'REVIEWER', '审核员', 1),
(4, 'USER', '普通用户', 1)
ON DUPLICATE KEY UPDATE role_code = VALUES(role_code);

INSERT INTO sys_permission (id, permission_code, permission_name, status) VALUES
(1, '*', '全部权限', 1),
(2, 'document:create', '创建文档', 1),
(3, 'document:view', '查看文档', 1),
(4, 'document:submit', '提交文档审核', 1),
(5, 'document:review', '审核文档', 1),
(6, 'ticket:create', '创建工单', 1),
(7, 'ticket:view', '查看工单', 1),
(8, 'ticket:submit', '提交工单审核', 1),
(9, 'ticket:review', '审核工单', 1),
(10, 'ticket:archive', '归档工单', 1)
ON DUPLICATE KEY UPDATE permission_code = VALUES(permission_code);

INSERT INTO sys_user_role (user_id, role_id) VALUES (1, 1)
ON DUPLICATE KEY UPDATE user_id = VALUES(user_id);

INSERT INTO sys_role_permission (role_id, permission_id) VALUES
(1, 1),
(2, 2), (2, 3), (2, 4), (2, 6), (2, 7), (2, 8),
(3, 3), (3, 5), (3, 7), (3, 9),
(4, 2), (4, 3), (4, 4), (4, 6), (4, 7), (4, 8)
ON DUPLICATE KEY UPDATE role_id = VALUES(role_id);
