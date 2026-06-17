package com.docprocessing.notification.service;

import com.docprocessing.events.MetadataTranslatedEvent;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final JavaMailSender mailSender;
    private final Counter notificationsSent;
    private final Counter notificationsFailed;

    public NotificationService(JavaMailSender mailSender, MeterRegistry meterRegistry) {
        this.mailSender = mailSender;
        this.notificationsSent = Counter.builder("notifications.sent.total").register(meterRegistry);
        this.notificationsFailed = Counter.builder("notifications.failed.total").register(meterRegistry);
    }

    public void notifyProcessingComplete(MetadataTranslatedEvent event, String recipientEmail) {
        log.info("Sending completion notification: fileId={} recipient={}", event.getFileId(), recipientEmail);

        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setTo(recipientEmail);
            message.setSubject("Document Processing Complete: " + event.getFileName());
            message.setText(buildEmailBody(event));
            mailSender.send(message);
            notificationsSent.increment();
            log.info("Notification sent: fileId={} recipient={}", event.getFileId(), recipientEmail);
        } catch (MailException e) {
            notificationsFailed.increment();
            log.error("Failed to send notification: fileId={} recipient={} error={}",
                    event.getFileId(), recipientEmail, e.getMessage());
        }
    }

    private String buildEmailBody(MetadataTranslatedEvent event) {
        return """
                Your document has been processed successfully.

                File: %s
                Source Language: %s
                Target Language: German (de)

                Translated Title: %s
                Translated Description: %s

                The translated metadata has been stored and is available for retrieval.
                """.formatted(
                event.getFileName(),
                event.getSourceLanguage(),
                event.getTranslatedTitle(),
                event.getTranslatedDescription()
        );
    }
}
