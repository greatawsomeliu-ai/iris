package com.iris.agent.service.Impl;

import com.iris.agent.domain.enums.DocumentDocType;
import com.iris.agent.rag.DocumentCaseHit;
import com.iris.agent.rag.DocumentCaseRetriever;
import com.iris.agent.service.DocumentReviewService;
import com.iris.agent.service.ai.DocumentEndReviewAiService;
import com.iris.agent.service.ai.DocumentPreReviewAiService;
import com.iris.agent.tools.DocumentReviewTools;
import com.iris.api.document.mq.DocumentReviewMqMessage;
import com.iris.api.file.feign.FileFeignClient;
import com.iris.framework.common.exception.BizException;
import com.iris.framework.common.model.ResultUtils;
import com.iris.framework.extract.DocumentContentExtractor;
import com.iris.framework.extract.ExtractedDocument;
import com.iris.framework.extract.FileContentDownloader;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@Slf4j
@RequiredArgsConstructor
public class DocumentReviewServiceImpl implements DocumentReviewService {
    /** 仅供流水线识别，写入用户可见备注前必须剥离 */
    private static final Pattern IMMEDIATE_REJECT = Pattern.compile(
            "(?im)^\\s*IMMEDIATE_REJECT\\s*[:：]\\s*(.+)\\s*$");
    private static final Pattern INLINE_SEVERITY = Pattern.compile(
            "([^\\n\\r])[ \\t]*(严重程度\\s*[:：]\\s*(?:高|中|低|high|medium|low))",
            Pattern.CASE_INSENSITIVE);

    private final DocumentPreReviewAiService documentPreReviewAiService;
    private final DocumentEndReviewAiService documentEndReviewAiService;
    private final DocumentReviewTools documentReviewTools;
    private final FileContentDownloader fileContentDownloader;
    private final DocumentContentExtractor documentContentExtractor;
    private final FileFeignClient fileFeignClient;
    private final DocumentCaseRetriever documentCaseRetriever;

    @Override
    public void reviewAndComplete(DocumentReviewMqMessage message) {
        if (message == null || message.getReviewId() == null || message.getFileId() == null) {
            throw new BizException("审核消息缺少 reviewId 或 fileId");
        }
        try {
            String accessUrl = ResultUtils.unwrap(fileFeignClient.getAccessUrlByFileId(message.getFileId()));
            if (!StringUtils.hasText(accessUrl)) {
                throw new BizException("文件访问地址为空（远程文件服务降级）");
            }
            String bodyText = extractPromptText(accessUrl);
            String promptText = buildReviewPrompt(message, bodyText);
            String rawIssues = documentPreReviewAiService.findIssues(promptText);
            String earlyRejectReason = extractImmediateRejectReason(rawIssues);
            String issues = sanitizeIssuesForUser(rawIssues);
            log.info("pre-review done, reviewId={}, title={}, docType={}, issuesChars={}, earlyReject={}",
                    message.getReviewId(), message.getTitle(), message.getDocType(),
                    issues == null ? 0 : issues.length(), StringUtils.hasText(earlyRejectReason));

            if (StringUtils.hasText(earlyRejectReason)) {
                String toolResult = documentReviewTools.rejectReview(
                        message.getReviewId(), earlyRejectReason, issues);
                log.info("pre-review immediate reject, reviewId={}, reason={}, result={}",
                        message.getReviewId(), earlyRejectReason, toolResult);
                return;
            }

            String endPrompt = appendCaseReferences(promptText, bodyText, message);
            String toolResult = documentEndReviewAiService.decide(
                    message.getReviewId(), endPrompt, issues);
            log.info("end-review finished, reviewId={}, aiReply={}",
                    message.getReviewId(), toolResult);
        } catch (Exception ex) {
            log.error("ai review pipeline failed, keep PENDING for retry, reviewId={}", message.getReviewId(), ex);
            throw ex instanceof RuntimeException re ? re : new RuntimeException(ex);
        }
    }

    @Override
    public String reviewDocument(String accessUrl) {
        String bodyText = extractPromptText(accessUrl);
        String promptText = buildReviewPrompt(null, bodyText);
        String issues = sanitizeIssuesForUser(documentPreReviewAiService.findIssues(promptText));
        log.info("debug pre-review finished, issuesChars={}", issues == null ? 0 : issues.length());
        return issues;
    }

