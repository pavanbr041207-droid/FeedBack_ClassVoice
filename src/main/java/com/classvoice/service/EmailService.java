package com.classvoice.service;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * Plain-text email through any SMTP service. It does nothing (and nothing breaks) until SMTP settings and a
 * sender address are configured. Passwords are never sent by email.
 */
@Service
public class EmailService {

    private static final Logger LOG = LoggerFactory.getLogger(EmailService.class);

    private final ObjectProvider<JavaMailSender> senderProvider;
    private final String from;
    private final boolean async;
    private final String baseUrl;
    private final Executor executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "classvoice-mail");
        t.setDaemon(true);
        return t;
    });

    public EmailService(ObjectProvider<JavaMailSender> senderProvider,
                        @Value("${classvoice.mail.from:}") String from,
                        @Value("${classvoice.mail.async:true}") boolean async,
                        @Value("${classvoice.public-base-url:}") String baseUrl) {
        this.senderProvider = senderProvider;
        this.from = from == null ? "" : from.trim();
        this.async = async;
        this.baseUrl = baseUrl == null ? "" : baseUrl.trim().replaceAll("/+$", "");
    }

    public boolean enabled() {
        return senderProvider.getIfAvailable() != null && !from.isEmpty();
    }

    /** Link to a session, or just the code when the public address is not configured. */
    public String sessionReference(String code) {
        return baseUrl.isEmpty() ? "Open ClassVoice and use the session code " + code + "." : baseUrl + "/s/" + code;
    }

    public void send(String to, String subject, String body) {
        if (to == null || to.isBlank() || !enabled()) {
            return;
        }
        Runnable job = () -> {
            try {
                SimpleMailMessage message = new SimpleMailMessage();
                message.setFrom(from);
                message.setTo(to.trim());
                message.setSubject(subject);
                message.setText(body);
                senderProvider.getObject().send(message);
            } catch (RuntimeException e) {
                LOG.warn("Email could not be sent ({})", e.getClass().getSimpleName());
            }
        };
        if (async) {
            executor.execute(job);
        } else {
            job.run();
        }
    }
}
