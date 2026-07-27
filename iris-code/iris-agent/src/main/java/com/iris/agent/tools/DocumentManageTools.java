package com.iris.agent.tools;

import cn.hutool.json.JSONUtil;
import com.iris.agent.domain.enums.DocumentDocType;
import com.iris.api.document.dto.CreateDocumentRequest;
import com.iris.api.document.dto.UpdateDocumentRequest;
import com.iris.api.document.feign.DocumentFeignClient;
import com.iris.framework.common.model.ResultUtils;
import dev.langchain4j.agent.tool.Tool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component("documentManageTools")
@RequiredArgsConstructor
@Slf4j
public class DocumentManageTools {
    private final DocumentFeignClient documentFeignClient;

    @Tool("""
            Create a draft document. Requires title and fileId.
            Optional docType: accept Chinese label (\u901a\u7528/\u5408\u540c/\u62a5\u544a) or English code (GENERAL/CONTRACT/REPORT); default \u901a\u7528(GENERAL).
            """)
    public String createDocument(String title, Long fileId, String docType) {
        DocumentDocType type = DocumentDocType.fromUserInput(docType);
        CreateDocumentRequest request = new CreateDocumentRequest();
        request.setTitle(title);
        request.setFileId(fileId);
        request.setDocType(type.getCode());
        return JSONUtil.toJsonStr(ResultUtils.unwrap(documentFeignClient.create(request)));
    }

    @Tool("""
            Update a draft or rejected document. Requires documentId, title, fileId.
            Optional docType: Chinese label or English code; default \u901a\u7528(GENERAL).
            """)
    public String updateDocument(Long documentId, String title, Long fileId, String docType) {
        DocumentDocType type = DocumentDocType.fromUserInput(docType);
        UpdateDocumentRequest request = new UpdateDocumentRequest();
        request.setTitle(title);
        request.setFileId(fileId);
        request.setDocType(type.getCode());
        return JSONUtil.toJsonStr(ResultUtils.unwrap(documentFeignClient.update(documentId, request)));
    }

    @Tool("Get document detail by documentId.")
    public String getDocument(Long documentId) {
        return JSONUtil.toJsonStr(ResultUtils.unwrap(documentFeignClient.detail(documentId)));
    }

    @Tool("List documents owned by the current user.")
    public String listMyDocuments() {
        return JSONUtil.toJsonStr(ResultUtils.unwrap(documentFeignClient.listMine()));
    }

    @Tool("Submit a document for review. This triggers AI auto-review via MQ. Requires documentId.")
    public String submitDocument(Long documentId) {
        return JSONUtil.toJsonStr(ResultUtils.unwrap(documentFeignClient.submit(documentId)));
    }

    @Tool("Cancel an in-review document submission. Requires documentId.")
    public String cancelDocumentSubmit(Long documentId) {
        return JSONUtil.toJsonStr(ResultUtils.unwrap(documentFeignClient.cancel(documentId)));
    }

    @Tool("List review logs for a document. Requires documentId.")
    public String listDocumentLogs(Long documentId) {
        return JSONUtil.toJsonStr(ResultUtils.unwrap(documentFeignClient.listLogs(documentId)));
    }
}