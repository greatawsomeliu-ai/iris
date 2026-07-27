package com.iris.file.controller;

import com.github.xiaoymin.knife4j.annotations.ApiSupport;
import com.iris.file.domain.dto.FilePageQuery;
import com.iris.file.domain.vo.FileUploadPolicyVo;
import com.iris.file.domain.vo.FileUploadVo;
import com.iris.file.service.FileRecordService;
import com.iris.file.service.FileUploadService;
import com.iris.framework.common.model.PageResponse;
import com.iris.framework.common.model.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RequestMapping("/upload")
@RestController
@Tag(name = "文件上传")
@RequiredArgsConstructor
@ApiSupport(author = "IRIS")
public class FileUploadController {
    private final FileUploadService fileUploadService;
    private final FileRecordService fileRecordService;

    @GetMapping("/policy")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "上传策略（允许扩展名与大小限制）")
    public Result<FileUploadPolicyVo> policy() {
        return Result.success(fileUploadService.getUploadPolicy());
    }

    @GetMapping("/admin/page")
    @PreAuthorize("hasAnyAuthority('*') or hasRole('ADMIN')")
    @Operation(summary = "管理员分页查询文件")
    public Result<PageResponse<FileUploadVo>> page(FilePageQuery query) {
        return Result.success(fileRecordService.pageFiles(query));
    }

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "文件上传")
    public Result<FileUploadVo> upload(@RequestPart("file") MultipartFile file) {
        return Result.success(fileUploadService.upload(file));
    }

    @GetMapping("/{fileId:\\d+}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "查询文件详情并刷新访问链接")
    public Result<FileUploadVo> detail(@PathVariable Long fileId) {
        return Result.success(fileRecordService.getFileDetail(fileId));
    }

    @DeleteMapping("/{fileId:\\d+}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "删除自己的文件（先逻辑删除，MinIO 异步清理）")
    public Result<Void> delete(@PathVariable Long fileId) {
        fileUploadService.delete(fileId);
        return Result.success();
    }

    @DeleteMapping("/admin/{fileId:\\d+}")
    @PreAuthorize("hasAnyAuthority('*') or hasRole('ADMIN')")
    @Operation(summary = "管理员删除任意文件")
    public Result<Void> deleteAsAdmin(@PathVariable Long fileId) {
        fileUploadService.deleteAsAdmin(fileId);
        return Result.success();
    }
}