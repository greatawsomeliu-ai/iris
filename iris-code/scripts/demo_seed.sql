
USE iris_system;

INSERT INTO sys_user (id, username, password, nickname, status, is_deleted) VALUES
(2, 'submitter', '$2a$10$p4nsDQBeBnkRgrU85qbibOqZ51aDqGEcwtYik/cFpXH7tztbkKPxK', '提交人小王', 1, 0),
(3, 'reviewer', '$2a$10$p4nsDQBeBnkRgrU85qbibOqZ51aDqGEcwtYik/cFpXH7tztbkKPxK', '审核员小李', 1, 0)
ON DUPLICATE KEY UPDATE nickname = VALUES(nickname), password = VALUES(password), status = 1, is_deleted = 0;

INSERT INTO sys_user_role (user_id, role_id, is_deleted) VALUES
(2, 2, 0),
(3, 3, 0)
ON DUPLICATE KEY UPDATE is_deleted = 0;

INSERT INTO sys_permission (id, permission_code, permission_name, status, is_deleted) VALUES
(10, 'ticket:archive', '归档工单', 1, 0)
ON DUPLICATE KEY UPDATE permission_name = VALUES(permission_name), status = 1;


USE iris_review;

-- 清理旧演示数据（按编号前缀）
DELETE FROM rev_ticket_log WHERE ticket_id IN (SELECT id FROM (SELECT id FROM rev_ticket WHERE ticket_no LIKE 'DEMO-%') t);
DELETE FROM rev_ticket_review WHERE ticket_id IN (SELECT id FROM (SELECT id FROM rev_ticket WHERE ticket_no LIKE 'DEMO-%') t);
DELETE FROM rev_ticket WHERE ticket_no LIKE 'DEMO-%';

-- 1 草稿
INSERT INTO rev_ticket (ticket_no, title, content, ticket_type, priority, status, file_id, applicant_id, applicant_name, is_deleted, create_time, update_time)
VALUES ('DEMO-TK-001', '办公用品采购申请', '需采购一批打印纸与签字笔，预算约 800 元。', 'GENERAL', 'LOW', 'DRAFT', 1, 2, 'submitter', 0, NOW() - INTERVAL 5 DAY, NOW() - INTERVAL 5 DAY);

-- 2 待初审
INSERT INTO rev_ticket (ticket_no, title, content, ticket_type, priority, status, file_id, applicant_id, applicant_name, is_deleted, create_time, update_time)
VALUES ('DEMO-TK-002', '会议室设备升级', '将 3 楼会议室投影更换为 4K 设备，并增加无线投屏。', 'CHANGE', 'HIGH', 'IN_REVIEW', 1, 2, 'submitter', 0, NOW() - INTERVAL 4 DAY, NOW() - INTERVAL 1 DAY);
SET @t2 := LAST_INSERT_ID();
INSERT INTO rev_ticket_review (review_no, ticket_id, status, submitter_id, submitter_name, submit_time, is_deleted, create_time, update_time)
VALUES ('DEMO-RV-002-1', @t2, 'FIRST_PENDING', 2, 'submitter', NOW() - INTERVAL 1 DAY, 0, NOW() - INTERVAL 1 DAY, NOW() - INTERVAL 1 DAY);
SET @r2 := LAST_INSERT_ID();
INSERT INTO rev_ticket_log (review_id, ticket_id, action, operator_id, operator_name, remark, create_time)
VALUES (@r2, @t2, 'SUBMIT', 2, 'submitter', '提交审核，进入初审', NOW() - INTERVAL 1 DAY);

-- 3 待复审（初审已通过）
INSERT INTO rev_ticket (ticket_no, title, content, ticket_type, priority, status, file_id, applicant_id, applicant_name, is_deleted, create_time, update_time)
VALUES ('DEMO-TK-003', '出差报销-上海客户拜访', '3 月 12-14 日上海拜访客户，交通与住宿费用明细见附件。', 'GENERAL', 'MEDIUM', 'IN_REVIEW', 4, 2, 'submitter', 0, NOW() - INTERVAL 6 DAY, NOW() - INTERVAL 12 HOUR);
SET @t3 := LAST_INSERT_ID();
INSERT INTO rev_ticket_review (review_no, ticket_id, status, submitter_id, submitter_name, reviewer_id, reviewer_name, comment, submit_time, finish_time, is_deleted, create_time, update_time)
VALUES ('DEMO-RV-003-1', @t3, 'APPROVED', 2, 'submitter', 3, 'reviewer', '材料齐全，建议进入复审', NOW() - INTERVAL 2 DAY, NOW() - INTERVAL 12 HOUR, 0, NOW() - INTERVAL 2 DAY, NOW() - INTERVAL 12 HOUR);
SET @r31 := LAST_INSERT_ID();
INSERT INTO rev_ticket_review (review_no, ticket_id, status, submitter_id, submitter_name, submit_time, is_deleted, create_time, update_time)
VALUES ('DEMO-RV-003-2', @t3, 'SECOND_PENDING', 2, 'submitter', NOW() - INTERVAL 12 HOUR, 0, NOW() - INTERVAL 12 HOUR, NOW() - INTERVAL 12 HOUR);
SET @r32 := LAST_INSERT_ID();
INSERT INTO rev_ticket_log (review_id, ticket_id, action, operator_id, operator_name, remark, create_time) VALUES
(@r31, @t3, 'SUBMIT', 2, 'submitter', '提交审核，进入初审', NOW() - INTERVAL 2 DAY),
(@r31, @t3, 'FIRST_APPROVE', 3, 'reviewer', '材料齐全，建议进入复审', NOW() - INTERVAL 12 HOUR),
(@r32, @t3, 'SUBMIT', 3, 'reviewer', '进入复审', NOW() - INTERVAL 12 HOUR);

