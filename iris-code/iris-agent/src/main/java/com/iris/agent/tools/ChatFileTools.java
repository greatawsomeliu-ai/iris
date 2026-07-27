package com.iris.agent.tools;

import cn.hutool.json.JSONUtil;
import com.iris.agent.domain.dto.IrisChatFile;
import com.iris.agent.domain.dto.IrisChatMessage;
import com.iris.agent.memory.RedisChatMemoryStore;
import com.iris.api.file.feign.FileFeignClient;
import com.iris.framework.common.model.ResultUtils;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.agent.tool.ToolMemoryId;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Query files uploaded in the current chat session (metadata already stored in Redis).
 */
@Component("chatFileTools")
@RequiredArgsConstructor
@Slf4j
public class ChatFileTools {

    private final RedisChatMemoryStore redisChatMemoryStore;
    private final FileFeignClient fileFeignClient;

    @Tool("List uploaded files in the current chat session (fileId, originalName, contentType, fileSize, accessUrl). Call when the user asks about a previously uploaded file name, id, or link.")
    public String listSessionUploadedFiles(@ToolMemoryId String memoryId) {
        List<IrisChatFile> files = collectSessionFiles(memoryId);
        if (files.isEmpty()) {
            return "NO_FILES: current session has no uploaded file records.";
        }
        return JSONUtil.toJsonStr(files);
    }

    @Tool("Find uploaded files in the current session by file name keyword (fuzzy match). Returns fileId, originalName, accessUrl.")
    public String findSessionFileByName(@ToolMemoryId String memoryId, String nameKeyword) {
        if (!StringUtils.hasText(nameKeyword)) {
            return "ERROR: nameKeyword is required";
        }
        String key = nameKeyword.trim().toLowerCase(Locale.ROOT);
        List<IrisChatFile> matched = new ArrayList<>();
        for (IrisChatFile file : collectSessionFiles(memoryId)) {
            String name = file.getOriginalName() == null ? "" : file.getOriginalName().toLowerCase(Locale.ROOT);
            if (name.contains(key) || key.contains(name)) {
                matched.add(file);
            }
        }
        if (matched.isEmpty()) {
            return "NO_MATCH: no uploaded file name contains keyword=" + nameKeyword;
        }
        return JSONUtil.toJsonStr(matched);
    }

    @Tool("Get the latest access URL for a file by fileId (presigned URL). Call when the user needs to open/download the file or the stored link may be expired.")
    public String getFileAccessUrl(Long fileId) {
        if (fileId == null || fileId <= 0) {
            return "ERROR: invalid fileId";
        }
        try {
            String url = ResultUtils.unwrap(fileFeignClient.getAccessUrlByFileId(fileId));
            if (!StringUtils.hasText(url)) {
                return "ERROR: empty accessUrl";
            }
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("fileId", fileId);
            payload.put("accessUrl", url);
            return JSONUtil.toJsonStr(payload);
        } catch (Exception e) {
            log.warn("getFileAccessUrl failed, fileId={}: {}", fileId, e.getMessage());
            return "ERROR: query accessUrl failed: " + e.getMessage();
        }
    }

    private List<IrisChatFile> collectSessionFiles(String memoryId) {
        List<IrisChatMessage> messages = redisChatMemoryStore.getIrisMessages(memoryId);
        Map<Long, IrisChatFile> byId = new LinkedHashMap<>();
        for (IrisChatMessage message : messages) {
            if (message == null) {
                continue;
            }
            for (IrisChatFile file : message.allAttachments()) {
                if (file == null || file.getFileId() == null) {
                    continue;
                }
                byId.putIfAbsent(file.getFileId(), copy(file));
            }
        }
        return new ArrayList<>(byId.values());
    }

    private static IrisChatFile copy(IrisChatFile src) {
        return IrisChatFile.builder()
                .fileId(src.getFileId())
                .originalName(src.getOriginalName())
                .contentType(src.getContentType())
                .fileSize(src.getFileSize())
                .accessUrl(src.getAccessUrl())
                .build();
    }
}