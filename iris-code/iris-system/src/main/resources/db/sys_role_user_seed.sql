INSERT INTO sys_role (id, role_code, role_name, status) VALUES
(4, 'USER', 'USER', 1)
ON DUPLICATE KEY UPDATE role_code = VALUES(role_code), role_name = VALUES(role_name), status = VALUES(status);

INSERT INTO sys_role_permission (role_id, permission_id) VALUES
(4, 2), (4, 3), (4, 4), (4, 6), (4, 7), (4, 8)
ON DUPLICATE KEY UPDATE role_id = VALUES(role_id);
