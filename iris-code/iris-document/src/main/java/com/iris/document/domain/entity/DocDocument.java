package com.iris.document.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.iris.document.enums.DocumentStatus;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("doc_document")
public class DocDocument {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String docNo;
    private String title;
    private Long fileId;
    private String docType;
    private DocumentStatus status;
    private Long ownerId;
    private String ownerName;
    @TableLogic
    private Integer isDeleted;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}