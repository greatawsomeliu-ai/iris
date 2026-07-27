package com.iris.review.support;

import com.iris.api.review.vo.TicketLogVo;
import com.iris.api.review.vo.TicketVo;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

public final class TicketApiMapper {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    private TicketApiMapper() {
    }

    public static TicketVo toApi(com.iris.review.domain.vo.TicketVo src) {
        if (src == null) {
            return null;
        }
        TicketVo vo = new TicketVo();
        vo.setId(src.getId());
        vo.setTicketNo(src.getTicketNo());
        vo.setTitle(src.getTitle());
        vo.setContent(src.getContent());
        vo.setTicketType(src.getTicketType());
        vo.setPriority(src.getPriority());
        vo.setStatus(src.getStatus() == null ? null : src.getStatus().getCode());
        vo.setFileId(src.getFileId());
        vo.setFileIds(src.getFileIds());
        vo.setApplicantId(src.getApplicantId());
        vo.setApplicantName(src.getApplicantName());
        vo.setCurrentReviewId(src.getCurrentReviewId());
        vo.setCreateTime(format(src.getCreateTime()));
        vo.setUpdateTime(format(src.getUpdateTime()));
        return vo;
    }

    public static TicketLogVo toApi(com.iris.review.domain.vo.TicketLogVo src) {
        if (src == null) {
            return null;
        }
        TicketLogVo vo = new TicketLogVo();
        vo.setId(src.getId());
        vo.setReviewId(src.getReviewId());
        vo.setTicketId(src.getTicketId());
        vo.setAction(src.getAction() == null ? null : src.getAction().getCode());
        vo.setOperatorId(src.getOperatorId());
        vo.setOperatorName(src.getOperatorName());
        vo.setRemark(src.getRemark());
        vo.setCreateTime(format(src.getCreateTime()));
        return vo;
    }

    public static List<TicketVo> toApiTickets(List<com.iris.review.domain.vo.TicketVo> list) {
        if (list == null) {
            return List.of();
        }
        return list.stream().map(TicketApiMapper::toApi).collect(Collectors.toList());
    }

    public static List<TicketLogVo> toApiLogs(List<com.iris.review.domain.vo.TicketLogVo> list) {
        if (list == null) {
            return List.of();
        }
        return list.stream().map(TicketApiMapper::toApi).collect(Collectors.toList());
    }

    public static com.iris.review.domain.dto.CreateTicketRequest toLocalCreate(
            com.iris.api.review.dto.CreateTicketRequest src) {
        com.iris.review.domain.dto.CreateTicketRequest dst = new com.iris.review.domain.dto.CreateTicketRequest();
        if (src != null) {
            BeanUtils.copyProperties(src, dst);
        }
        return dst;
    }

    private static String format(LocalDateTime time) {
        return time == null ? null : FMT.format(time);
    }
}