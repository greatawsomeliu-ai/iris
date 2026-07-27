package com.iris.api.feign.fallback;

import com.iris.api.file.feign.FileFeignClient;
import com.iris.framework.common.model.Result;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

@Component
public class FileFeignClientFallbackFactory implements FallbackFactory<FileFeignClient> {
    @Override
    public FileFeignClient create(Throwable cause) {
        return new FileFeignClient() {
            @Override
            public Result<String> getAccessUrlByFileId(Long fileId) {
                // 空串作为默认数据，调用方需自行判断；unwrap 仍拿得到值
                return FeignFallbackSupport.defaultData("iris-file", "getAccessUrlByFileId", "", cause);
            }

            @Override
            public Result<String> getAccessUrlByFileNo(String fileNo) {
                return FeignFallbackSupport.defaultData("iris-file", "getAccessUrlByFileNo", "", cause);
            }
        };
    }
}