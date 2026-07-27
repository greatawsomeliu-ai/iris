package com.iris.file.service;

import com.iris.file.domain.dto.FilePageQuery;
import com.iris.file.domain.entity.FileRecord;
import com.iris.file.domain.vo.FileUploadVo;
import com.iris.framework.common.model.PageResponse;
import com.iris.framework.security.model.LoginUser;
import org.springframework.web.multipart.MultipartFile;

public interface FileRecordService {
    FileUploadVo getFileDetail(Long fileId);

    String getAccessUrlByFileId(Long fileId);

    String getAccessUrlByFileNo(String fileNo);

    FileRecord findActiveByUploaderAndHash(Long uploaderId, String contentHash);

    FileRecord requireActiveRecord(Long fileId);

    FileRecord createRecord(MultipartFile file, LoginUser currentUser, String objectKey, String contentHash);

    void saveRecord(FileRecord record);

    FileUploadVo toUploadVo(FileRecord record, String accessUrl);

    FileUploadVo toUploadVo(FileRecord record, String accessUrl, boolean reused);

    FileRecord requireOwnedActiveRecord(Long fileId, LoginUser currentUser);

    void markDeleted(FileRecord record);

    PageResponse<FileUploadVo> pageFiles(FilePageQuery query);
}