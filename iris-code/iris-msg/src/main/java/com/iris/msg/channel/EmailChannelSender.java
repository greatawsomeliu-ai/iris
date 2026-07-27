package com.iris.msg.channel;

import com.iris.api.msg.NotifyChannels;
import com.iris.api.msg.mq.NotifyMqMessage;
import com.iris.msg.config.MsgMailProperties;
import com.iris.msg.support.MailTemplateRenderer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Slf4j
@Component
@RequiredArgsConstructor
public class EmailChannelSender implements MsgChannelSender {
    private final JavaMailSender mailSender;
    private final MsgMailProperties mailProperties;

    @Override
    public boolean supports(String channel) {
        return NotifyChannels.EMAIL.equalsIgnoreCase(channel);
    }

    @Override
    public void send(NotifyMqMessage message, String email) {
        if (!mailProperties.isEnabled()) {
            log.warn("skip email: iris.msg.mail.enabled=false, scene={}", message.getScene());
            return;
        }
        if (!StringUtils.hasText(email)) {
            log.warn("skip email: empty address, scene={}, userId={}", message.getScene(), message.getUserId());
            return;
        }
        String from = StringUtils.hasText(mailProperties.getFrom()) ? mailProperties.getFrom().trim() : null;
        if (!StringUtils.hasText(from)) {
            log.warn("skip email: iris.msg.mail.from / spring.mail.username empty");
            return;
        }
        MailContent content = buildContent(message);
        if (!StringUtils.hasText(content.subject()) && !StringUtils.hasText(content.body())) {
            log.warn("skip email: empty template for scene={}", message.getScene());
            return;
        }
        SimpleMailMessage mail = new SimpleMailMessage();
        mail.setFrom(from);
        mail.setTo(email.trim());
        mail.setSubject(content.subject());
        mail.setText(content.body());
        mailSender.send(mail);
        log.info("email sent, scene={}, to={}, bizNo={}", message.getScene(), email, message.getBizNo());
    }

    private MailContent buildContent(NotifyMqMessage message) {
        String scene = message.getScene() == null ? "" : message.getScene().trim();
        MsgMailProperties.Template template = mailProperties.getTemplates() == null
                ? null
                : mailProperties.getTemplates().get(scene);

        String subjectTpl = template != null && StringUtils.hasText(template.getSubject())
                ? template.getSubject()
                : mailProperties.getDefaultSubject();
        String bodyTpl = template != null && StringUtils.hasText(template.getBody())
                ? template.getBody()
                : mailProperties.getDefaultBody();

        return new MailContent(
                MailTemplateRenderer.render(subjectTpl, message),
                MailTemplateRenderer.render(bodyTpl, message)
        );
    }

    private record MailContent(String subject, String body) {
    }
}