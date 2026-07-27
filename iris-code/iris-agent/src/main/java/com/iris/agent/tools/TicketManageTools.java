package com.iris.agent.tools;

import cn.hutool.json.JSONUtil;
import com.iris.api.review.dto.CreateTicketRequest;
import com.iris.api.review.feign.TicketFeignClient;
import com.iris.framework.common.model.ResultUtils;
import dev.langchain4j.agent.tool.Tool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Component("ticketManageTools")
@RequiredArgsConstructor
@Slf4j
public class TicketManageTools {
    private static final Set<String> PRIORITIES = Set.of("LOW", "MEDIUM", "HIGH");

    private final TicketFeignClient ticketFeignClient;

    @Tool("""
            Create a draft ticket. Requires title.
            Optional: content, fileId (single), fileIdsCsv (comma-separated file ids for multiple attachments),
            ticketType (GENERAL/CHANGE/ISSUE or Chinese 通用/变更/问题; default GENERAL),
            priority (LOW/MEDIUM/HIGH or Chinese 低/中/高; default MEDIUM).
            """)
    public String createTicket(String title,
                               String content,
                               Long fileId,
                               String fileIdsCsv,
                               String ticketType,
                               String priority) {
        CreateTicketRequest request = new CreateTicketRequest();
        request.setTitle(title);
        request.setContent(content);
        request.setTicketType(normalizeTicketType(ticketType));
        request.setPriority(normalizePriority(priority));
        List<Long> ids = parseFileIds(fileIdsCsv);
        if (!ids.isEmpty()) {
            request.setFileIds(ids);
            request.setFileId(ids.get(0));
        } else if (fileId != null && fileId > 0) {
            request.setFileId(fileId);
            request.setFileIds(List.of(fileId));
        }
        return JSONUtil.toJsonStr(ResultUtils.unwrap(ticketFeignClient.create(request)));
    }

    @Tool("Submit a ticket for review. Triggers AI first-review via MQ. Requires ticketId.")
    public String submitTicket(Long ticketId) {
        return JSONUtil.toJsonStr(ResultUtils.unwrap(ticketFeignClient.submit(ticketId)));
    }

    @Tool("Get ticket detail by ticketId.")
    public String getTicket(Long ticketId) {
        return JSONUtil.toJsonStr(ResultUtils.unwrap(ticketFeignClient.detail(ticketId)));
    }

    @Tool("List tickets owned by the current user.")
    public String listMyTickets() {
        return JSONUtil.toJsonStr(ResultUtils.unwrap(ticketFeignClient.listMine()));
    }

    @Tool("Cancel an in-review ticket submission. Requires ticketId.")
    public String cancelTicketSubmit(Long ticketId) {
        return JSONUtil.toJsonStr(ResultUtils.unwrap(ticketFeignClient.cancel(ticketId)));
    }

    @Tool("List review logs for a ticket. Requires ticketId.")
    public String listTicketLogs(Long ticketId) {
        return JSONUtil.toJsonStr(ResultUtils.unwrap(ticketFeignClient.listLogs(ticketId)));
    }

    static String normalizeTicketType(String raw) {
        if (!StringUtils.hasText(raw)) {
            return "GENERAL";
        }
        String t = raw.trim();
        String upper = t.toUpperCase(Locale.ROOT);
        if (upper.equals("GENERAL") || upper.equals("CHANGE") || upper.equals("ISSUE")) {
            return upper;
        }
        if (t.contains("变更") || t.contains("CHANGE")) {
            return "CHANGE";
        }
        if (t.contains("问题") || t.contains("ISSUE") || t.contains("故障")) {
            return "ISSUE";
        }
        return "GENERAL";
    }

    static String normalizePriority(String raw) {
        if (!StringUtils.hasText(raw)) {
            return "MEDIUM";
        }
        String t = raw.trim();
        String upper = t.toUpperCase(Locale.ROOT);
        if (PRIORITIES.contains(upper)) {
            return upper;
        }
        if (t.contains("高") || t.equalsIgnoreCase("high")) {
            return "HIGH";
        }
        if (t.contains("低") || t.equalsIgnoreCase("low")) {
            return "LOW";
        }
        return "MEDIUM";
    }

    static List<Long> parseFileIds(String csv) {
        if (!StringUtils.hasText(csv)) {
            return List.of();
        }
        LinkedHashSet<Long> ids = new LinkedHashSet<>();
        for (String part : csv.split("[,，\\s]+")) {
            if (!StringUtils.hasText(part)) {
                continue;
            }
            try {
                long id = Long.parseLong(part.trim());
                if (id > 0) {
                    ids.add(id);
                }
            } catch (NumberFormatException ignored) {
                // skip invalid token
            }
        }
        return new ArrayList<>(ids);
    }
}