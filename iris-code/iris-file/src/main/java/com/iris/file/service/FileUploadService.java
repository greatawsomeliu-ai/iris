package com.iris.file.service;

import com.iris.file.domain.vo.FileUploadPolicyVo;
import com.iris.file.domain.vo.FileUploadVo;
import org.springframework.web.multipart.MultipartFile;

public interface FileUploadService {
    FileUploadPolicyVo getUploadPolicy();

    FileUploadVo upload(MultipartFile file);

    void delete(Long fileId);

    /** Admin can delete any active file. */
    void deleteAsAdmin(Long fileId);
}
