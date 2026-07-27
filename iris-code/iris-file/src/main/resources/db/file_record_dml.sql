-- file_record 表 DML（数据操作语句）
-- 说明：正常上传由 iris-file 服务自动写入，以下 SQL 主要用于查询、运维和联调

-- ============================================================
-- 1. 查询
-- ============================================================

-- 按主键查询（document 服务关联 file_id 时使用）
SELECT *
FROM file_record
WHERE id = 1
  AND is_deleted = 0
  AND status = 1;

-- 按业务编号查询
SELECT *
FROM file_record
WHERE file_no = 'your_file_no_here'
  AND is_deleted = 0;

-- 按上传人查询文件列表
SELECT id,
       file_no,
       original_name,
       file_size,
       file_suffix,
       object_key,
       create_time
FROM file_record
WHERE uploader_id = 1
  AND is_deleted = 0
  AND status = 1
ORDER BY create_time DESC;

-- 按对象键查询（排查 MinIO 与数据库是否一致）
SELECT *
FROM file_record
WHERE object_key = 'documents/2026-07-21/xxxxxxxx.pdf'
  AND is_deleted = 0;

-- 分页查询（示例）
SELECT id, file_no, original_name, file_size, uploader_name, create_time
FROM file_record
WHERE is_deleted = 0
  AND status = 1
ORDER BY create_time DESC
LIMIT 0, 20;

-- ============================================================
-- 2. 新增（一般由上传接口写入，仅联调/手工补数据时使用）
-- ============================================================

INSERT INTO file_record (
    file_no,
    original_name,
    object_key,
    bucket_name,
    content_type,
    file_size,
    file_suffix,
    storage_type,
    uploader_id,
    uploader_name,
    status,
    is_deleted
) VALUES (
    REPLACE(UUID(), '-', ''),
    '测试文档.pdf',
    'documents/2026-07-21/test-manual-upload.pdf',
    'iris',
    'application/pdf',
    102400,
    '.pdf',
    'MINIO',
    1,
    'admin',
    1,
    0
);

-- ============================================================
-- 3. 更新
-- ============================================================

-- 禁用文件（保留记录，不可再访问）
UPDATE file_record
SET status = 0,
    update_time = NOW()
WHERE id = 1
  AND is_deleted = 0;

-- 恢复启用
UPDATE file_record
SET status = 1,
    update_time = NOW()
WHERE id = 1
  AND is_deleted = 0;

-- 修正对象键（MinIO 迁移后手工维护，慎用）
UPDATE file_record
SET object_key = 'documents/2026-07-21/new-object-key.pdf',
    update_time = NOW()
WHERE id = 1
  AND is_deleted = 0;

-- ============================================================
-- 4. 删除（推荐逻辑删除，与 MyBatis-Plus @TableLogic 一致）
-- ============================================================

UPDATE file_record
SET is_deleted = 1,
    update_time = NOW()
WHERE id = 1
  AND is_deleted = 0;

-- 物理删除（仅运维清理脏数据时使用，慎用）
-- DELETE FROM file_record WHERE id = 1;

-- ============================================================
-- 5. 统计
-- ============================================================

-- 按上传人统计文件数量与总大小
SELECT uploader_id,
       uploader_name,
       COUNT(*) AS file_count,
       SUM(file_size) AS total_size
FROM file_record
WHERE is_deleted = 0
  AND status = 1
GROUP BY uploader_id, uploader_name;

-- 按文件类型统计
SELECT file_suffix,
       COUNT(*) AS file_count
FROM file_record
WHERE is_deleted = 0
  AND status = 1
GROUP BY file_suffix
ORDER BY file_count DESC;
