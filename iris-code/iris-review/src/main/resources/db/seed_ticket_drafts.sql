SET NAMES utf8mb4;

DELETE FROM rev_ticket WHERE ticket_no LIKE 'SEED-%';

INSERT INTO rev_ticket
(ticket_no, title, content, ticket_type, priority, status, file_id, file_ids, applicant_id, applicant_name, is_deleted)
VALUES
('SEED-1784967437185-1',
 '申请开通测试环境访问权限',
 '因联调需要，申请为 submitter 账号开通 iris-dev 测试环境只读访问权限，期限 7 天。用途：工单 AI 初审联调验证。无附件。',
 'CHANGE', 'MEDIUM', 'DRAFT', NULL, NULL, 2, 'submitter', 0),

('SEED-1784967437185-2',
 '计算机学院2026届毕业生离校流程确认',
 '请审核附件《计算机信息学院2026届毕业生离校指南》。需确认离校手续、材料清单与学院通知一致后归档执行。',
 'GENERAL', 'MEDIUM', 'DRAFT', 148, '148', 2, 'submitter', 0),

('SEED-1784967437185-3',
 '办公设备采购合同审批',
 '申请审批本季度办公电脑与显示器采购合同，预算 8 万元，供应商为某某科技。请基于附件合同正文审核条款。',
 'CHANGE', 'HIGH', 'DRAFT', 146, '146', 2, 'submitter', 0),

('SEED-1784967437185-4',
 '实习生刘培烨实习材料归档申请',
 '申请将实习生刘培烨的实习档案材料归档备查，附件为实习档案 PDF，请核对姓名与实习信息是否一致。',
 'GENERAL', 'LOW', 'DRAFT', 120, '120', 2, 'submitter', 0),

('SEED-1784967437185-5',
 '毕业生离校指南修订说明提请审核',
 '本次修订离校指南终版，请重点核对附件1指南正文。附件2为误传技术文档，用于制造相关性冲突测试。',
 'GENERAL', 'MEDIUM', 'DRAFT', 145, '145,126', 2, 'submitter', 0),

('SEED-1784967437185-6',
 '。。。',
 'asdf',
 'ISSUE', 'HIGH', 'DRAFT', NULL, NULL, 2, 'submitter', 0),

('SEED-1784967437185-7',
 'LangChain4j 技术调研材料提请备案',
 '团队完成 LangChain4j 接入调研，附件为演示/说明 PDF，请审核材料是否可用于内部技术分享备案。',
 'GENERAL', 'MEDIUM', 'DRAFT', 126, '126', 2, 'submitter', 0);