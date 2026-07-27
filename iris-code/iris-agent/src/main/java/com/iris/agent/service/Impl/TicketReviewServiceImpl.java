package com.iris.agent.service.Impl;

import com.iris.agent.service.TicketReviewService;
import com.iris.agent.service.ai.TicketAttachmentReviewAiService;
import com.iris.agent.service.ai.TicketBodyReviewAiService;
import com.iris.agent.tools.TicketReviewTools;
import com.iris.api.file.feign.FileFeignClient;
import com.iris.api.review.dto.AiTicketFileReviewItem;
import com.iris.api.review.mq.TicketReviewMqMessage;
import com.iris.framework.common.model.ResultUtils;
import com.iris.framework.extract.DocumentContentExtractor;
import com.iris.framework.extract.ExtractedDocument;
import com.iris.framework.extract.ExtractSupport;
import com.iris.framework.extract.FileContentDownloader;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@Slf4j
@RequiredArgsConstructor
public class TicketReviewServiceImpl implements TicketReviewService {
    private static final int MAX_BODY_CHARS = 12000;
    private static final Pattern RESULT_LINE = Pattern.compile("(?im)^\\s*RESULT\\s*[:：]\\s*(PASS|FAIL|SKIP)\\s*$");
    private static final Pattern RELEVANCE_LINE = Pattern.compile("(?im)^\\s*RELEVANCE\\s*[:：]\\s*(OK|FAIL)\\s*$");
    private static final Pattern OPINION_LINE = Pattern.compile("(?im)^\\s*OPINION\\s*[:：]\\s*(.+)$");

    private final TicketAttachmentReviewAiService ticketAttachmentReviewAiService;
    private final TicketBodyReviewAiService ticketBodyReviewAiService;
    private final TicketReviewTools ticketReviewTools;
    private final FileContentDownloader fileContentDownloader;
    private final DocumentContentExtractor documentContentExtractor;
    private final FileFeignClient fileFeignClient;

    @Override
    public void reviewAndComplete(TicketReviewMqMessage message) {
        if (message == null || message.getReviewId() == null) {
            return;
        }
        try {
            List<Long> fileIds = message.getFileIds() == null ? List.of() : message.getFileIds();
            if (fileIds.isEmpty()) {
                completeWithoutAttachments(message);
                return;
            }
            completeWithAttachments(message, fileIds);
        } catch (Exception ex) {
            log.error("ticket ai first-review failed, keep FIRST_PENDING for retry, reviewId={}",
                    message.getReviewId(), ex);
            throw ex instanceof RuntimeException re ? re : new RuntimeException(ex);
        }
    }

    private void completeWithoutAttachments(TicketReviewMqMessage message) {
        String raw = ticketBodyReviewAiService.reviewBody(
                safe(message.getTitle()),
                safe(message.getTicketType()),
                safe(message.getContent()));
        ParsedDecision decision = parseDecision(raw, false);
        boolean passed = "PASS".equals(decision.result);
        String suggestion = StringUtils.hasText(decision.opinion)
                ? decision.opinion
                : (passed ? "AI 初审通过（无附件，已审工单正文）" : "AI 初审驳回：工单信息不完整或不具备审核条件");
        if (!passed && !StringUtils.hasText(decision.opinion)) {
            suggestion = "AI 初审驳回：工单信息不完整或不具备审核条件";
        }
        ticketReviewTools.completeFirstReview(message.getReviewId(), passed, suggestion, List.of());
    }

    private void completeWithAttachments(TicketReviewMqMessage message, List<Long> fileIds) {
        List<AiTicketFileReviewItem> fileReviews = new ArrayList<>();
        boolean hasFail = false;
        boolean hasSkip = false;
        boolean hasIrrelevant = false;
        StringBuilder summary = new StringBuilder();

        for (Long fileId : fileIds) {
            if (fileId == null || fileId <= 0) {
                continue;
            }
            AiTicketFileReviewItem item = reviewOneFile(message, fileId);
            fileReviews.add(item);
            if ("FAIL".equalsIgnoreCase(item.getResult())) {
                hasFail = true;
            } else if ("SKIP".equalsIgnoreCase(item.getResult())) {
                hasSkip = true;
            }
            if (Boolean.FALSE.equals(item.getRelevanceOk())) {
                hasIrrelevant = true;
            }
            summary.append("- ")
                    .append(StringUtils.hasText(item.getFileName()) ? item.getFileName() : ("file-" + fileId))
                    .append("：")
                    .append(item.getResult());
            if (item.getRelevanceOk() != null) {
                summary.append(Boolean.TRUE.equals(item.getRelevanceOk()) ? "，相关" : "，不相关");
            }
            summary.append('\n');
        }

        if (fileReviews.isEmpty()) {
            log.warn("no valid file reviews, keep FIRST_PENDING, reviewId={}", message.getReviewId());
            return;
        }
        // Unreadable attachments: leave for human first-review fallback (same as AI exception).
        if (hasSkip && !hasFail && !hasIrrelevant) {
            log.warn("attachment extract skipped, keep FIRST_PENDING for human fallback, reviewId={}",
                    message.getReviewId());
            return;
        }
        boolean passed = !hasFail && !hasIrrelevant && !hasSkip;
        String suggestion;
        if (passed) {
            suggestion = "AI 初审通过：各附件审核通过，且与工单主题相关。\n" + summary;
        } else if (hasIrrelevant) {
            suggestion = "AI 初审驳回：存在与工单主题明显无关的附件（挂羊头卖狗肉风险）。\n" + summary;
        } else {
            suggestion = "AI 初审驳回：存在未通过附件审核的文件。\n" + summary;
        }
        ticketReviewTools.completeFirstReview(message.getReviewId(), passed, suggestion, fileReviews);
    }