-- 4 初审驳回
INSERT INTO rev_ticket (ticket_no, title, content, ticket_type, priority, status, file_id, applicant_id, applicant_name, is_deleted, create_time, update_time)
VALUES ('DEMO-TK-004', '系统账号开通申请', '为外包同事开通只读账号，有效期 30 天。', 'ISSUE', 'MEDIUM', 'REJECTED', 2, 2, 'submitter', 0, NOW() - INTERVAL 3 DAY, NOW() - INTERVAL 20 HOUR);
SET @t4 := LAST_INSERT_ID();
INSERT INTO rev_ticket_review (review_no, ticket_id, status, submitter_id, submitter_name, reviewer_id, reviewer_name, comment, submit_time, finish_time, is_deleted, create_time, update_time)
VALUES ('DEMO-RV-004-1', @t4, 'REJECTED', 2, 'submitter', 3, 'reviewer', '缺少部门负责人签字，请补充后重提', NOW() - INTERVAL 2 DAY, NOW() - INTERVAL 20 HOUR, 0, NOW() - INTERVAL 2 DAY, NOW() - INTERVAL 20 HOUR);
SET @r4 := LAST_INSERT_ID();
INSERT INTO rev_ticket_log (review_id, ticket_id, action, operator_id, operator_name, remark, create_time) VALUES
(@r4, @t4, 'SUBMIT', 2, 'submitter', '提交审核，进入初审', NOW() - INTERVAL 2 DAY),
(@r4, @t4, 'FIRST_REJECT', 3, 'reviewer', '缺少部门负责人签字，请补充后重提', NOW() - INTERVAL 20 HOUR);

-- 5 复审驳回后已退回初审
INSERT INTO rev_ticket (ticket_no, title, content, ticket_type, priority, status, file_id, applicant_id, applicant_name, is_deleted, create_time, update_time)
VALUES ('DEMO-TK-005', '门禁权限调整', '研发区门禁增加夜间通行权限，名单见附件。', 'CHANGE', 'HIGH', 'IN_REVIEW', 1, 2, 'submitter', 0, NOW() - INTERVAL 7 DAY, NOW() - INTERVAL 6 HOUR);
SET @t5 := LAST_INSERT_ID();
INSERT INTO rev_ticket_review (review_no, ticket_id, status, submitter_id, submitter_name, reviewer_id, reviewer_name, comment, submit_time, finish_time, is_deleted, create_time, update_time)
VALUES
('DEMO-RV-005-1', @t5, 'APPROVED', 2, 'submitter', 3, 'reviewer', '初审通过', NOW() - INTERVAL 5 DAY, NOW() - INTERVAL 4 DAY, 0, NOW() - INTERVAL 5 DAY, NOW() - INTERVAL 4 DAY),
('DEMO-RV-005-2', @t5, 'REJECTED', 2, 'submitter', 1, 'admin', '名单未盖章，退回重审', NOW() - INTERVAL 4 DAY, NOW() - INTERVAL 6 HOUR, 0, NOW() - INTERVAL 4 DAY, NOW() - INTERVAL 6 HOUR);
SET @r51 := (SELECT id FROM rev_ticket_review WHERE review_no='DEMO-RV-005-1');
SET @r52 := (SELECT id FROM rev_ticket_review WHERE review_no='DEMO-RV-005-2');
INSERT INTO rev_ticket_review (review_no, ticket_id, status, submitter_id, submitter_name, submit_time, is_deleted, create_time, update_time)
VALUES ('DEMO-RV-005-3', @t5, 'FIRST_PENDING', 2, 'submitter', NOW() - INTERVAL 6 HOUR, 0, NOW() - INTERVAL 6 HOUR, NOW() - INTERVAL 6 HOUR);
SET @r53 := LAST_INSERT_ID();
INSERT INTO rev_ticket_log (review_id, ticket_id, action, operator_id, operator_name, remark, create_time) VALUES
(@r51, @t5, 'SUBMIT', 2, 'submitter', '提交审核，进入初审', NOW() - INTERVAL 5 DAY),
(@r51, @t5, 'FIRST_APPROVE', 3, 'reviewer', '初审通过', NOW() - INTERVAL 4 DAY),
(@r52, @t5, 'SUBMIT', 3, 'reviewer', '进入复审', NOW() - INTERVAL 4 DAY),
(@r52, @t5, 'SECOND_REJECT', 1, 'admin', '名单未盖章，退回重审', NOW() - INTERVAL 6 HOUR),
(@r53, @t5, 'SUBMIT', 1, 'admin', '复审驳回，重新进入初审', NOW() - INTERVAL 6 HOUR);

