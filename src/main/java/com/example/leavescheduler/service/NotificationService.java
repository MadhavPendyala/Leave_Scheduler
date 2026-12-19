package com.example.leavescheduler.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Sends e-mail alerts. When {@code app.mail.enabled=false} (the default) or no SMTP
 * server is configured, the message is written to the log instead, so the
 * application works out of the box.
 *
 * Callers must pass plain strings: this runs on another thread, outside the
 * database transaction, so it must not touch lazy-loaded entities.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final ObjectProvider<JavaMailSender> mailSender;
    private final boolean enabled;
    private final String from;

    public NotificationService(ObjectProvider<JavaMailSender> mailSender,
                               @Value("${app.mail.enabled:false}") boolean enabled,
                               @Value("${app.mail.from:leave-scheduler@localhost}") String from) {
        this.mailSender = mailSender;
        this.enabled = enabled;
        this.from = from;
    }

    @Async
    public void send(Collection<String> recipients, String subject, String body) {
        Set<String> to = new LinkedHashSet<>();
        recipients.stream().filter(Objects::nonNull).map(String::trim)
                .filter(s -> !s.isEmpty()).map(String::toLowerCase).forEach(to::add);
        if (to.isEmpty()) {
            return;
        }
        JavaMailSender sender = mailSender.getIfAvailable();
        if (!enabled || sender == null) {
            log.info("[MAIL (not sent, mail disabled)] to={} subject=\"{}\"\n{}", to, subject, body);
            return;
        }
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setFrom(from);
            msg.setTo(to.toArray(String[]::new));
            msg.setSubject(subject);
            msg.setText(body);
            sender.send(msg);
            log.info("Mail sent to {}: {}", to, subject);
        } catch (Exception e) {
            // Never let a mail failure break the leave workflow.
            log.warn("Could not send mail to {}: {}", to, e.getMessage());
        }
    }
}
