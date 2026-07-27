package com.iris.document.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.iris.document.domain.entity.DocDocument;
import com.iris.document.domain.entity.DocReviewLog;
import com.iris.document.domain.entity.DocReviewTask;
import com.iris.document.domain.vo.DocReviewLogVo;
import com.iris.document.domain.vo.DocReviewTaskVo;
import com.iris.document.domain.vo.DocumentVo;
import com.iris.document.enums.ReviewAction;
import com.iris.document.enums.ReviewTaskStatus;
import com.iris.document.mapper.DocDocumentMapper;
import com.iris.document.mapper.DocReviewLogMapper;
import com.iris.document.mapper.DocReviewTaskMapper;
import com.iris.framework.common.exception.BizException;
import com.iris.framework.security.model.LoginUser;
import com.iris.framework.security.rbac.RbacUserContext;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
public class DocumentSupport extends ServiceImpl<DocDocumentMapper, DocDocument> {
    @Getter
    private final DocReviewTaskMapper reviewTaskMapper;
    @Getter
    private final DocReviewLogMapper reviewLogMapper;

    public DocDocument requireDocument(Long id) {
        DocDocument document = getById(id);
        if (document == null) {
            throw new BizException("文档不存在");
        }
        return document;
    }

    public void assertOwner(DocDocument document, LoginUser user) {
        if (!user.getUserId().equals(document.getOwnerId())) {
            throw new BizException("无权操作该文档");
        }
    }

    public LoginUser requireCurrentUser() {
        LoginUser user = RbacUserContext.currentUser();
        if (user == null || user.getUserId() == null) {
            throw new BizException("未登录");
        }
        return user;
    }

    public String newNo() {
        return String.valueOf(System.currentTimeMillis());
    }

    public DocReviewTask findPendingTask(Long documentId) {
        return reviewTaskMapper.selectOne(new LambdaQueryWrapper<DocReviewTask>()
                .eq(DocReviewTask::getDocumentId, documentId)
                .eq(DocReviewTask::getStatus, ReviewTaskStatus.PENDING)
                .last("LIMIT 1"));
    }

    public void cancelPendingTasks(Long documentId) {
        List<DocReviewTask> pendingTasks = reviewTaskMapper.selectList(new LambdaQueryWrapper<DocReviewTask>()
                .eq(DocReviewTask::getDocumentId, documentId)
                .eq(DocReviewTask::getStatus, ReviewTaskStatus.PENDING));
        for (DocReviewTask pending : pendingTasks) {
            pending.setStatus(ReviewTaskStatus.CANCELLED);
            pending.setFinishTime(LocalDateTime.now());
            reviewTaskMapper.updateById(pending);
        }
    }

    public void addLog(Long reviewId, Long documentId, ReviewAction action, LoginUser user, String remark) {
        DocReviewLog log = new DocReviewLog();
        log.setReviewId(reviewId);
        log.setDocumentId(documentId);
        log.setAction(action);
        log.setOperatorId(user.getUserId());
        log.setOperatorName(user.getUsername());
        log.setRemark(remark);
        log.setCreateTime(LocalDateTime.now());
        reviewLogMapper.insert(log);
    }

    public DocumentVo toDocumentVo(DocDocument document) {
        DocumentVo vo = new DocumentVo();
        vo.setId(document.getId());
        vo.setDocNo(document.getDocNo());
        vo.setTitle(document.getTitle());
        vo.setFileId(document.getFileId());
        vo.setDocType(document.getDocType());
        vo.setStatus(document.getStatus());
        vo.setOwnerId(document.getOwnerId());
        vo.setOwnerName(document.getOwnerName());
        vo.setCreateTime(document.getCreateTime());
        vo.setUpdateTime(document.getUpdateTime());
        DocReviewTask pending = findPendingTask(document.getId());
        if (pending != null) {
            vo.setCurrentReviewId(pending.getId());
        }
        return vo;
    }

    public DocReviewTaskVo toReviewTaskVo(DocReviewTask task) {
        DocReviewTaskVo vo = new DocReviewTaskVo();
        vo.setId(task.getId());
        vo.setReviewNo(task.getReviewNo());
        vo.setDocumentId(task.getDocumentId());
        vo.setStatus(task.getStatus());
        vo.setSubmitterId(task.getSubmitterId());
        vo.setSubmitterName(task.getSubmitterName());
        vo.setReviewerId(task.getReviewerId());
        vo.setReviewerName(task.getReviewerName());
        vo.setComment(task.getComment());
        vo.setSubmitTime(task.getSubmitTime());
        vo.setFinishTime(task.getFinishTime());
        DocDocument document = getById(task.getDocumentId());
        if (document != null) {
            vo.setDocumentTitle(document.getTitle());
            vo.setFileId(document.getFileId());
            vo.setDocType(document.getDocType());
        }
        return vo;
    }

    public DocReviewLogVo toLogVo(DocReviewLog log) {
        DocReviewLogVo vo = new DocReviewLogVo();
        vo.setId(log.getId());
        vo.setReviewId(log.getReviewId());
        vo.setDocumentId(log.getDocumentId());
        vo.setAction(log.getAction());
        vo.setOperatorId(log.getOperatorId());
        vo.setOperatorName(log.getOperatorName());
        vo.setRemark(log.getRemark());
        vo.setCreateTime(log.getCreateTime());
        return vo;
    }
}