-- 6 已归档（完整走完）
INSERT INTO rev_ticket (ticket_no, title, content, ticket_type, priority, status, file_id, applicant_id, applicant_name, is_deleted, create_time, update_time)
VALUES ('DEMO-TK-006', '官网文案修订', '首页 Banner 与产品介绍文案更新，见附件 Word。', 'GENERAL', 'LOW', 'ARCHIVED', 4, 2, 'submitter', 0, NOW() - INTERVAL 10 DAY, NOW() - INTERVAL 1 DAY);
SET @t6 := LAST_INSERT_ID();
INSERT INTO rev_ticket_review (review_no, ticket_id, status, submitter_id, submitter_name, reviewer_id, reviewer_name, comment, submit_time, finish_time, is_deleted, create_time, update_time)
VALUES
('DEMO-RV-006-1', @t6, 'APPROVED', 2, 'submitter', 3, 'reviewer', '文案无误', NOW() - INTERVAL 8 DAY, NOW() - INTERVAL 7 DAY, 0, NOW() - INTERVAL 8 DAY, NOW() - INTERVAL 7 DAY),
('DEMO-RV-006-2', @t6, 'APPROVED', 2, 'submitter', 1, 'admin', '同意发布', NOW() - INTERVAL 7 DAY, NOW() - INTERVAL 1 DAY, 0, NOW() - INTERVAL 7 DAY, NOW() - INTERVAL 1 DAY);
SET @r61 := (SELECT id FROM rev_ticket_review WHERE review_no='DEMO-RV-006-1');
SET @r62 := (SELECT id FROM rev_ticket_review WHERE review_no='DEMO-RV-006-2');
INSERT INTO rev_ticket_log (review_id, ticket_id, action, operator_id, operator_name, remark, create_time) VALUES
(@r61, @t6, 'SUBMIT', 2, 'submitter', '提交审核，进入初审', NOW() - INTERVAL 8 DAY),
(@r61, @t6, 'FIRST_APPROVE', 3, 'reviewer', '文案无误', NOW() - INTERVAL 7 DAY),
(@r62, @t6, 'SUBMIT', 3, 'reviewer', '进入复审', NOW() - INTERVAL 7 DAY),
(@r62, @t6, 'SECOND_APPROVE', 1, 'admin', '同意发布', NOW() - INTERVAL 1 DAY),
(@r62, @t6, 'ARCHIVE', 1, 'admin', '复审通过，自动归档', NOW() - INTERVAL 1 DAY);

-- 7 admin 自己发起的待初审（方便 admin 账号也能看到管理数据）
INSERT INTO rev_ticket (ticket_no, title, content, ticket_type, priority, status, file_id, applicant_id, applicant_name, is_deleted, create_time, update_time)
VALUES ('DEMO-TK-007', '测试环境扩容申请', 'QA 环境增加 2 台应用节点，预计本周五完成。', 'CHANGE', 'MEDIUM', 'IN_REVIEW', 2, 1, 'admin', 0, NOW() - INTERVAL 2 DAY, NOW() - INTERVAL 8 HOUR);
SET @t7 := LAST_INSERT_ID();
INSERT INTO rev_ticket_review (review_no, ticket_id, status, submitter_id, submitter_name, submit_time, is_deleted, create_time, update_time)
VALUES ('DEMO-RV-007-1', @t7, 'FIRST_PENDING', 1, 'admin', NOW() - INTERVAL 8 HOUR, 0, NOW() - INTERVAL 8 HOUR, NOW() - INTERVAL 8 HOUR);
SET @r7 := LAST_INSERT_ID();
INSERT INTO rev_ticket_log (review_id, ticket_id, action, operator_id, operator_name, remark, create_time)
VALUES (@r7, @t7, 'SUBMIT', 1, 'admin', '提交审核，进入初审', NOW() - INTERVAL 8 DAY);


