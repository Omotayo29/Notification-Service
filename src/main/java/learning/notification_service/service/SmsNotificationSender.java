package learning.notification_service.service;

import learning.notification_service.exception.NotificationChannelUnavailableException;
import learning.notification_service.exception.NotificationDeliveryException;
import learning.notification_service.model.Notification;
import learning.notification_service.model.NotificationChannel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.regex.Pattern;

@Service
public class SmsNotificationSender implements NotificationSender {
    private static final Pattern TWILIO_ACCOUNT_SID = Pattern.compile("^AC[0-9a-fA-F]{32}$");
    private static final Pattern E164_PHONE_NUMBER = Pattern.compile("^\\+[1-9][0-9]{7,14}$");
    private final String accountSid;
    private final String authToken;
    private final String fromNumber;
    private final HttpClient httpClient;

    public SmsNotificationSender(
            @Value("${SMS_TWILIO_ACCOUNT_SID:}") String accountSid,
            @Value("${SMS_TWILIO_AUTH_TOKEN:}") String authToken,
            @Value("${SMS_TWILIO_FROM:}") String fromNumber) {
        this.accountSid = accountSid;
        this.authToken = authToken;
        this.fromNumber = fromNumber;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    @Override
    public NotificationChannel channel() {
        return NotificationChannel.SMS;
    }

    @Override
    public void validateAvailable() {
        if (!TWILIO_ACCOUNT_SID.matcher(accountSid).matches()
                || authToken.isBlank()
                || !E164_PHONE_NUMBER.matcher(fromNumber).matches()) {
            throw new NotificationChannelUnavailableException(
                    "SMS delivery is not configured; set SMS_TWILIO_ACCOUNT_SID, "
                            + "SMS_TWILIO_AUTH_TOKEN, and a valid E.164 SMS_TWILIO_FROM");
        }
    }

    @Override
    public void send(Notification notification) {
        validateAvailable();
        String credentials = accountSid + ":" + authToken;
        String authorization = "Basic " + Base64.getEncoder()
                .encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
        String form = "To=" + encode(notification.getRecipient())
                + "&From=" + encode(fromNumber)
                + "&Body=" + encode(notification.getMessage());
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://api.twilio.com/2010-04-01/Accounts/"
                        + accountSid + "/Messages.json"))
                .timeout(Duration.ofSeconds(20))
                .header("Authorization", authorization)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();

        try {
            HttpResponse<Void> response = httpClient.send(request, HttpResponse.BodyHandlers.discarding());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new NotificationDeliveryException(
                        "SMS provider returned HTTP " + response.statusCode(),
                        new IllegalStateException("Twilio rejected the SMS request"));
            }
        } catch (IOException exception) {
            throw new NotificationDeliveryException("SMS provider request failed", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new NotificationDeliveryException("SMS provider request was interrupted", exception);
        }
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
