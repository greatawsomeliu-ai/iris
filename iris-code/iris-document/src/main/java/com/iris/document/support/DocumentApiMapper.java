package com.iris.document.support;

import com.iris.api.document.vo.DocReviewLogVo;
import com.iris.api.document.vo.DocReviewTaskVo;
import com.iris.api.document.vo.DocumentVo;
import com.iris.framework.common.model.PageResponse;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

public final class DocumentApiMapper {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    private DocumentApiMapper() {
    }

    public static DocumentVo toApi(com.iris.document.domain.vo.DocumentVo src) {
        if (src == null) {
            return null;
        }
        DocumentVo vo = new DocumentVo();
        vo.setId(src.getId());
        vo.setDocNo(src.getDocNo());
        vo.setTitle(src.getTitle());
        vo.setFileId(src.getFileId());
        vo.setDocType(src.getDocType());
        vo.setStatus(src.getStatus() == null ? null : src.getStatus().getCode());
        vo.setOwnerId(src.getOwnerId());
        vo.setOwnerName(src.getOwnerName());
        vo.setCurrentReviewId(src.getCurrentReviewId());
        vo.setCreateTime(format(src.getCreateTime()));
        vo.setUpdateTime(format(src.getUpdateTime()));
        return vo;
    }

    public static DocReviewTaskVo toApi(com.iris.document.domain.vo.DocReviewTaskVo src) {
        if (src == null) {
            return null;
        }
        DocReviewTaskVo vo = new DocReviewTaskVo();
        vo.setId(src.getId());
        vo.setReviewNo(src.getReviewNo());
        vo.setDocumentId(src.getDocumentId());
        vo.setDocumentTitle(src.getDocumentTitle());
        vo.setFileId(src.getFileId());
        vo.setDocType(src.getDocType());
        vo.setStatus(src.getStatus() == null ? null : src.getStatus().getCode());
        vo.setSubmitterId(src.getSubmitterId());
        vo.setSubmitterName(src.getSubmitterName());
        vo.setReviewerId(src.getReviewerId());
        vo.setReviewerName(src.getReviewerName());
        vo.setComment(src.getComment());
        vo.setSubmitTime(format(src.getSubmitTime()));
        vo.setFinishTime(format(src.getFinishTime()));
        return vo;
    }

    public static DocReviewLogVo toApi(com.iris.document.domain.vo.DocReviewLogVo src) {
        if (src == null) {
            return null;
        }
        DocReviewLogVo vo = new DocReviewLogVo();
        vo.setId(src.getId());
        vo.setReviewId(src.getReviewId());
        vo.setDocumentId(src.getDocumentId());
        vo.setAction(src.getAction() == null ? null : src.getAction().getCode());
        vo.setOperatorId(src.getOperatorId());
        vo.setOperatorName(src.getOperatorName());
        vo.setRemark(src.getRemark());
        vo.setCreateTime(format(src.getCreateTime()));
        return vo;
    }

    public static PageResponse<DocReviewTaskVo> toApiPage(
            PageResponse<com.iris.document.domain.vo.DocReviewTaskVo> src) {
        PageResponse<DocReviewTaskVo> page = new PageResponse<>();
        if (src == null) {
            return page;
        }
        page.setTotal(src.getTotal());
        page.setPageNo(src.getPageNo());
        page.setPageSize(src.getPageSize());
        List<com.iris.document.domain.vo.DocReviewTaskVo> list = src.getList();
        page.setList(list == null ? List.of() : list.stream().map(DocumentApiMapper::toApi).collect(Collectors.toList()));
        return page;
    }

    public static com.iris.document.domain.dto.CreateDocumentRequest toLocalCreate(
            com.iris.api.document.dto.CreateDocumentRequest src) {
        com.iris.document.domain.dto.CreateDocumentRequest dst = new com.iris.document.domain.dto.CreateDocumentRequest();
        if (src != null) {
            BeanUtils.copyProperties(src, dst);
        }
        return dst;
    }

    public static com.iris.document.domain.dto.UpdateDocumentRequest toLocalUpdate(
            com.iris.api.document.dto.UpdateDocumentRequest src) {
        com.iris.document.domain.dto.UpdateDocumentRequest dst = new com.iris.document.domain.dto.UpdateDocumentRequest();
        if (src != null) {
            BeanUtils.copyProperties(src, dst);
        }
        return dst;
    }

    public static com.iris.document.domain.dto.ReviewActionRequest toLocalReviewAction(
            com.iris.api.document.dto.ReviewActionRequest src) {
        com.iris.document.domain.dto.ReviewActionRequest dst = new com.iris.document.domain.dto.ReviewActionRequest();
        if (src != null) {
            BeanUtils.copyProperties(src, dst);
        }
        return dst;
    }

    public static com.iris.document.domain.dto.DocReviewQuery toLocalQuery(
            com.iris.api.document.dto.DocReviewQuery src) {
        com.iris.document.domain.dto.DocReviewQuery dst = new com.iris.document.domain.dto.DocReviewQuery();
        if (src != null) {
            dst.setPageNo(src.getPageNo());
            dst.setPageSize(src.getPageSize());
            dst.setReviewNo(src.getReviewNo());
            dst.setDocumentTitle(src.getDocumentTitle());
        }
        return dst;
    }

    private static String format(LocalDateTime time) {
        return time == null ? null : FMT.format(time);
    }
}
