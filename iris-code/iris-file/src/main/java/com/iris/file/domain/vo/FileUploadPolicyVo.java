package com.iris.file.domain.vo;

import lombok.Data;

import java.util.List;

@Data
public class FileUploadPolicyVo {
    private long maxFileSize;
    private List<String> allowedExtensions;
    private String accept;
}