USE iris_document;

DELETE FROM doc_review_log WHERE document_id IN (SELECT id FROM (SELECT id FROM doc_document WHERE doc_no LIKE 'DEMO-%') t);
DELETE FROM doc_review_task WHERE document_id IN (SELECT id FROM (SELECT id FROM doc_document WHERE doc_no LIKE 'DEMO-%') t);
DELETE FROM doc_document WHERE doc_no LIKE 'DEMO-%';

INSERT INTO doc_document (doc_no, title, file_id, doc_type, status, owner_id, owner_name, is_deleted, create_time, update_time) VALUES
('DEMO-DOC-001', '员工手册草稿', 2, 'GENERAL', 'DRAFT', 2, 'submitter', 0, NOW() - INTERVAL 3 DAY, NOW() - INTERVAL 3 DAY),
('DEMO-DOC-002', '采购合同-演示版', 1, 'CONTRACT', 'IN_REVIEW', 2, 'submitter', 0, NOW() - INTERVAL 4 DAY, NOW() - INTERVAL 1 DAY),
('DEMO-DOC-003', '季度经营报告', 3, 'REPORT', 'ARCHIVED', 1, 'admin', 0, NOW() - INTERVAL 15 DAY, NOW() - INTERVAL 10 DAY),
('DEMO-DOC-004', '制度修订说明', 4, 'GENERAL', 'REJECTED', 2, 'submitter', 0, NOW() - INTERVAL 6 DAY, NOW() - INTERVAL 2 DAY);

SET @d2 := (SELECT id FROM doc_document WHERE doc_no='DEMO-DOC-002');
INSERT INTO doc_review_task (review_no, document_id, status, submitter_id, submitter_name, submit_time, is_deleted, create_time, update_time)
VALUES ('DEMO-DRV-002', @d2, 'PENDING', 2, 'submitter', NOW() - INTERVAL 1 DAY, 0, NOW() - INTERVAL 1 DAY, NOW() - INTERVAL 1 DAY);
SET @dr2 := LAST_INSERT_ID();
INSERT INTO doc_review_log (review_id, document_id, action, operator_id, operator_name, remark, create_time)
VALUES (@dr2, @d2, 'SUBMIT', 2, 'submitter', '提交审核', NOW() - INTERVAL 1 DAY);

SET @d4 := (SELECT id FROM doc_document WHERE doc_no='DEMO-DOC-004');
INSERT INTO doc_review_task (review_no, document_id, status, submitter_id, submitter_name, reviewer_id, reviewer_name, comment, submit_time, finish_time, is_deleted, create_time, update_time)
VALUES ('DEMO-DRV-004', @d4, 'REJECTED', 2, 'submitter', 3, 'reviewer', '条款表述不清，请修订', NOW() - INTERVAL 5 DAY, NOW() - INTERVAL 2 DAY, 0, NOW() - INTERVAL 5 DAY, NOW() - INTERVAL 2 DAY);
SET @dr4 := LAST_INSERT_ID();
INSERT INTO doc_review_log (review_id, document_id, action, operator_id, operator_name, remark, create_time) VALUES
(@dr4, @d4, 'SUBMIT', 2, 'submitter', '提交审核', NOW() - INTERVAL 5 DAY),
(@dr4, @d4, 'REJECT', 3, 'reviewer', '条款表述不清，请修订', NOW() - INTERVAL 2 DAY);

SET @d3 := (SELECT id FROM doc_document WHERE doc_no='DEMO-DOC-003');
INSERT INTO doc_review_task (review_no, document_id, status, submitter_id, submitter_name, reviewer_id, reviewer_name, comment, submit_time, finish_time, is_deleted, create_time, update_time)
VALUES ('DEMO-DRV-003', @d3, 'APPROVED', 1, 'admin', 3, 'reviewer', '内容完整，通过并归档', NOW() - INTERVAL 12 DAY, NOW() - INTERVAL 10 DAY, 0, NOW() - INTERVAL 12 DAY, NOW() - INTERVAL 10 DAY);
SET @dr3 := LAST_INSERT_ID();
INSERT INTO doc_review_log (review_id, document_id, action, operator_id, operator_name, remark, create_time) VALUES
(@dr3, @d3, 'SUBMIT', 1, 'admin', '提交审核', NOW() - INTERVAL 12 DAY),
(@dr3, @d3, 'APPROVE', 3, 'reviewer', '内容完整，通过并归档', NOW() - INTERVAL 10 DAY);

SELECT 'demo seed done' AS result;
