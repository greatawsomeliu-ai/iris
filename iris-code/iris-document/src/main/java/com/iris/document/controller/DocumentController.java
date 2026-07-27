package com.iris.document.controller;

import com.github.xiaoymin.knife4j.annotations.ApiSupport;
import com.iris.document.domain.dto.CreateDocumentRequest;
import com.iris.document.domain.dto.DocumentPageQuery;
import com.iris.document.domain.dto.UpdateDocumentRequest;
import com.iris.document.domain.vo.DocumentVo;
import com.iris.document.service.DocumentService;
import com.iris.framework.common.model.PageResponse;
import com.iris.framework.common.model.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/document")
@Tag(name = "文档管理")
@RequiredArgsConstructor
@ApiSupport(author = "IRIS")
public class DocumentController {
    private final DocumentService documentService;

    @PostMapping
    @PreAuthorize("hasAnyAuthority('*', 'document:create')")
    @Operation(summary = "创建文档")
    public Result<DocumentVo> create(@RequestBody CreateDocumentRequest request) {
        return Result.success(documentService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('*', 'document:create')")
    @Operation(summary = "编辑文档")
    public Result<DocumentVo> update(@PathVariable Long id, @RequestBody UpdateDocumentRequest request) {
        return Result.success(documentService.update(id, request));
    }

    @GetMapping("/mine")
    @PreAuthorize("hasAnyAuthority('*', 'document:view')")
    @Operation(summary = "我的文档列表")
    public Result<List<DocumentVo>> mine() {
        return Result.success(documentService.listMine());
    }

    @GetMapping("/admin/page")
    @PreAuthorize("hasAnyAuthority('*') or hasRole('ADMIN')")
    @Operation(summary = "管理员分页查询全部文档")
    public Result<PageResponse<DocumentVo>> pageAll(DocumentPageQuery query) {
        return Result.success(documentService.pageAll(query));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('*', 'document:view')")
    @Operation(summary = "文档详情")
    public Result<DocumentVo> detail(@PathVariable Long id) {
        return Result.success(documentService.getDetail(id));
    }

    @PostMapping("/{id}/archive")
    @PreAuthorize("hasAnyAuthority('*', 'document:create')")
    @Operation(summary = "归档文档")
    public Result<DocumentVo> archive(@PathVariable Long id) {
        return Result.success(documentService.archive(id));
    }
}
