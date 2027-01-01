package learning.notification_service.service;

import learning.notification_service.exception.NotificationNotFoundException;
import learning.notification_service.exception.IdempotencyConflictException;
import learning.notification_service.exception.InvalidNotificationRequestException;
import learning.notification_service.mapping.Mapping;
import learning.notification_service.mapping.RequestDTO.NotificationRequestDTO;
import learning.notification_service.mapping.ResponseDTO.NotificationResponseDTO;
import learning.notification_service.model.Notification;
import learning.notification_service.model.NotificationChannel;
import learning.notification_service.model.NotificationIdempotencyKey;
import learning.notification_service.model.NotificationOutboxEntry;
import learning.notification_service.model.NotificationStatus;
import learning.notification_service.model.NotificationTemplate;
import learning.notification_service.repo.NotificationIdempotencyKeyRepository;
import learning.notification_service.repo.NotificationOutboxRepository;
import learning.notification_service.repo.NotificationRepository;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class NotificationService {
    private static final Pattern TEMPLATE_VARIABLE = Pattern.compile("\\{\\{([a-zA-Z][a-zA-Z0-9_]*)}}");
    private static final Pattern E164_PHONE_NUMBER = Pattern.compile("^\\+[1-9][0-9]{7,14}$");

    private final NotificationRepository notificationRepository;
    private final NotificationIdempotencyKeyRepository idempotencyKeyRepository;
    private final NotificationTemplateService templateService;
    private final NotificationStatusHistoryService statusHistoryService;
    private final NotificationDispatcher notificationDispatcher;
    private final NotificationMetrics notificationMetrics;
    private final Mapping map;
    private final NotificationOutboxRepository outboxRepository;

    public NotificationService(
            NotificationRepository notificationRepository,
            NotificationIdempotencyKeyRepository idempotencyKeyRepository,
            NotificationTemplateService templateService,
            NotificationStatusHistoryService statusHistoryService,
            NotificationDispatcher notificationDispatcher,
            NotificationMetrics notificationMetrics,
            Mapping map,
            NotificationOutboxRepository outboxRepository) {
        this.notificationRepository = notificationRepository;
        this.idempotencyKeyRepository = idempotencyKeyRepository;
        this.templateService = templateService;
        this.statusHistoryService = statusHistoryService;
        this.notificationDispatcher = notificationDispatcher;
        this.notificationMetrics = notificationMetrics;
        this.map = map;
        this.outboxRepository = outboxRepository;
    }

    @Transactional
    public NotificationResponseDTO create(String idempotencyKey, NotificationRequestDTO request) {
        if (!StringUtils.hasText(idempotencyKey) || idempotencyKey.length() > 128) {
            throw new InvalidNotificationRequestException(
                    "Idempotency-Key must contain between 1 and 128 characters");
        }

        ResolvedContent content = resolveContent(request);
        validateRecipient(request.getChannel(), request.getRecipient());
        String payloadHash = hashRequest(request);
        if (idempotencyKeyRepository.reserve(idempotencyKey, payloadHash) == 0) {
            NotificationIdempotencyKey existingKey = idempotencyKeyRepository.findById(idempotencyKey)
                    .orElseThrow(() -> new IllegalStateException(
                            "Idempotency key reservation was not visible after a conflict"));
            if (!existingKey.getPayloadHash().equals(payloadHash)) {
                throw new IdempotencyConflictException(
                        "The Idempotency-Key was already used with a different request");
            }
            if (existingKey.getNotificationId() == null) {
                throw new IllegalStateException("The existing idempotency key has no notification");
            }
            Notification existingNotification = notificationRepository.findById(existingKey.getNotificationId())
                    .orElseThrow(() -> new IllegalStateException(
                            "The notification for this idempotency key no longer exists"));
            return map.NotificationtoNotificationResponseDTO(existingNotification);
        }

        notificationDispatcher.validateAvailable(request.getChannel());
        Notification notification = map.NotificationRequestDTOtoNotification(request);
        notification.setMessage(content.body());
        notification.setSubject(content.subject());
        notification.setStatus(NotificationStatus.QUEUED);
        notification.setAttemptCount(0);
        notification.setCreatedAt(OffsetDateTime.now());
        Notification savedNotification = notificationRepository.save(notification);
        statusHistoryService.recordCreated(savedNotification);

        NotificationIdempotencyKey reservedKey = idempotencyKeyRepository.findById(idempotencyKey)
                .orElseThrow(() -> new IllegalStateException("Idempotency key reservation disappeared"));
        reservedKey.setNotificationId(savedNotification.getId());
        idempotencyKeyRepository.save(reservedKey);

        NotificationOutboxEntry outboxEntry = new NotificationOutboxEntry();
        outboxEntry.setNotificationId(savedNotification.getId());
        outboxRepository.save(outboxEntry);
        notificationMetrics.accepted(savedNotification.getChannel());
        return map.NotificationtoNotificationResponseDTO(savedNotification);
    }

    public NotificationResponseDTO getById(UUID id) {
        Notification notification = notificationRepository.findById(id)
                .orElseThrow(() -> new NotificationNotFoundException("Notification not found: " + id));
        return map.NotificationtoNotificationResponseDTO(notification);
    }

    private ResolvedContent resolveContent(NotificationRequestDTO request) {
        if (request.getChannel() == null || !StringUtils.hasText(request.getRecipient())) {
            throw new InvalidNotificationRequestException("Recipient and channel are required");
        }

        if (request.getTemplateId() == null) {
            if (!StringUtils.hasText(request.getMessage())) {
                throw new InvalidNotificationRequestException(
                        "Provide a non-empty message or a templateId");
            }
            if (request.getVariables() != null && !request.getVariables().isEmpty()) {
                throw new InvalidNotificationRequestException(
                        "Template variables can only be used with a templateId");
            }
            return new ResolvedContent(request.getMessage(), null);
        }

        if (StringUtils.hasText(request.getMessage())) {
            throw new InvalidNotificationRequestException(
                    "Provide either message or templateId, not both");
        }
        NotificationTemplate template = templateService.getEnabled(request.getTemplateId());
        if (template.getChannel() != request.getChannel()) {
            throw new InvalidNotificationRequestException(
                    "The template channel must match the notification channel");
        }

        Map<String, String> variables = request.getVariables() == null
                ? Map.of()
                : request.getVariables();
        String body = renderTemplate(template.getBody(), variables);
        String subject = template.getSubject() == null
                ? null
                : renderTemplate(template.getSubject(), variables);
        if (!StringUtils.hasText(body)) {
            throw new InvalidNotificationRequestException("The rendered template body cannot be blank");
        }
        return new ResolvedContent(body, subject);
    }

    private String renderTemplate(String template, Map<String, String> variables) {
        Matcher matcher = TEMPLATE_VARIABLE.matcher(template);
        StringBuffer rendered = new StringBuffer();
        while (matcher.find()) {
            String variableName = matcher.group(1);
            if (!variables.containsKey(variableName) || variables.get(variableName) == null) {
                throw new InvalidNotificationRequestException(
                        "Missing template variable: " + variableName);
            }
            matcher.appendReplacement(
                    rendered,
                    Matcher.quoteReplacement(variables.get(variableName)));
        }
        matcher.appendTail(rendered);
        String result = rendered.toString();
        if (result.contains("{{") || result.contains("}}")) {
            throw new InvalidNotificationRequestException("Template contains an invalid placeholder");
        }
        return result;
    }

    private void validateRecipient(NotificationChannel channel, String recipient) {
        if (channel == NotificationChannel.SMS) {
            if (!E164_PHONE_NUMBER.matcher(recipient).matches()) {
                throw new InvalidNotificationRequestException(
                        "SMS recipients must use international E.164 format, for example +14155552671");
            }
            return;
        }
        try {
            InternetAddress address = new InternetAddress(recipient, true);
            address.validate();
        } catch (AddressException exception) {
            throw new InvalidNotificationRequestException("Recipient must be a valid email address");
        }
    }

    private String hashRequest(NotificationRequestDTO request) {
        StringBuilder canonical = new StringBuilder();
        append(canonical, request.getChannel().name());
        append(canonical, request.getRecipient());
        append(canonical, request.getMessage());
        append(canonical, request.getTemplateId() == null ? null : request.getTemplateId().toString());
        Map<String, String> variables = request.getVariables() == null
                ? Map.of()
                : new TreeMap<>(request.getVariables());
        variables.forEach((key, value) -> {
            append(canonical, key);
            append(canonical, value);
        });
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(canonical.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    private void append(StringBuilder target, String value) {
        if (value == null) {
            target.append("-1:");
        } else {
            target.append(value.length()).append(':').append(value);
        }
    }

    private record ResolvedContent(String body, String subject) {
    }
}
