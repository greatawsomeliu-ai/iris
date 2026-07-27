package com.iris.framework.extract;

import com.iris.framework.common.exception.BizException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

@Slf4j
public class FileContentDownloader {
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public byte[] download(String accessUrl) {
        if (!StringUtils.hasText(accessUrl)) {
            throw new BizException("文件访问链接为空");
        }
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(accessUrl))
                    .timeout(Duration.ofSeconds(60))
                    .GET()
                    .build();
            HttpResponse<byte[]> response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new BizException("下载文件失败, status=" + response.statusCode());
            }
            byte[] body = response.body();
            if (body == null || body.length == 0) {
                throw new BizException("下载文件为空");
            }
            return body;
        } catch (BizException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("download file failed, url={}", accessUrl, ex);
            throw new BizException("下载文件失败");
        }
    }
}
