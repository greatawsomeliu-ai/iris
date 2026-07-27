from pathlib import Path

files = {}

files[Path(r"D:\IRIS\iris-code\iris-api\src\main\java\com\iris\api\file\feign\FileFeignClient.java")] = """package com.iris.api.file.feign;

import com.iris.api.feign.InternalTokenFeignConfig;
import com.iris.framework.common.model.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * iris-file 内部文件访问 Feign。
 */
@FeignClient(
        name = "iris-file",
        contextId = "fileFeignClient",
        configuration = InternalTokenFeignConfig.class
)
public interface FileFeignClient {

    /**
     * 按文件业务编号获取访问 URL（预签名链接）。
     */
    @GetMapping("/internal/file/access-url/{fileNo}")
    Result<String> getAccessUrlByFileNo(@PathVariable("fileNo") String fileNo);
}
"""

files[Path(r"D:\IRIS\iris-code\iris-file\src\main\java\com\iris\file\controller\InternalFileController.java")] = """package com.iris.file.controller;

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

    @GetMapping("/access-url/{fileNo}")
    @Operation(summary = "按文件业务编号获取访问链接")
    public Result<String> getAccessUrlByFileNo(@PathVariable String fileNo) {
        return Result.success(fileRecordService.getAccessUrlByFileNo(fileNo));
    }
}
"""

files[Path(r"D:\IRIS\iris-code\iris-file\src\main\java\com\iris\file\service\FileRecordService.java")] = """package com.iris.file.service;

import com.iris.file.domain.entity.FileRecord;
import com.iris.file.domain.vo.FileUploadVo;
import com.iris.framework.security.model.LoginUser;
import org.springframework.web.multipart.MultipartFile;

public interface FileRecordService {
    FileUploadVo getFileDetail(Long fileId);

    /**
     * 按文件业务编号生成访问 URL（预签名链接）。
     */
    String getAccessUrlByFileNo(String fileNo);

    FileRecord createRecord(MultipartFile file, LoginUser currentUser, String objectKey);

    void saveRecord(FileRecord record);

    FileUploadVo toUploadVo(FileRecord record, String accessUrl);

    FileRecord requireOwnedActiveRecord(Long fileId, LoginUser currentUser);

    void markDeleted(FileRecord record);
}
"""

for path, content in files.items():
    path.write_text(content, encoding="utf-8", newline="\n")
    raw = path.read_bytes()
    nul = b"\x00" in raw[:80]
    print(f"ok nul={nul} size={len(raw)} {path.name}")