    private String appendCaseReferences(String promptText, String bodyText, DocumentReviewMqMessage message) {
        try {
            List<DocumentCaseHit> hits = documentCaseRetriever.topK(
                    bodyText,
                    message.getDocType(),
                    message.getDocumentId());
            String block = documentCaseRetriever.formatForPrompt(hits);
            if (!StringUtils.hasText(block)) {
                return promptText;
            }
            return promptText + "\n\n" + block;
        } catch (Exception ex) {
            log.warn("case retrieve skipped for reviewId={}: {}", message.getReviewId(), ex.toString());
            return promptText;
        }
    }

    /** 将库登记标题/类型与上传文档正文一并交给模型，核对是否一致。 */
    static String buildReviewPrompt(DocumentReviewMqMessage message, String bodyText) {
        String body = bodyText == null ? "" : bodyText;
        if (message == null) {
            return "【上传文档正文】\n" + body;
        }
        String title = StringUtils.hasText(message.getTitle()) ? message.getTitle().trim() : "(未填写)";
        DocumentDocType type = DocumentDocType.fromUserInput(message.getDocType());
        return """
                【登记信息 — 必须与上传文档正文核对一致性】
                - 登记标题：%s
                - 登记类型：%s（代码 %s）

                核对要求：
                1) 登记标题是否概括上传文档主题；标题与正文明显无关 => 严重程度高，分类用【上传文档-标题严重不匹配】，并在全文末行输出机器标记 IMMEDIATE_REJECT
                2) 登记类型是否匹配上传文档体裁：合同须有合同特征，报告须有报告/总结特征；明显不符 => 严重程度高，分类用【上传文档-类型严重不匹配】，并输出 IMMEDIATE_REJECT
                3) 类型为「通用」时较宽松；仅当正文明显是合同/报告却登记为通用时提示中/高（高时同样可 IMMEDIATE_REJECT）
                4) 同时继续检查正文结构、矛盾、敏感信息等常规问题（常规问题不要 IMMEDIATE_REJECT，留给终审）
                5) 问题描述使用规范书面语；用户可见文本中不要出现「元数据」一词

                【上传文档正文】
                %s
                """.formatted(title, type.getLabel(), type.getCode(), body);
    }

    static String extractImmediateRejectReason(String issues) {
        if (!StringUtils.hasText(issues)) {
            return null;
        }
        Matcher matcher = IMMEDIATE_REJECT.matcher(issues);
        if (!matcher.find()) {
            return null;
        }
        String reason = matcher.group(1).trim();
        return StringUtils.hasText(reason) ? reason : null;
    }

    /** 去掉机器标记，并尽量把「严重程度」挪到独立行、统一中文。 */
    static String sanitizeIssuesForUser(String issues) {
        if (!StringUtils.hasText(issues)) {
            return issues;
        }
        String text = IMMEDIATE_REJECT.matcher(issues).replaceAll("");
        text = INLINE_SEVERITY.matcher(text).replaceAll("$1\n$2");
        // 再扫一遍，避免「。严重程度：高」仍粘在同一行
        text = text.replaceAll("([^\\n\\r])(严重程度\\s*[:：])", "$1\n$2");
        text = text.replaceAll("(?i)严重程度\\s*[:：]\\s*high", "严重程度：高");
        text = text.replaceAll("(?i)严重程度\\s*[:：]\\s*medium", "严重程度：中");
        text = text.replaceAll("(?i)严重程度\\s*[:：]\\s*low", "严重程度：低");
        text = text.replaceAll("(?i)severity\\s*[:：]?\\s*\\(?\\s*high\\s*\\)?", "严重程度：高");
        text = text.replaceAll("(?i)severity\\s*[:：]?\\s*\\(?\\s*medium\\s*\\)?", "严重程度：中");
        text = text.replaceAll("(?i)severity\\s*[:：]?\\s*\\(?\\s*low\\s*\\)?", "严重程度：低");
        text = text.replaceAll("\n{3,}", "\n\n").trim();
        return text;
    }

    private String extractPromptText(String accessUrl) {
        ExtractedDocument extracted = documentContentExtractor.extractFromUrl(
                fileContentDownloader, accessUrl, null);
        String promptText = extracted.toPromptText();
        log.info("document extracted for review, structure={}, promptChars={}",
                extracted.getStructureType(), promptText.length());
        return promptText;
    }
}