package com.iris.file.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("file_record")
public class FileRecord {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String fileNo;
    private String originalName;
    private String objectKey;
    private String bucketName;
    private String contentType;
    private Long fileSize;
    private String fileSuffix;
    /** SHA-256 hex of file bytes; null after soft-delete so the same content can be uploaded again. */
    private String contentHash;
    private String storageType;
    private Long uploaderId;
    private String uploaderName;
    private Integer status;
    @TableLogic
    private Integer isDeleted;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
