package com.iris.msg.service;

import com.iris.api.msg.NotifyChannels;
import com.iris.api.msg.mq.NotifyMqMessage;
import com.iris.api.system.feign.SystemUserAuthFeignClient;
import com.iris.api.system.vo.LoginUserVo;
import com.iris.framework.common.model.ResultUtils;
import com.iris.msg.channel.MsgChannelSender;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotifyDispatchService {
    private final SystemUserAuthFeignClient systemUserAuthFeignClient;
    private final List<MsgChannelSender> channelSenders;

    public void dispatch(NotifyMqMessage message) {
        if (message == null || !StringUtils.hasText(message.getChannel())) {
            log.warn("ignore notify: empty channel");
            return;
        }
        String channel = message.getChannel().trim().toUpperCase();
        LoginUserVo user = resolveUser(message);
        if (user == null) {
            log.warn("ignore notify: user not found, userId={}, username={}, scene={}",
                    message.getUserId(), message.getUsername(), message.getScene());
            return;
        }
        String contact = resolveContact(channel, user);
        if (!StringUtils.hasText(contact)) {
            log.warn("ignore notify: no contact for channel={}, userId={}, scene={}",
                    channel, user.getUserId(), message.getScene());
            return;
        }
        MsgChannelSender sender = channelSenders.stream()
                .filter(s -> s.supports(channel))
                .findFirst()
                .orElse(null);
        if (sender == null) {
            log.warn("ignore notify: no sender for channel={}", channel);
            return;
        }
        try {
            sender.send(message, contact);
        } catch (Exception ex) {
            log.error("notify send failed, channel={}, scene={}, userId={}",
                    channel, message.getScene(), message.getUserId(), ex);
            throw ex instanceof RuntimeException re ? re : new RuntimeException(ex);
        }
    }

    private LoginUserVo resolveUser(NotifyMqMessage message) {
        try {
            if (message.getUserId() != null && message.getUserId() > 0) {
                return ResultUtils.unwrap(systemUserAuthFeignClient.loadLoginUserById(message.getUserId()));
            }
            if (StringUtils.hasText(message.getUsername())) {
                return ResultUtils.unwrap(systemUserAuthFeignClient.loadLoginUser(message.getUsername().trim()));
            }
        } catch (Exception ex) {
            log.warn("resolve user failed: {}", ex.getMessage());
        }
        return null;
    }

    private String resolveContact(String channel, LoginUserVo user) {
        if (NotifyChannels.EMAIL.equals(channel)) {
            return user.getEmail();
        }
        if (NotifyChannels.SMS.equals(channel)) {
            return user.getPhone();
        }
        return null;
    }
}