    private AiTicketFileReviewItem reviewOneFile(TicketReviewMqMessage message, Long fileId) {
        AiTicketFileReviewItem item = new AiTicketFileReviewItem();
        item.setFileId(fileId);
        String fileName = "file-" + fileId;
        item.setFileName(fileName);
        try {
            String accessUrl = ResultUtils.unwrap(fileFeignClient.getAccessUrlByFileId(fileId));
            fileName = ExtractSupport.resolveFileName(null, accessUrl, fileId);
            item.setFileName(fileName);
            byte[] bytes = fileContentDownloader.download(accessUrl);
            String bodyText = extractBodyText(bytes, fileName);
            if (!StringUtils.hasText(bodyText)) {
                item.setResult("SKIP");
                item.setRelevanceOk(null);
                item.setOpinion("未能提取可审核正文，已跳过内容质检；请人工复审时重点核对附件本身。");
                return item;
            }
            String raw = ticketAttachmentReviewAiService.reviewAttachment(
                    safe(message.getTitle()),
                    safe(message.getTicketType()),
                    safe(message.getContent()),
                    fileName,
                    truncate(bodyText, MAX_BODY_CHARS));
            ParsedDecision decision = parseDecision(raw, true);
            item.setResult(decision.result);
            item.setRelevanceOk(decision.relevanceOk);
            item.setOpinion(StringUtils.hasText(decision.opinion)
                    ? decision.opinion
                    : "AI 未给出明确意见，请人工复审核对。");
            // SKIP from model treated as non-pass for gate unless we keep SKIP without failing relevance
            if ("SKIP".equals(item.getResult())) {
                item.setRelevanceOk(null);
            }
            return item;
        } catch (Exception ex) {
            log.warn("ticket attachment review failed, fileId={}, reviewId={}", fileId, message.getReviewId(), ex);
            item.setResult("SKIP");
            item.setRelevanceOk(null);
            item.setOpinion("附件处理失败：" + ex.getMessage() + "；请人工复审时核对该附件。");
            return item;
        }
    }

    private String extractBodyText(byte[] bytes, String fileName) {
        if (bytes == null || bytes.length == 0) {
            return "";
        }
        try {
            if (!documentContentExtractor.supports(bytes, fileName)) {
                return "";
            }
            ExtractedDocument extracted = documentContentExtractor.extract(bytes, fileName);
            return extracted == null ? "" : extracted.toPromptText();
        } catch (Exception ex) {
            log.warn("ticket attachment extract failed, fileName={}: {}", fileName, ex.getMessage());
            return "";
        }
    }

    private ParsedDecision parseDecision(String raw, boolean withRelevance) {
        ParsedDecision decision = new ParsedDecision();
        decision.result = "FAIL";
        decision.relevanceOk = withRelevance ? Boolean.TRUE : null;
        decision.opinion = "";
        if (!StringUtils.hasText(raw)) {
            return decision;
        }
        Matcher resultMatcher = RESULT_LINE.matcher(raw);
        if (resultMatcher.find()) {
            decision.result = resultMatcher.group(1).toUpperCase(Locale.ROOT);
        }
        if (withRelevance) {
            Matcher relevanceMatcher = RELEVANCE_LINE.matcher(raw);
            if (relevanceMatcher.find()) {
                decision.relevanceOk = "OK".equalsIgnoreCase(relevanceMatcher.group(1));
            }
        }
        Matcher opinionMatcher = OPINION_LINE.matcher(raw);
        if (opinionMatcher.find()) {
            decision.opinion = opinionMatcher.group(1).trim();
        } else {
            decision.opinion = raw.trim();
        }
        return decision;
    }

    private static String safe(String value) {
        return StringUtils.hasText(value) ? value.trim() : "(未填写)";
    }

    private static String truncate(String text, int max) {
        if (text == null || text.length() <= max) {
            return text;
        }
        return text.substring(0, max) + "\n...(truncated)";
    }

    private static final class ParsedDecision {
        private String result;
        private Boolean relevanceOk;
        private String opinion;
    }
}