package com.iris.document.service;

import com.iris.document.domain.dto.CreateDocumentRequest;
import com.iris.document.domain.dto.DocumentPageQuery;
import com.iris.document.domain.dto.UpdateDocumentRequest;
import com.iris.document.domain.vo.DocumentVo;
import com.iris.framework.common.model.PageResponse;

import java.util.List;

public interface DocumentService {
    DocumentVo create(CreateDocumentRequest request);

    DocumentVo update(Long id, UpdateDocumentRequest request);

    DocumentVo getDetail(Long id);

    List<DocumentVo> listMine();

    /** 管理员：分页查询全部文档 */
    PageResponse<DocumentVo> pageAll(DocumentPageQuery query);

    DocumentVo archive(Long documentId);
}
