package com.iris.document.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.iris.api.document.mq.DocumentReviewMqMessage;
import com.iris.api.document.dto.AiReviewDecisionRequest;
import com.iris.document.domain.dto.DocReviewQuery;
import com.iris.document.domain.dto.ReviewActionRequest;
import com.iris.document.domain.entity.DocDocument;
import com.iris.document.domain.entity.DocReviewLog;
import com.iris.document.domain.entity.DocReviewTask;
import com.iris.document.domain.vo.DocReviewLogVo;
import com.iris.document.domain.vo.DocReviewTaskVo;
import com.iris.document.domain.vo.DocumentVo;
import com.iris.document.enums.DocumentStatus;
import com.iris.document.enums.ReviewAction;
import com.iris.document.enums.ReviewTaskStatus;
import com.iris.document.properties.RabbitMqProperties;
import com.iris.document.service.DocumentReviewService;
import com.iris.document.support.DocumentCaseIndexPublisher;
import com.iris.document.support.DocumentSupport;
import com.iris.framework.common.exception.BizException;
import com.iris.framework.common.model.PageResponse;
import com.iris.framework.mybatis.util.PageUtils;
import com.iris.framework.rabbitmq.client.RabbitClient;
import com.iris.framework.security.model.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DocumentReviewServiceImpl implements DocumentReviewService {
    private final DocumentSupport documentSupport;
    private final RabbitClient rabbitClient;
    private final RabbitMqProperties rabbitMqProperties;
    private final DocumentCaseIndexPublisher caseIndexPublisher;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DocumentVo submit(Long documentId) {
        LoginUser user = documentSupport.requireCurrentUser();
        DocDocument document = documentSupport.requireDocument(documentId);
        documentSupport.assertOwner(document, user);
        if (!DocumentStatus.DRAFT.equals(document.getStatus()) && !DocumentStatus.REJECTED.equals(document.getStatus())) {
            throw new BizException("当前状态不可提交审核");
        }
        documentSupport.cancelPendingTasks(documentId);

        DocReviewTask task = new DocReviewTask();
        task.setReviewNo(documentSupport.newNo());
        task.setDocumentId(documentId);
        task.setStatus(ReviewTaskStatus.PENDING);
        task.setSubmitterId(user.getUserId());
        task.setSubmitterName(user.getUsername());
        task.setSubmitTime(LocalDateTime.now());
        documentSupport.getReviewTaskMapper().insert(task);

        document.setStatus(DocumentStatus.IN_REVIEW);
        documentSupport.updateById(document);
        documentSupport.addLog(task.getId(), documentId, ReviewAction.SUBMIT, user, "提交审核");
        publishReviewSubmittedMessage(document, task.getId());
        return documentSupport.toDocumentVo(document);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DocumentVo cancel(Long documentId) {
        LoginUser user = documentSupport.requireCurrentUser();
        DocDocument document = documentSupport.requireDocument(documentId);
        documentSupport.assertOwner(document, user);
        if (!DocumentStatus.IN_REVIEW.equals(document.getStatus())) {
            throw new BizException("当前状态不可撤销审核");
        }
        DocReviewTask pending = documentSupport.findPendingTask(documentId);
        if (pending != null) {
            pending.setStatus(ReviewTaskStatus.CANCELLED);
            pending.setFinishTime(LocalDateTime.now());
            documentSupport.getReviewTaskMapper().updateById(pending);
            documentSupport.addLog(pending.getId(), documentId, ReviewAction.CANCEL, user, "撤销审核");
        }
        document.setStatus(DocumentStatus.DRAFT);
        documentSupport.updateById(document);
        return documentSupport.toDocumentVo(document);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DocReviewTaskVo approve(Long reviewId, ReviewActionRequest request) {
        return finishReview(reviewId, ReviewTaskStatus.APPROVED, DocumentStatus.ARCHIVED, ReviewAction.APPROVE, request, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DocReviewTaskVo reject(Long reviewId, ReviewActionRequest request) {
        return finishReview(reviewId, ReviewTaskStatus.REJECTED, DocumentStatus.REJECTED, ReviewAction.REJECT, request, true);
    }

    @Override
    public PageResponse<DocReviewTaskVo> pageTodo(DocReviewQuery query) {
        return pageByStatus(ReviewTaskStatus.PENDING, query, true);
    }

    @Override
    public PageResponse<DocReviewTaskVo> pageApproved(DocReviewQuery query) {
        return pageByStatus(ReviewTaskStatus.APPROVED, query, false);
    }

    @Override
    public PageResponse<DocReviewTaskVo> pageHistory(DocReviewQuery query) {
        LoginUser user = documentSupport.requireCurrentUser();
        DocReviewQuery q = query == null ? new DocReviewQuery() : query;
        String reviewNo = StringUtils.hasText(q.getReviewNo()) ? q.getReviewNo().trim() : null;
        String documentTitle = StringUtils.hasText(q.getDocumentTitle()) ? q.getDocumentTitle().trim() : null;

        List<Long> documentIds = null;
        if (documentTitle != null) {
            documentIds = documentSupport.list(new LambdaQueryWrapper<DocDocument>()
                            .like(DocDocument::getTitle, documentTitle)
                            .select(DocDocument::getId))
                    .stream()
                    .map(DocDocument::getId)
                    .collect(Collectors.toList());
            if (documentIds.isEmpty()) {
                return PageUtils.empty(q);
            }
        }

        LambdaQueryWrapper<DocReviewTask> wrapper = new LambdaQueryWrapper<DocReviewTask>()
                .eq(DocReviewTask::getReviewerId, user.getUserId())
                .in(DocReviewTask::getStatus, Arrays.asList(ReviewTaskStatus.APPROVED, ReviewTaskStatus.REJECTED))
                .like(reviewNo != null, DocReviewTask::getReviewNo, reviewNo)
                .in(documentIds != null, DocReviewTask::getDocumentId, documentIds)
                .orderByDesc(DocReviewTask::getFinishTime);

        IPage<DocReviewTask> page = documentSupport.getReviewTaskMapper().selectPage(PageUtils.toPage(q), wrapper);
        return PageUtils.toResponse(page, documentSupport::toReviewTaskVo);
    }

    @Override
    public DocReviewTaskVo getReview(Long reviewId) {
        DocReviewTask task = documentSupport.getReviewTaskMapper().selectById(reviewId);
        if (task == null) {
            throw new BizException("审核单不存在");
        }
        return documentSupport.toReviewTaskVo(task);
    }

    @Override
    public List<DocReviewLogVo> listLogs(Long documentId) {
        documentSupport.requireDocument(documentId);
        return documentSupport.getReviewLogMapper().selectList(new LambdaQueryWrapper<DocReviewLog>()
                        .eq(DocReviewLog::getDocumentId, documentId)
                        .orderByAsc(DocReviewLog::getCreateTime))
                .stream()
                .map(documentSupport::toLogVo)
                .collect(Collectors.toList());
    }


    /**
     * 事务提交后再发 MQ，避免消费者读到未提交数据。
     */
    private void publishReviewSubmittedMessage(DocDocument document, Long reviewId) {
        DocumentReviewMqMessage message = new DocumentReviewMqMessage();
        message.setDocumentId(document.getId());
        message.setFileId(document.getFileId());
        message.setReviewId(reviewId);
        message.setTitle(document.getTitle());
        message.setDocType(document.getDocType());

        String routingKey = StringUtils.hasText(rabbitMqProperties.getRoutingKey())
                ? rabbitMqProperties.getRoutingKey()
                : com.iris.document.constants.RoutingKey.DOCUMENT_REVIEW_ROUTING_KEY;
        Runnable send = () -> rabbitClient.sendMsg(
                rabbitMqProperties.getExchange(),
                routingKey,
                message);

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    send.run();
                }
            });
        } else {
            send.run();
        }
    }

    private PageResponse<DocReviewTaskVo> pageByStatus(ReviewTaskStatus status, DocReviewQuery query, boolean orderBySubmitTime) {
        DocReviewQuery q = query == null ? new DocReviewQuery() : query;
        String reviewNo = StringUtils.hasText(q.getReviewNo()) ? q.getReviewNo().trim() : null;
        String documentTitle = StringUtils.hasText(q.getDocumentTitle()) ? q.getDocumentTitle().trim() : null;

        List<Long> documentIds = null;
        if (documentTitle != null) {
            documentIds = documentSupport.list(new LambdaQueryWrapper<DocDocument>()
                            .like(DocDocument::getTitle, documentTitle)
                            .select(DocDocument::getId))
                    .stream()
                    .map(DocDocument::getId)
                    .collect(Collectors.toList());
            if (documentIds.isEmpty()) {
                return PageUtils.empty(q);
            }
        }

        LambdaQueryWrapper<DocReviewTask> wrapper = new LambdaQueryWrapper<DocReviewTask>()
                .eq(DocReviewTask::getStatus, status)
                .like(reviewNo != null, DocReviewTask::getReviewNo, reviewNo)
                .in(documentIds != null, DocReviewTask::getDocumentId, documentIds);
        if (orderBySubmitTime) {
            wrapper.orderByDesc(DocReviewTask::getSubmitTime);
        } else {
            wrapper.orderByDesc(DocReviewTask::getFinishTime);
        }

        IPage<DocReviewTask> page = documentSupport.getReviewTaskMapper().selectPage(PageUtils.toPage(q), wrapper);
        return PageUtils.toResponse(page, documentSupport::toReviewTaskVo);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void completeByAi(AiReviewDecisionRequest request) {
        if (request == null || request.getReviewId() == null) {
            throw new BizException("reviewId 不能为空");
        }
        if (request.getPassed() == null) {
            throw new BizException("passed 不能为空");
        }
        LoginUser aiUser = new LoginUser();
        aiUser.setUserId(0L);
        aiUser.setUsername("AI");

        ReviewActionRequest actionRequest = new ReviewActionRequest();
        String suggestion = StringUtils.hasText(request.getSuggestion()) ? request.getSuggestion().trim() : null;
        String issues = StringUtils.hasText(request.getIssues()) ? request.getIssues().trim() : null;
        if (Boolean.TRUE.equals(request.getPassed())) {
            String comment = suggestion;
            if (!StringUtils.hasText(comment)) {
                comment = "AI 审核通过，已自动归档";
            }
            if (StringUtils.hasText(issues)) {
                comment = comment + "\n【初审问题】\n" + issues;
            }
            actionRequest.setComment(comment);
            finishReview(request.getReviewId(), ReviewTaskStatus.APPROVED, DocumentStatus.ARCHIVED,
                    ReviewAction.APPROVE, actionRequest, false, aiUser);
        } else {
            String comment = suggestion;
            if (!StringUtils.hasText(comment)) {
                throw new BizException("驳回理由不能为空");
            }
            if (StringUtils.hasText(issues)) {
                comment = "【初审问题】\n" + issues + "\n【驳回理由】\n" + comment;
            }
            actionRequest.setComment(comment);
            finishReview(request.getReviewId(), ReviewTaskStatus.REJECTED, DocumentStatus.REJECTED,
                    ReviewAction.REJECT, actionRequest, true, aiUser);
        }
    }

    private DocReviewTaskVo finishReview(Long reviewId,
                                         ReviewTaskStatus taskStatus,
                                         DocumentStatus documentStatus,
                                         ReviewAction action,
                                         ReviewActionRequest request,
                                         boolean commentRequired) {
        return finishReview(reviewId, taskStatus, documentStatus, action, request, commentRequired,
                documentSupport.requireCurrentUser());
    }

    private DocReviewTaskVo finishReview(Long reviewId,
                                         ReviewTaskStatus taskStatus,
                                         DocumentStatus documentStatus,
                                         ReviewAction action,
                                         ReviewActionRequest request,
                                         boolean commentRequired,
                                         LoginUser user) {
        DocReviewTask task = documentSupport.getReviewTaskMapper().selectById(reviewId);
        if (task == null) {
            throw new BizException("审核单不存在");
        }
        if (!ReviewTaskStatus.PENDING.equals(task.getStatus())) {
            throw new BizException("审核单已处理");
        }
        DocDocument document = documentSupport.requireDocument(task.getDocumentId());
        if (!DocumentStatus.IN_REVIEW.equals(document.getStatus())) {
            throw new BizException("文档不在审核中");
        }

        String comment = request == null ? null : request.getComment();
        comment = StringUtils.hasText(comment) ? comment.trim() : null;
        if (commentRequired && !StringUtils.hasText(comment)) {
            throw new BizException("驳回理由不能为空");
        }
        if (ReviewAction.APPROVE.equals(action) && !StringUtils.hasText(comment)) {
            comment = "审核通过，已自动归档";
        }

        task.setStatus(taskStatus);
        task.setReviewerId(user.getUserId());
        task.setReviewerName(user.getUsername());
        task.setComment(comment);
        task.setFinishTime(LocalDateTime.now());
        documentSupport.getReviewTaskMapper().updateById(task);

        document.setStatus(documentStatus);
        documentSupport.updateById(document);
        documentSupport.addLog(task.getId(), document.getId(), action, user, comment);
        if (DocumentStatus.ARCHIVED.equals(documentStatus)) {
            caseIndexPublisher.publishAfterCommit(document);
        }
        return documentSupport.toReviewTaskVo(task);
    }
}
