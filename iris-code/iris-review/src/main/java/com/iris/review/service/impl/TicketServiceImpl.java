package com.iris.review.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.iris.api.msg.NotifyChannels;
import com.iris.api.msg.NotifyScenes;
import com.iris.api.msg.mq.NotifyMqMessage;
import com.iris.api.review.dto.AiTicketFileReviewItem;
import com.iris.api.review.dto.AiTicketReviewDecisionRequest;
import com.iris.api.review.mq.TicketReviewMqMessage;
import com.iris.framework.common.exception.BizException;
import com.iris.framework.common.model.PageResponse;
import com.iris.framework.mybatis.util.PageUtils;
import com.iris.framework.rabbitmq.client.RabbitClient;
import com.iris.framework.security.model.LoginUser;
import com.iris.framework.security.rbac.RbacUserContext;
import com.iris.review.constants.NotifyRoutingKey;
import com.iris.review.constants.TicketRoutingKey;
import com.iris.review.domain.dto.CreateTicketRequest;
import com.iris.review.domain.dto.TicketPageQuery;
import com.iris.review.domain.dto.TicketReviewActionRequest;
import com.iris.review.domain.dto.TicketReviewQuery;
import com.iris.review.domain.entity.RevTicket;
import com.iris.review.domain.entity.RevTicketFileReview;
import com.iris.review.domain.entity.RevTicketLog;
import com.iris.review.domain.entity.RevTicketReview;
import com.iris.review.domain.vo.TicketFileReviewVo;
import com.iris.review.domain.vo.TicketLogVo;
import com.iris.review.domain.vo.TicketReviewVo;
import com.iris.review.domain.vo.TicketVo;
import com.iris.review.enums.TicketReviewAction;
import com.iris.review.enums.TicketReviewStatus;
import com.iris.review.enums.TicketStatus;
import com.iris.review.mapper.RevTicketFileReviewMapper;
import com.iris.review.mapper.RevTicketLogMapper;
import com.iris.review.mapper.RevTicketMapper;
import com.iris.review.mapper.RevTicketReviewMapper;
import com.iris.review.properties.NotifyRabbitMqProperties;
import com.iris.review.properties.TicketRabbitMqProperties;
import com.iris.review.service.TicketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class TicketServiceImpl extends ServiceImpl<RevTicketMapper, RevTicket> implements TicketService {
    private static final int MAX_FILE_COUNT = 10;
    private static final Set<String> PRIORITIES = Set.of("LOW", "MEDIUM", "HIGH");
    private static final List<TicketReviewStatus> PENDING_STATUSES = Arrays.asList(
            TicketReviewStatus.PENDING,
            TicketReviewStatus.FIRST_PENDING,
            TicketReviewStatus.SECOND_PENDING
    );

    private final RevTicketReviewMapper reviewMapper;
    private final RevTicketLogMapper logMapper;
    private final RevTicketFileReviewMapper fileReviewMapper;
    private final RabbitClient rabbitClient;
    private final TicketRabbitMqProperties ticketRabbitMqProperties;
    private final NotifyRabbitMqProperties notifyRabbitMqProperties;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TicketVo create(CreateTicketRequest request) {
        if (request == null || !StringUtils.hasText(request.getTitle())) {
            throw new BizException("工单标题不能为空");
        }
        LoginUser user = requireCurrentUser();
        RevTicket ticket = new RevTicket();
        ticket.setTicketNo(newNo());
        ticket.setTitle(request.getTitle().trim());
        ticket.setContent(request.getContent());
        ticket.setTicketType(StringUtils.hasText(request.getTicketType()) ? request.getTicketType().trim() : "GENERAL");
        ticket.setPriority(normalizePriority(request.getPriority()));
        ticket.setStatus(TicketStatus.DRAFT);
        applyFileIds(ticket, resolveRequestFileIds(request));
        ticket.setApplicantId(user.getUserId());
        ticket.setApplicantName(user.getUsername());
        save(ticket);
        return toTicketVo(ticket);
    }

    @Override
    public TicketVo getDetail(Long id) {
        return toTicketVo(requireTicket(id));
    }

    @Override
    public List<TicketVo> listMine() {
        LoginUser user = requireCurrentUser();
        return list(new LambdaQueryWrapper<RevTicket>()
                .eq(RevTicket::getApplicantId, user.getUserId())
                .orderByDesc(RevTicket::getCreateTime))
                .stream()
                .map(this::toTicketVo)
                .collect(Collectors.toList());
    }

    @Override
    public PageResponse<TicketVo> pageAll(TicketPageQuery query) {
        TicketPageQuery q = query == null ? new TicketPageQuery() : query;
        String ticketNo = StringUtils.hasText(q.getTicketNo()) ? q.getTicketNo().trim() : null;
        String title = StringUtils.hasText(q.getTitle()) ? q.getTitle().trim() : null;
        String applicantName = StringUtils.hasText(q.getApplicantName()) ? q.getApplicantName().trim() : null;

        LambdaQueryWrapper<RevTicket> wrapper = new LambdaQueryWrapper<RevTicket>()
                .like(ticketNo != null, RevTicket::getTicketNo, ticketNo)
                .like(title != null, RevTicket::getTitle, title)
                .like(applicantName != null, RevTicket::getApplicantName, applicantName)
                .orderByDesc(RevTicket::getCreateTime);
        applyTicketStatusFilter(wrapper, q.getStatus());

        IPage<RevTicket> page = page(PageUtils.toPage(q), wrapper);
        return PageUtils.toResponse(page, this::toTicketVo);
    }

    private void applyTicketStatusFilter(LambdaQueryWrapper<RevTicket> wrapper, String raw) {
        if (!StringUtils.hasText(raw)) {
            return;
        }
        String status = raw.trim();
        if ("ARCHIVED".equalsIgnoreCase(status) || "CLOSED".equalsIgnoreCase(status)) {
            wrapper.in(RevTicket::getStatus, TicketStatus.ARCHIVED, TicketStatus.CLOSED);
            return;
        }
        try {
            wrapper.eq(RevTicket::getStatus, TicketStatus.valueOf(status));
        } catch (IllegalArgumentException ex) {
            throw new BizException("无效的工单状态");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TicketVo submit(Long ticketId) {
        LoginUser user = requireCurrentUser();
        RevTicket ticket = requireTicket(ticketId);
        assertApplicant(ticket, user);
        if (!TicketStatus.DRAFT.equals(ticket.getStatus()) && !TicketStatus.REJECTED.equals(ticket.getStatus())) {
            throw new BizException("当前状态不可提交审核");
        }
        cancelPendingReviews(ticketId);

        RevTicketReview review = new RevTicketReview();
        review.setReviewNo(newNo());
        review.setTicketId(ticketId);
        review.setStatus(TicketReviewStatus.FIRST_PENDING);
        review.setSubmitterId(user.getUserId());
        review.setSubmitterName(user.getUsername());
        review.setSubmitTime(LocalDateTime.now());
        reviewMapper.insert(review);

        ticket.setStatus(TicketStatus.IN_REVIEW);
        updateById(ticket);
        addLog(review.getId(), ticketId, TicketReviewAction.SUBMIT, user, "提交审核，进入 AI 初审");
        publishTicketReviewMessage(ticket, review.getId());
        return toTicketVo(ticket);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TicketVo cancel(Long ticketId) {
        LoginUser user = requireCurrentUser();
        RevTicket ticket = requireTicket(ticketId);
        assertApplicant(ticket, user);
        if (!TicketStatus.IN_REVIEW.equals(ticket.getStatus())) {
            throw new BizException("当前状态不可撤销审核");
        }
        RevTicketReview pending = findPendingReview(ticketId);
        if (pending != null) {
            pending.setStatus(TicketReviewStatus.CANCELLED);
            pending.setFinishTime(LocalDateTime.now());
            reviewMapper.updateById(pending);
            addLog(pending.getId(), ticketId, TicketReviewAction.CANCEL, user, "撤销审核");
        }
        ticket.setStatus(TicketStatus.DRAFT);
        updateById(ticket);
        return toTicketVo(ticket);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TicketVo close(Long ticketId) {
        return archive(ticketId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TicketVo archive(Long ticketId) {
        LoginUser user = requireCurrentUser();
        assertCanArchive(user);
        RevTicket ticket = requireTicket(ticketId);
        if (!TicketStatus.APPROVED.equals(ticket.getStatus())) {
            throw new BizException("仅复审通过后的工单可归档");
        }
        ticket.setStatus(TicketStatus.ARCHIVED);
        updateById(ticket);
        RevTicketReview pending = findPendingReview(ticketId);
        Long reviewId = pending != null ? pending.getId() : null;
        if (reviewId == null) {
            RevTicketReview latest = reviewMapper.selectOne(new LambdaQueryWrapper<RevTicketReview>()
                    .eq(RevTicketReview::getTicketId, ticketId)
                    .orderByDesc(RevTicketReview::getId)
                    .last("LIMIT 1"));
            reviewId = latest == null ? null : latest.getId();
        }
        addLog(reviewId, ticketId, TicketReviewAction.ARCHIVE, user, "管理员归档");
        return toTicketVo(ticket);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TicketReviewVo approve(Long reviewId, TicketReviewActionRequest request) {
        LoginUser user = requireCurrentUser();
        RevTicketReview review = requirePendingReview(reviewId);
        RevTicket ticket = requireTicket(review.getTicketId());
        if (!TicketStatus.IN_REVIEW.equals(ticket.getStatus())) {
            throw new BizException("工单不在审核中");
        }

        String comment = normalizeComment(request);
        if (review.getStatus().isFirstPending()) {
            return approveFirst(review, ticket, user, comment);
        }

        if (review.getStatus().isSecondPending()) {
            completeReview(review, user, TicketReviewStatus.APPROVED, comment);
            ticket.setStatus(TicketStatus.ARCHIVED);
            updateById(ticket);
            addLog(review.getId(), ticket.getId(), TicketReviewAction.SECOND_APPROVE, user,
                    StringUtils.hasText(comment) ? comment : "复审通过");
            addLog(review.getId(), ticket.getId(), TicketReviewAction.ARCHIVE, user, "复审通过，自动归档");
            publishTicketFinalApprovedNotify(ticket, user, comment);
            return toReviewVo(review);
        }

        throw new BizException("当前审核单不可通过");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TicketReviewVo reject(Long reviewId, TicketReviewActionRequest request) {
        LoginUser user = requireCurrentUser();
        RevTicketReview review = requirePendingReview(reviewId);
        RevTicket ticket = requireTicket(review.getTicketId());
        if (!TicketStatus.IN_REVIEW.equals(ticket.getStatus())) {
            throw new BizException("工单不在审核中");
        }

        String comment = normalizeComment(request);
        if (!StringUtils.hasText(comment)) {
            throw new BizException("驳回理由不能为空");
        }

        if (review.getStatus().isFirstPending()) {
            return rejectFirst(review, ticket, user, comment);
        }

        if (review.getStatus().isSecondPending()) {
            return rejectSecond(review, ticket, user, comment);
        }

        throw new BizException("当前审核单不可驳回");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void completeByAi(AiTicketReviewDecisionRequest request) {
        if (request == null || request.getReviewId() == null || request.getPassed() == null) {
            throw new BizException("AI 审核参数不完整");
        }
        RevTicketReview review = requirePendingReview(request.getReviewId());
        if (!review.getStatus().isFirstPending()) {
            throw new BizException("仅初审待处理单可由 AI 完结");
        }
        RevTicket ticket = requireTicket(review.getTicketId());
        if (!TicketStatus.IN_REVIEW.equals(ticket.getStatus())) {
            throw new BizException("工单不在审核中");
        }

        LoginUser aiUser = new LoginUser();
        aiUser.setUserId(0L);
        aiUser.setUsername("AI");

        replaceFileReviews(ticket.getId(), review.getId(), request.getFileReviews());

        String suggestion = StringUtils.hasText(request.getSuggestion())
                ? request.getSuggestion().trim()
                : null;
        if (Boolean.TRUE.equals(request.getPassed())) {
            if (!StringUtils.hasText(suggestion)) {
                suggestion = "AI 初审通过";
            }
            approveFirst(review, ticket, aiUser, suggestion);
            return;
        }
        if (!StringUtils.hasText(suggestion)) {
            throw new BizException("AI 驳回理由不能为空");
        }
        rejectFirst(review, ticket, aiUser, suggestion);
    }

    @Override
    public List<TicketReviewVo> listTodo() {
        // Human queue = 复审 + AI 超时/失败后的初审兜底（提交超过 2 分钟仍 FIRST_PENDING）
        LocalDateTime firstFallbackBefore = LocalDateTime.now().minusMinutes(2);
        return reviewMapper.selectList(new LambdaQueryWrapper<RevTicketReview>()
                        .and(w -> w.eq(RevTicketReview::getStatus, TicketReviewStatus.SECOND_PENDING)
                                .or(w2 -> w2.in(RevTicketReview::getStatus, Arrays.asList(
                                                TicketReviewStatus.FIRST_PENDING,
                                                TicketReviewStatus.PENDING))
                                        .lt(RevTicketReview::getSubmitTime, firstFallbackBefore)))
                        .orderByDesc(RevTicketReview::getSubmitTime))
                .stream()
                .map(this::toReviewVo)
                .collect(Collectors.toList());
    }

    @Override
    public PageResponse<TicketReviewVo> pageHistory(TicketReviewQuery query) {
        LoginUser user = requireCurrentUser();
        TicketReviewQuery q = query == null ? new TicketReviewQuery() : query;
        String reviewNo = StringUtils.hasText(q.getReviewNo()) ? q.getReviewNo().trim() : null;
        String ticketTitle = StringUtils.hasText(q.getTicketTitle()) ? q.getTicketTitle().trim() : null;

        List<Long> ticketIds = null;
        if (ticketTitle != null) {
            ticketIds = list(new LambdaQueryWrapper<RevTicket>()
                            .like(RevTicket::getTitle, ticketTitle)
                            .select(RevTicket::getId))
                    .stream()
                    .map(RevTicket::getId)
                    .collect(Collectors.toList());
            if (ticketIds.isEmpty()) {
                return PageUtils.empty(q);
            }
        }

        LambdaQueryWrapper<RevTicketReview> wrapper = new LambdaQueryWrapper<RevTicketReview>()
                .eq(RevTicketReview::getReviewerId, user.getUserId())
                .in(RevTicketReview::getStatus, Arrays.asList(
                        TicketReviewStatus.APPROVED,
                        TicketReviewStatus.REJECTED))
                .like(reviewNo != null, RevTicketReview::getReviewNo, reviewNo)
                .in(ticketIds != null, RevTicketReview::getTicketId, ticketIds)
                .orderByDesc(RevTicketReview::getFinishTime);

        IPage<RevTicketReview> page = reviewMapper.selectPage(PageUtils.toPage(q), wrapper);
        return PageUtils.toResponse(page, this::toReviewVo);
    }

    @Override
    public TicketReviewVo getReview(Long reviewId) {
        RevTicketReview review = reviewMapper.selectById(reviewId);
        if (review == null) {
            throw new BizException("审核单不存在");
        }
        return toReviewVo(review);
    }

    @Override
    public List<TicketLogVo> listLogs(Long ticketId) {
        requireTicket(ticketId);
        return logMapper.selectList(new LambdaQueryWrapper<RevTicketLog>()
                        .eq(RevTicketLog::getTicketId, ticketId)
                        .orderByAsc(RevTicketLog::getCreateTime))
                .stream()
                .map(this::toLogVo)
                .collect(Collectors.toList());
    }

    private TicketReviewVo approveFirst(RevTicketReview review, RevTicket ticket, LoginUser user, String comment) {
        completeReview(review, user, TicketReviewStatus.APPROVED, comment);
        addLog(review.getId(), ticket.getId(), TicketReviewAction.FIRST_APPROVE, user,
                StringUtils.hasText(comment) ? comment : "初审通过");

        RevTicketReview second = new RevTicketReview();
        second.setReviewNo(newNo());
        second.setTicketId(ticket.getId());
        second.setStatus(TicketReviewStatus.SECOND_PENDING);
        second.setSubmitterId(review.getSubmitterId());
        second.setSubmitterName(review.getSubmitterName());
        second.setSubmitTime(LocalDateTime.now());
        reviewMapper.insert(second);
        addLog(second.getId(), ticket.getId(), TicketReviewAction.SUBMIT, user, "进入复审");
        return toReviewVo(second);
    }

    private TicketReviewVo rejectFirst(RevTicketReview review, RevTicket ticket, LoginUser user, String comment) {
        completeReview(review, user, TicketReviewStatus.REJECTED, comment);
        ticket.setStatus(TicketStatus.REJECTED);
        updateById(ticket);
        addLog(review.getId(), ticket.getId(), TicketReviewAction.FIRST_REJECT, user, comment);
        return toReviewVo(review);
    }

    /** 复审驳回：工单回到已驳回，由申请人按理由修改后重提或放弃，不再自动进 AI 初审 */
    private TicketReviewVo rejectSecond(RevTicketReview review, RevTicket ticket, LoginUser user, String comment) {
        completeReview(review, user, TicketReviewStatus.REJECTED, comment);
        ticket.setStatus(TicketStatus.REJECTED);
        updateById(ticket);
        addLog(review.getId(), ticket.getId(), TicketReviewAction.SECOND_REJECT, user, comment);
        return toReviewVo(review);
    }

    private void replaceFileReviews(Long ticketId, Long reviewId, List<AiTicketFileReviewItem> items) {
        fileReviewMapper.delete(new LambdaQueryWrapper<RevTicketFileReview>()
                .eq(RevTicketFileReview::getReviewId, reviewId));
        if (items == null || items.isEmpty()) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        for (AiTicketFileReviewItem item : items) {
            if (item == null || item.getFileId() == null) {
                continue;
            }
            RevTicketFileReview row = new RevTicketFileReview();
            row.setTicketId(ticketId);
            row.setReviewId(reviewId);
            row.setFileId(item.getFileId());
            row.setFileName(item.getFileName());
            row.setResult(normalizeFileResult(item.getResult()));
            row.setOpinion(item.getOpinion());
            row.setRelevanceOk(item.getRelevanceOk());
            row.setCreateTime(now);
            fileReviewMapper.insert(row);
        }
    }

    private String normalizeFileResult(String result) {
        if (!StringUtils.hasText(result)) {
            return "SKIP";
        }
        String value = result.trim().toUpperCase();
        if ("PASS".equals(value) || "FAIL".equals(value) || "SKIP".equals(value)) {
            return value;
        }
        return "SKIP";
    }

    private void publishTicketReviewMessage(RevTicket ticket, Long reviewId) {
        TicketReviewMqMessage message = new TicketReviewMqMessage();
        message.setTicketId(ticket.getId());
        message.setReviewId(reviewId);
        message.setTitle(ticket.getTitle());
        message.setContent(ticket.getContent());
        message.setTicketType(ticket.getTicketType());
        message.setFileIds(readFileIds(ticket));

        String exchange = ticketRabbitMqProperties.getExchange();
        String routingKey = StringUtils.hasText(ticketRabbitMqProperties.getRoutingKey())
                ? ticketRabbitMqProperties.getRoutingKey()
                : TicketRoutingKey.TICKET_REVIEW_ROUTING_KEY;
        if (!StringUtils.hasText(exchange)) {
            log.warn("skip ticket review MQ publish: iris.rabbitmq.ticket.exchange empty, reviewId={}", reviewId);
            return;
        }

        Runnable send = () -> {
            try {
                rabbitClient.sendMsg(exchange, routingKey, message);
            } catch (Exception ex) {
                log.error("publish ticket review MQ failed, reviewId={}", reviewId, ex);
            }
        };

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

    private void publishTicketFinalApprovedNotify(RevTicket ticket, LoginUser reviewer, String comment) {
        NotifyMqMessage message = new NotifyMqMessage();
        message.setChannel(NotifyChannels.EMAIL);
        message.setScene(NotifyScenes.TICKET_FINAL_APPROVED);
        message.setUserId(ticket.getApplicantId());
        message.setUsername(ticket.getApplicantName());
        message.setBizNo(ticket.getTicketNo());
        message.setBizTitle(ticket.getTitle());
        message.setOperatorName(reviewer == null ? null : reviewer.getUsername());
        message.setComment(comment);

        String exchange = notifyRabbitMqProperties.getExchange();
        if (!StringUtils.hasText(exchange) && StringUtils.hasText(ticketRabbitMqProperties.getExchange())) {
            exchange = ticketRabbitMqProperties.getExchange();
        }
        String routingKey = StringUtils.hasText(notifyRabbitMqProperties.getEmailRoutingKey())
                ? notifyRabbitMqProperties.getEmailRoutingKey()
                : NotifyRoutingKey.EMAIL;
        if (!StringUtils.hasText(exchange)) {
            log.warn("skip ticket notify MQ: iris.rabbitmq.notify.exchange empty, ticketId={}", ticket.getId());
            return;
        }

        final String exchangeFinal = exchange;
        Runnable send = () -> {
            try {
                rabbitClient.sendMsg(exchangeFinal, routingKey, message);
                log.info("published ticket final-approved notify, ticketId={}, applicantId={}",
                        ticket.getId(), ticket.getApplicantId());
            } catch (Exception ex) {
                log.error("publish ticket notify MQ failed, ticketId={}", ticket.getId(), ex);
            }
        };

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

    private void completeReview(RevTicketReview review, LoginUser user, TicketReviewStatus status, String comment) {
        review.setStatus(status);
        review.setReviewerId(user.getUserId());
        review.setReviewerName(user.getUsername());
        review.setComment(comment);
        review.setFinishTime(LocalDateTime.now());
        reviewMapper.updateById(review);
    }

    private RevTicketReview requirePendingReview(Long reviewId) {
        RevTicketReview review = reviewMapper.selectById(reviewId);
        if (review == null) {
            throw new BizException("审核单不存在");
        }
        if (!review.getStatus().isPending()) {
            throw new BizException("审核单已处理");
        }
        return review;
    }

    private String normalizeComment(TicketReviewActionRequest request) {
        String comment = request == null ? null : request.getComment();
        return StringUtils.hasText(comment) ? comment.trim() : null;
    }

    private void cancelPendingReviews(Long ticketId) {
        List<RevTicketReview> pendingList = reviewMapper.selectList(new LambdaQueryWrapper<RevTicketReview>()
                .eq(RevTicketReview::getTicketId, ticketId)
                .in(RevTicketReview::getStatus, PENDING_STATUSES));
        for (RevTicketReview pending : pendingList) {
            pending.setStatus(TicketReviewStatus.CANCELLED);
            pending.setFinishTime(LocalDateTime.now());
            reviewMapper.updateById(pending);
        }
    }

    private RevTicketReview findPendingReview(Long ticketId) {
        return reviewMapper.selectOne(new LambdaQueryWrapper<RevTicketReview>()
                .eq(RevTicketReview::getTicketId, ticketId)
                .in(RevTicketReview::getStatus, PENDING_STATUSES)
                .orderByDesc(RevTicketReview::getId)
                .last("LIMIT 1"));
    }

    private void assertCanArchive(LoginUser user) {
        List<String> permissions = user.getPermissions();
        List<String> roles = user.getRoles();
        boolean allowed = (permissions != null && (permissions.contains("*") || permissions.contains("ticket:archive")))
                || (roles != null && roles.stream().anyMatch(role -> "ADMIN".equalsIgnoreCase(role)));
        if (!allowed) {
            throw new BizException("仅管理员可归档工单");
        }
    }

    private void addLog(Long reviewId, Long ticketId, TicketReviewAction action, LoginUser user, String remark) {
        RevTicketLog logRow = new RevTicketLog();
        logRow.setReviewId(reviewId);
        logRow.setTicketId(ticketId);
        logRow.setAction(action);
        logRow.setOperatorId(user.getUserId());
        logRow.setOperatorName(user.getUsername());
        logRow.setRemark(remark);
        logRow.setCreateTime(LocalDateTime.now());
        logMapper.insert(logRow);
    }

    private RevTicket requireTicket(Long id) {
        RevTicket ticket = getById(id);
        if (ticket == null) {
            throw new BizException("工单不存在");
        }
        return ticket;
    }

    private void assertApplicant(RevTicket ticket, LoginUser user) {
        if (!user.getUserId().equals(ticket.getApplicantId())) {
            throw new BizException("无权操作该工单");
        }
    }

    private LoginUser requireCurrentUser() {
        LoginUser user = RbacUserContext.currentUser();
        if (user == null || user.getUserId() == null) {
            throw new BizException("未登录");
        }
        return user;
    }

    private String normalizePriority(String priority) {
        if (!StringUtils.hasText(priority)) {
            return "MEDIUM";
        }
        String value = priority.trim().toUpperCase();
        if (!PRIORITIES.contains(value)) {
            throw new BizException("优先级仅支持 LOW/MEDIUM/HIGH");
        }
        return value;
    }

    private String newNo() {
        return String.valueOf(System.currentTimeMillis());
    }

    private TicketVo toTicketVo(RevTicket ticket) {
        TicketVo vo = new TicketVo();
        vo.setId(ticket.getId());
        vo.setTicketNo(ticket.getTicketNo());
        vo.setTitle(ticket.getTitle());
        vo.setContent(ticket.getContent());
        vo.setTicketType(ticket.getTicketType());
        vo.setPriority(ticket.getPriority());
        vo.setStatus(ticket.getStatus());
        List<Long> fileIds = readFileIds(ticket);
        vo.setFileIds(fileIds);
        vo.setFileId(fileIds.isEmpty() ? null : fileIds.get(0));
        vo.setApplicantId(ticket.getApplicantId());
        vo.setApplicantName(ticket.getApplicantName());
        vo.setCreateTime(ticket.getCreateTime());
        vo.setUpdateTime(ticket.getUpdateTime());
        RevTicketReview pending = findPendingReview(ticket.getId());
        if (pending != null) {
            vo.setCurrentReviewId(pending.getId());
        }
        return vo;
    }

    private TicketReviewVo toReviewVo(RevTicketReview review) {
        TicketReviewVo vo = new TicketReviewVo();
        vo.setId(review.getId());
        vo.setReviewNo(review.getReviewNo());
        vo.setTicketId(review.getTicketId());
        vo.setStatus(review.getStatus());
        vo.setStage(resolveStage(review.getStatus()));
        vo.setSubmitterId(review.getSubmitterId());
        vo.setSubmitterName(review.getSubmitterName());
        vo.setReviewerId(review.getReviewerId());
        vo.setReviewerName(review.getReviewerName());
        vo.setComment(review.getComment());
        vo.setSubmitTime(review.getSubmitTime());
        vo.setFinishTime(review.getFinishTime());
        RevTicket ticket = getById(review.getTicketId());
        if (ticket != null) {
            vo.setTicketNo(ticket.getTicketNo());
            vo.setTicketTitle(ticket.getTitle());
            vo.setContent(ticket.getContent());
            vo.setTicketType(ticket.getTicketType());
            vo.setPriority(ticket.getPriority());
            vo.setTicketStatus(ticket.getStatus());
            List<Long> fileIds = readFileIds(ticket);
            vo.setFileIds(fileIds);
            vo.setFileId(fileIds.isEmpty() ? null : fileIds.get(0));
            vo.setApplicantId(ticket.getApplicantId());
            vo.setApplicantName(ticket.getApplicantName());
        }
        vo.setFileReviews(loadLatestFileReviews(review.getTicketId()));
        return vo;
    }

    private List<TicketFileReviewVo> loadLatestFileReviews(Long ticketId) {
        if (ticketId == null) {
            return List.of();
        }
        List<RevTicketFileReview> rows = fileReviewMapper.selectList(new LambdaQueryWrapper<RevTicketFileReview>()
                .eq(RevTicketFileReview::getTicketId, ticketId)
                .orderByDesc(RevTicketFileReview::getId));
        if (rows.isEmpty()) {
            return List.of();
        }
        Long latestReviewId = rows.get(0).getReviewId();
        return rows.stream()
                .filter(row -> latestReviewId.equals(row.getReviewId()))
                .map(this::toFileReviewVo)
                .collect(Collectors.toList());
    }

    private TicketFileReviewVo toFileReviewVo(RevTicketFileReview row) {
        TicketFileReviewVo vo = new TicketFileReviewVo();
        vo.setId(row.getId());
        vo.setTicketId(row.getTicketId());
        vo.setReviewId(row.getReviewId());
        vo.setFileId(row.getFileId());
        vo.setFileName(row.getFileName());
        vo.setResult(row.getResult());
        vo.setOpinion(row.getOpinion());
        vo.setRelevanceOk(row.getRelevanceOk());
        vo.setCreateTime(row.getCreateTime());
        return vo;
    }

    private String resolveStage(TicketReviewStatus status) {
        if (status == null) {
            return "FIRST";
        }
        if (status.isSecondPending()) {
            return "SECOND";
        }
        if (status == TicketReviewStatus.APPROVED || status == TicketReviewStatus.REJECTED) {
            return "DONE";
        }
        return "FIRST";
    }

    private TicketLogVo toLogVo(RevTicketLog logRow) {
        TicketLogVo vo = new TicketLogVo();
        vo.setId(logRow.getId());
        vo.setReviewId(logRow.getReviewId());
        vo.setTicketId(logRow.getTicketId());
        vo.setAction(logRow.getAction());
        vo.setOperatorId(logRow.getOperatorId());
        vo.setOperatorName(logRow.getOperatorName());
        vo.setRemark(logRow.getRemark());
        vo.setCreateTime(logRow.getCreateTime());
        return vo;
    }

    private List<Long> resolveRequestFileIds(CreateTicketRequest request) {
        if (request.getFileIds() != null && !request.getFileIds().isEmpty()) {
            return normalizeFileIds(request.getFileIds());
        }
        if (request.getFileId() != null && request.getFileId() > 0) {
            return List.of(request.getFileId());
        }
        return List.of();
    }

    private List<Long> normalizeFileIds(List<Long> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<Long> unique = new LinkedHashSet<>();
        for (Long id : raw) {
            if (id != null && id > 0) {
                unique.add(id);
            }
            if (unique.size() >= MAX_FILE_COUNT) {
                break;
            }
        }
        return new ArrayList<>(unique);
    }

    private void applyFileIds(RevTicket ticket, List<Long> ids) {
        List<Long> cleaned = normalizeFileIds(ids);
        if (cleaned.isEmpty()) {
            ticket.setFileId(null);
            ticket.setFileIds(null);
            return;
        }
        ticket.setFileId(cleaned.get(0));
        ticket.setFileIds(cleaned.stream().map(String::valueOf).collect(Collectors.joining(",")));
    }

    private List<Long> readFileIds(RevTicket ticket) {
        if (ticket == null) {
            return List.of();
        }
        if (StringUtils.hasText(ticket.getFileIds())) {
            List<Long> parsed = Arrays.stream(ticket.getFileIds().split(","))
                    .map(String::trim)
                    .filter(StringUtils::hasText)
                    .map(part -> {
                        try {
                            return Long.valueOf(part);
                        } catch (NumberFormatException ex) {
                            return null;
                        }
                    })
                    .filter(Objects::nonNull)
                    .filter(id -> id > 0)
                    .distinct()
                    .limit(MAX_FILE_COUNT)
                    .collect(Collectors.toList());
            if (!parsed.isEmpty()) {
                return parsed;
            }
        }
        if (ticket.getFileId() != null && ticket.getFileId() > 0) {
            return List.of(ticket.getFileId());
        }
        return List.of();
    }
}