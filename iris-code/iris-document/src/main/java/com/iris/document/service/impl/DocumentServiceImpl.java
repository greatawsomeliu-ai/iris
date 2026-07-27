package com.iris.document.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.iris.document.domain.dto.CreateDocumentRequest;
import com.iris.document.domain.dto.DocumentPageQuery;
import com.iris.document.domain.dto.UpdateDocumentRequest;
import com.iris.document.domain.entity.DocDocument;
import com.iris.document.domain.vo.DocumentVo;
import com.iris.document.enums.DocumentStatus;
import com.iris.document.service.DocumentService;
import com.iris.document.support.DocumentCaseIndexPublisher;
import com.iris.document.support.DocumentSupport;
import com.iris.framework.common.exception.BizException;
import com.iris.framework.common.model.PageResponse;
import com.iris.framework.mybatis.util.PageUtils;
import com.iris.framework.security.model.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DocumentServiceImpl implements DocumentService {
    private final DocumentSupport documentSupport;
    private final DocumentCaseIndexPublisher caseIndexPublisher;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DocumentVo create(CreateDocumentRequest request) {
        if (request == null || !StringUtils.hasText(request.getTitle())) {
            throw new BizException("文档标题不能为空");
        }
        if (request.getFileId() == null) {
            throw new BizException("fileId 不能为空");
        }
        LoginUser user = documentSupport.requireCurrentUser();
        DocDocument document = new DocDocument();
        document.setDocNo(documentSupport.newNo());
        document.setTitle(request.getTitle().trim());
        document.setFileId(request.getFileId());
        document.setDocType(StringUtils.hasText(request.getDocType()) ? request.getDocType().trim() : "GENERAL");
        document.setStatus(DocumentStatus.DRAFT);
        document.setOwnerId(user.getUserId());
        document.setOwnerName(user.getUsername());
        documentSupport.save(document);
        return documentSupport.toDocumentVo(document);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DocumentVo update(Long id, UpdateDocumentRequest request) {
        if (request == null || !StringUtils.hasText(request.getTitle())) {
            throw new BizException("文档标题不能为空");
        }
        if (request.getFileId() == null) {
            throw new BizException("fileId 不能为空");
        }
        LoginUser user = documentSupport.requireCurrentUser();
        DocDocument document = documentSupport.requireDocument(id);
        documentSupport.assertOwner(document, user);
        if (!DocumentStatus.DRAFT.equals(document.getStatus())
                && !DocumentStatus.REJECTED.equals(document.getStatus())) {
            throw new BizException("仅草稿或已驳回文档可编辑");
        }
        document.setTitle(request.getTitle().trim());
        document.setFileId(request.getFileId());
        document.setDocType(StringUtils.hasText(request.getDocType()) ? request.getDocType().trim() : "GENERAL");
        documentSupport.updateById(document);
        return documentSupport.toDocumentVo(document);
    }

    @Override
    public DocumentVo getDetail(Long id) {
        return documentSupport.toDocumentVo(documentSupport.requireDocument(id));
    }

    @Override
    public List<DocumentVo> listMine() {
        LoginUser user = documentSupport.requireCurrentUser();
        return documentSupport.list(new LambdaQueryWrapper<DocDocument>()
                        .eq(DocDocument::getOwnerId, user.getUserId())
                        .orderByDesc(DocDocument::getCreateTime))
                .stream()
                .map(documentSupport::toDocumentVo)
                .collect(Collectors.toList());
    }

    @Override
    public PageResponse<DocumentVo> pageAll(DocumentPageQuery query) {
        DocumentPageQuery q = query == null ? new DocumentPageQuery() : query;
        String docNo = StringUtils.hasText(q.getDocNo()) ? q.getDocNo().trim() : null;
        String title = StringUtils.hasText(q.getTitle()) ? q.getTitle().trim() : null;
        String ownerName = StringUtils.hasText(q.getOwnerName()) ? q.getOwnerName().trim() : null;
        DocumentStatus status = parseDocumentStatus(q.getStatus());

        var page = documentSupport.lambdaQuery()
                .like(docNo != null, DocDocument::getDocNo, docNo)
                .like(title != null, DocDocument::getTitle, title)
                .like(ownerName != null, DocDocument::getOwnerName, ownerName)
                .eq(status != null, DocDocument::getStatus, status)
                .orderByDesc(DocDocument::getCreateTime)
                .page(PageUtils.toPage(q));
        return PageUtils.toResponse(page, documentSupport::toDocumentVo);
    }

    private DocumentStatus parseDocumentStatus(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        try {
            return DocumentStatus.valueOf(raw.trim());
        } catch (IllegalArgumentException ex) {
            throw new BizException("无效的文档状态");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DocumentVo archive(Long documentId) {
        LoginUser user = documentSupport.requireCurrentUser();
        DocDocument document = documentSupport.requireDocument(documentId);
        documentSupport.assertOwner(document, user);
        if (!DocumentStatus.APPROVED.equals(document.getStatus())) {
            throw new BizException("仅已通过文档可归档");
        }
        document.setStatus(DocumentStatus.ARCHIVED);
        documentSupport.updateById(document);
        caseIndexPublisher.publishAfterCommit(document);
        return documentSupport.toDocumentVo(document);
    }
}
