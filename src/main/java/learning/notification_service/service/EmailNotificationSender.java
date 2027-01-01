package learning.notification_service.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import learning.notification_service.exception.NotificationDeliveryException;
import learning.notification_service.model.Notification;
import learning.notification_service.model.NotificationChannel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;

@Service
public class EmailNotificationSender implements NotificationSender {
    private final JavaMailSender mailSender;
    private final String fromAddress;

    public EmailNotificationSender(
            JavaMailSender mailSender,
            @Value("${MAILTRAP_FROM}") String fromAddress) {
        this.mailSender = mailSender;
        this.fromAddress = fromAddress;
    }

    @Override
    public NotificationChannel channel() {
        return NotificationChannel.EMAIL;
    }

    @Override
    public void validateAvailable() {
    }

    @Override
    public void send(Notification notification) {
        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(
                    mimeMessage,
                    false,
                    StandardCharsets.UTF_8.name());
            helper.setFrom(fromAddress);
            helper.setTo(notification.getRecipient());
            helper.setSubject(notification.getSubject() == null ? "Notification" : notification.getSubject());
            helper.setText(notification.getMessage(), false);
            mailSender.send(mimeMessage);
        } catch (MessagingException | org.springframework.mail.MailException exception) {
            throw new NotificationDeliveryException("Email delivery failed", exception);
        }
    }
}
