package com.iris.file.controller;

import com.github.xiaoymin.knife4j.annotations.ApiSupport;
import com.iris.file.service.FileRecordService;
import com.iris.framework.common.model.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 仅供微服务内部（Feign）调用的文件接口，不应通过网关对外暴露。
 */
@RestController
@RequestMapping("/internal/file")
@Tag(name = "文件服务 - 内部接口")
@RequiredArgsConstructor
@ApiSupport(author = "IRIS")
public class InternalFileController {

    private final FileRecordService fileRecordService;

    @GetMapping("/access-url/by-id/{fileId}")
    @Operation(summary = "按文件主键 ID 获取访问链接")
    public Result<String> getAccessUrlByFileId(@PathVariable Long fileId) {
        return Result.success(fileRecordService.getAccessUrlByFileId(fileId));
    }

    @GetMapping("/access-url/{fileNo}")
    @Operation(summary = "按文件业务编号获取访问链接")
    public Result<String> getAccessUrlByFileNo(@PathVariable String fileNo) {
        return Result.success(fileRecordService.getAccessUrlByFileNo(fileNo));
    }
}
