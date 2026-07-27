package com.iris.api.file.feign;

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
     * 按文件主键 ID 获取访问 URL（预签名链接）。
     * 文档表通过 fileId 关联文件，优先使用本方法。
     */
    @GetMapping("/internal/file/access-url/by-id/{fileId}")
    Result<String> getAccessUrlByFileId(@PathVariable("fileId") Long fileId);

    /**
     * 按文件业务编号获取访问 URL（预签名链接）。
     */
    @GetMapping("/internal/file/access-url/{fileNo}")
    Result<String> getAccessUrlByFileNo(@PathVariable("fileNo") String fileNo);
}
