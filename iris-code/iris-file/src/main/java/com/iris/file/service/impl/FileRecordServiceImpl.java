package com.iris.file.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.iris.file.domain.dto.FilePageQuery;
import com.iris.file.domain.entity.FileRecord;
import com.iris.file.domain.vo.FileUploadVo;
import com.iris.file.mapper.FileRecordMapper;
import com.iris.file.service.FileRecordService;
import com.iris.framework.common.exception.BizException;
import com.iris.framework.common.model.PageResponse;
import com.iris.framework.minio.properties.MinIOProperties;
import com.iris.framework.minio.service.MinioServer;
import com.iris.framework.mybatis.util.PageUtils;
import com.iris.framework.security.model.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.Locale;

@Service
@RequiredArgsConstructor
public class FileRecordServiceImpl extends ServiceImpl<FileRecordMapper, FileRecord> implements FileRecordService {
    private static final String STORAGE_TYPE_MINIO = "MINIO";

    private final MinioServer minioServer;
    private final MinIOProperties minIOProperties;

    @Override
    public FileUploadVo getFileDetail(Long fileId) {
        FileRecord record = requireActiveRecord(fileId);
        return toUploadVo(record, refreshAccessUrl(record));
    }

    @Override
    public String getAccessUrlByFileId(Long fileId) {
        FileRecord record = requireActiveRecord(fileId);
        return refreshAccessUrl(record);
    }

    @Override
    public String getAccessUrlByFileNo(String fileNo) {
        if (!StringUtils.hasText(fileNo)) {
            throw new BizException("文件业务编号不能为空");
        }
        FileRecord record = lambdaQuery()
                .eq(FileRecord::getFileNo, fileNo)
                .eq(FileRecord::getStatus, 1)
                .one();
        if (record == null) {
            throw new BizException("文件不存在");
        }
        return refreshAccessUrl(record);
    }

    @Override
    public FileRecord findActiveByUploaderAndHash(Long uploaderId, String contentHash) {
        if (uploaderId == null || !StringUtils.hasText(contentHash)) {
            return null;
        }
        return lambdaQuery()
                .eq(FileRecord::getUploaderId, uploaderId)
                .eq(FileRecord::getContentHash, contentHash.trim().toLowerCase(Locale.ROOT))
                .eq(FileRecord::getStatus, 1)
                .orderByDesc(FileRecord::getId)
                .last("LIMIT 1")
                .one();
    }

    @Override
    public FileRecord requireActiveRecord(Long fileId) {
        FileRecord record = super.getById(fileId);
        if (record == null || record.getStatus() == null || record.getStatus() != 1) {
            throw new BizException("文件不存在");
        }
        return record;
    }

    @Override
    public FileRecord createRecord(MultipartFile file, LoginUser currentUser, String objectKey, String contentHash) {
        FileRecord record = new FileRecord();
        record.setFileNo(String.valueOf(System.currentTimeMillis()));
        record.setOriginalName(file.getOriginalFilename());
        record.setObjectKey(objectKey);
        record.setBucketName(minIOProperties.getBucketName());
        record.setContentType(file.getContentType());
        record.setFileSize(file.getSize());
        record.setFileSuffix(extractExtension(file.getOriginalFilename()));
        if (StringUtils.hasText(contentHash)) {
            record.setContentHash(contentHash.trim().toLowerCase(Locale.ROOT));
        }
        record.setStorageType(STORAGE_TYPE_MINIO);
        record.setUploaderId(currentUser.getUserId());
        record.setUploaderName(currentUser.getUsername());
        record.setStatus(1);
        return record;
    }

    @Override
    public void saveRecord(FileRecord record) {
        save(record);
    }

    @Override
    public FileUploadVo toUploadVo(FileRecord record, String accessUrl) {
        return toUploadVo(record, accessUrl, false);
    }

    @Override
    public FileUploadVo toUploadVo(FileRecord record, String accessUrl, boolean reused) {
        FileUploadVo vo = new FileUploadVo();
        vo.setFileId(record.getId());
        vo.setFileNo(record.getFileNo());
        vo.setOriginalName(record.getOriginalName());
        vo.setFileSize(record.getFileSize());
        vo.setContentType(record.getContentType());
        vo.setObjectKey(record.getObjectKey());
        vo.setAccessUrl(accessUrl);
        vo.setCreateTime(record.getCreateTime());
        vo.setUploaderId(record.getUploaderId());
        vo.setUploaderName(record.getUploaderName());
        vo.setReused(reused);
        return vo;
    }

    @Override
    public FileRecord requireOwnedActiveRecord(Long fileId, LoginUser currentUser) {
        FileRecord record = requireActiveRecord(fileId);
        if (currentUser == null || currentUser.getUserId() == null
                || !currentUser.getUserId().equals(record.getUploaderId())) {
            throw new BizException("无权删除该文件");
        }
        return record;
    }

    @Override
    public void markDeleted(FileRecord record) {
        // Clear hash so the same content can be uploaded again by this user.
        // Use UpdateWrapper: default FieldStrategy skips null fields.
        lambdaUpdate()
                .eq(FileRecord::getId, record.getId())
                .set(FileRecord::getContentHash, null)
                .set(FileRecord::getStatus, 0)
                .update();
        removeById(record.getId());
    }

    @Override
    public PageResponse<FileUploadVo> pageFiles(FilePageQuery query) {
        FilePageQuery q = query == null ? new FilePageQuery() : query;
        var page = lambdaQuery()
                .eq(FileRecord::getStatus, 1)
                .like(StringUtils.hasText(q.getOriginalName()), FileRecord::getOriginalName, trim(q.getOriginalName()))
                .like(StringUtils.hasText(q.getUploaderName()), FileRecord::getUploaderName, trim(q.getUploaderName()))
                .orderByDesc(FileRecord::getId)
                .page(PageUtils.toPage(q));
        return PageUtils.toResponse(page, record -> toUploadVo(record, refreshAccessUrlQuiet(record), false));
    }

    private String refreshAccessUrlQuiet(FileRecord record) {
        try {
            return minioServer.getAccessUrl(record.getObjectKey());
        } catch (Exception ex) {
            return "";
        }
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }

    private String refreshAccessUrl(FileRecord record) {
        try {
            return minioServer.getAccessUrl(record.getObjectKey());
        } catch (Exception ex) {
            throw new BizException("文件访问链接生成失败");
        }
    }

    private String extractExtension(String filename) {
        if (!StringUtils.hasText(filename) || !filename.contains(".")) {
            return "";
        }
        return filename.substring(filename.lastIndexOf('.')).toLowerCase(Locale.ROOT);
    }
}