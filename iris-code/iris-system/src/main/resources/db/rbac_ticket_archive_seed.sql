INSERT INTO sys_permission (id, permission_code, permission_name, status) VALUES
(10, 'ticket:archive', '归档工单', 1)
ON DUPLICATE KEY UPDATE permission_code = VALUES(permission_code), permission_name = VALUES(permission_name);

-- ADMIN already has '*' so archive is covered; keep explicit mapping optional
