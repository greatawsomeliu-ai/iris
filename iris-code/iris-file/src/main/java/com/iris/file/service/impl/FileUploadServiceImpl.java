package com.iris.file.service.impl;

import com.iris.file.config.IrisFileProperties;
import com.iris.file.domain.entity.FileRecord;
import com.iris.file.domain.vo.FileUploadPolicyVo;
import com.iris.file.domain.vo.FileUploadVo;
import com.iris.file.service.FileDedupCacheService;
import com.iris.file.service.FileRecordService;
import com.iris.file.service.FileUploadService;
import com.iris.file.service.MinioCleanupService;
import com.iris.file.util.FileContentHasher;
import com.iris.framework.common.exception.BizException;
import com.iris.framework.minio.model.MinioUploadResult;
import com.iris.framework.minio.service.MinioServer;
import com.iris.framework.security.model.LoginUser;
import com.iris.framework.security.rbac.RbacUserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class FileUploadServiceImpl implements FileUploadService {
    private static final String ROUTE_PREFIX = "documents/";

    private final MinioServer minioServer;
    private final FileRecordService fileRecordService;
    private final MinioCleanupService minioCleanupService;
    private final FileDedupCacheService fileDedupCacheService;
    private final IrisFileProperties irisFileProperties;

    @Override
    public FileUploadPolicyVo getUploadPolicy() {
        Set<String> extensions = irisFileProperties.normalizedAllowedExtensions();
        FileUploadPolicyVo vo = new FileUploadPolicyVo();
        vo.setMaxFileSize(irisFileProperties.getMaxFileSize());
        vo.setAllowedExtensions(extensions.stream()
                .sorted(Comparator.naturalOrder())
                .collect(Collectors.toCollection(ArrayList::new)));
        vo.setAccept(String.join(",", vo.getAllowedExtensions()));
        return vo;
    }

    @Override
    public FileUploadVo upload(MultipartFile file) {
        validateFile(file);
        LoginUser currentUser = requireCurrentUser();

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (Exception ex) {
            throw new BizException("读取上传文件失败");
        }
        String contentHash = FileContentHasher.sha256Hex(bytes);

        FileUploadVo reused = tryReuseExisting(currentUser.getUserId(), contentHash);
        if (reused != null) {
            log.info("file upload reused fileId={} uploaderId={} hash={}",
                    reused.getFileId(), currentUser.getUserId(), contentHash);
            return reused;
        }

        MinioUploadResult uploadResult = null;
        try {
            uploadResult = minioServer.upload(
                    new ByteArrayInputStream(bytes),
                    bytes.length,
                    file.getContentType(),
                    file.getOriginalFilename(),
                    ROUTE_PREFIX
            );
            FileRecord record = fileRecordService.createRecord(
                    file, currentUser, uploadResult.getObjectKey(), contentHash);
            fileRecordService.saveRecord(record);
            fileDedupCacheService.put(currentUser.getUserId(), contentHash, record.getId());
            return fileRecordService.toUploadVo(record, uploadResult.getAccessUrl(), false);
        } catch (BizException ex) {
            rollbackUploadedObject(uploadResult);
            // Concurrent same-content upload: fall back to the winner record.
            FileUploadVo raced = tryReuseExisting(currentUser.getUserId(), contentHash);
            if (raced != null) {
                return raced;
            }
            throw ex;
        } catch (Exception ex) {
            rollbackUploadedObject(uploadResult);
            FileUploadVo raced = tryReuseExisting(currentUser.getUserId(), contentHash);
            if (raced != null) {
                return raced;
            }
            log.error("文件上传失败: {}", file.getOriginalFilename(), ex);
            throw new BizException("文件上传失败");
        }
    }

    @Override
    public void delete(Long fileId) {
        LoginUser currentUser = requireCurrentUser();
        FileRecord record = fileRecordService.requireOwnedActiveRecord(fileId, currentUser);
        String objectKey = record.getObjectKey();
        String contentHash = record.getContentHash();
        // Clear hash index first, then soft-delete; MinIO object cleaned async.
        fileDedupCacheService.evict(currentUser.getUserId(), contentHash);
        fileRecordService.markDeleted(record);
        minioCleanupService.deleteObjectAsync(objectKey);
    }

    @Override
    public void deleteAsAdmin(Long fileId) {
        FileRecord record = fileRecordService.requireActiveRecord(fileId);
        String objectKey = record.getObjectKey();
        String contentHash = record.getContentHash();
        if (record.getUploaderId() != null) {
            fileDedupCacheService.evict(record.getUploaderId(), contentHash);
        }
        fileRecordService.markDeleted(record);
        minioCleanupService.deleteObjectAsync(objectKey);
    }

    private FileUploadVo tryReuseExisting(Long uploaderId, String contentHash) {
        Long cachedId = fileDedupCacheService.getFileId(uploaderId, contentHash).orElse(null);
        if (cachedId != null) {
            try {
                FileRecord cached = fileRecordService.requireActiveRecord(cachedId);
                if (uploaderId.equals(cached.getUploaderId())
                        && contentHash.equalsIgnoreCase(cached.getContentHash())) {
                    return fileRecordService.toUploadVo(cached, refreshUrl(cached), true);
                }
            } catch (BizException ignored) {
                fileDedupCacheService.evict(uploaderId, contentHash);
            }
        }
        FileRecord existing = fileRecordService.findActiveByUploaderAndHash(uploaderId, contentHash);
        if (existing == null) {
            return null;
        }
        fileDedupCacheService.put(uploaderId, contentHash, existing.getId());
        return fileRecordService.toUploadVo(existing, refreshUrl(existing), true);
    }

    private String refreshUrl(FileRecord record) {
        return fileRecordService.getAccessUrlByFileId(record.getId());
    }

    private LoginUser requireCurrentUser() {
        LoginUser currentUser = RbacUserContext.currentUser();
        if (currentUser == null || currentUser.getUserId() == null) {
            throw new BizException("未登录，无法上传文件");
        }
        return currentUser;
    }

    private void rollbackUploadedObject(MinioUploadResult uploadResult) {
        if (uploadResult == null) {
            return;
        }
        try {
            minioServer.deleteObject(uploadResult.getObjectKey());
        } catch (Exception ex) {
            log.warn("回滚 MinIO 文件失败, objectKey={}", uploadResult.getObjectKey(), ex);
        }
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException("上传文件不能为空");
        }
        if (file.getSize() > irisFileProperties.getMaxFileSize()) {
            throw new BizException("文件大小不能超过 "
                    + (irisFileProperties.getMaxFileSize() / (1024 * 1024)) + "MB");
        }
        String extension = extractExtension(file.getOriginalFilename());
        if (!irisFileProperties.normalizedAllowedExtensions().contains(extension)) {
            throw new BizException("不支持的文件类型");
        }
    }

    private String extractExtension(String filename) {
        if (!StringUtils.hasText(filename) || !filename.contains(".")) {
            return "";
        }
        return filename.substring(filename.lastIndexOf('.')).toLowerCase(Locale.ROOT);
    }
}
