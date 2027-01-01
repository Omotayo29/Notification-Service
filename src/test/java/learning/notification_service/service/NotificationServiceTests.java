package learning.notification_service.service;

import learning.notification_service.exception.IdempotencyConflictException;
import learning.notification_service.mapping.Mapping;
import learning.notification_service.mapping.RequestDTO.NotificationRequestDTO;
import learning.notification_service.model.Notification;
import learning.notification_service.model.NotificationChannel;
import learning.notification_service.model.NotificationIdempotencyKey;
import learning.notification_service.model.NotificationOutboxEntry;
import learning.notification_service.model.NotificationTemplate;
import learning.notification_service.repo.NotificationIdempotencyKeyRepository;
import learning.notification_service.repo.NotificationOutboxRepository;
import learning.notification_service.repo.NotificationRepository;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NotificationServiceTests {

    @Test
    void repeatedRequestWithSameKeyReturnsOriginalNotificationWithoutPublishingAgain() {
        UUID notificationId = UUID.randomUUID();
        NotificationIdempotencyKey key = new NotificationIdempotencyKey();
        key.setIdempotencyKey("request-123");

        NotificationRepository notificationRepository = mock(NotificationRepository.class);
        NotificationIdempotencyKeyRepository keyRepository = mock(NotificationIdempotencyKeyRepository.class);
        NotificationTemplateService templateService = mock(NotificationTemplateService.class);
        NotificationStatusHistoryService historyService = mock(NotificationStatusHistoryService.class);
        NotificationDispatcher dispatcher = mock(NotificationDispatcher.class);
        NotificationMetrics metrics = mock(NotificationMetrics.class);
        NotificationOutboxRepository outboxRepository = mock(NotificationOutboxRepository.class);
        AtomicInteger reserveCalls = new AtomicInteger();

        when(keyRepository.reserve(org.mockito.ArgumentMatchers.eq("request-123"), any()))
                .thenAnswer(invocation -> {
                    if (reserveCalls.getAndIncrement() == 0) {
                        key.setPayloadHash(invocation.getArgument(1));
                        return 1;
                    }
                    return 0;
                });
        when(keyRepository.findById("request-123")).thenReturn(Optional.of(key));
        when(notificationRepository.save(any(Notification.class))).thenAnswer(invocation -> {
            Notification notification = invocation.getArgument(0);
            notification.setId(notificationId);
            return notification;
        });
        when(notificationRepository.findById(notificationId)).thenAnswer(invocation -> {
            Notification notification = new Notification();
            notification.setId(notificationId);
            notification.setStatus(learning.notification_service.model.NotificationStatus.QUEUED);
            return Optional.of(notification);
        });

        NotificationService service = new NotificationService(
                notificationRepository,
                keyRepository,
                templateService,
                historyService,
                dispatcher,
                metrics,
                new Mapping(),
                outboxRepository);
        NotificationRequestDTO request = request("Hello");

        UUID firstId = service.create("request-123", request).getId();
        UUID repeatedId = service.create("request-123", request).getId();

        assertEquals(notificationId, firstId);
        assertEquals(firstId, repeatedId);
        verify(notificationRepository, times(1)).save(any(Notification.class));
        verify(outboxRepository, times(1)).save(any(NotificationOutboxEntry.class));
        verify(historyService, times(1)).recordCreated(any(Notification.class));
    }

    @Test
    void reusingKeyForDifferentPayloadReturnsConflict() {
        UUID notificationId = UUID.randomUUID();
        NotificationIdempotencyKey key = new NotificationIdempotencyKey();
        key.setIdempotencyKey("request-123");

        NotificationRepository notificationRepository = mock(NotificationRepository.class);
        NotificationIdempotencyKeyRepository keyRepository = mock(NotificationIdempotencyKeyRepository.class);
        NotificationTemplateService templateService = mock(NotificationTemplateService.class);
        NotificationStatusHistoryService historyService = mock(NotificationStatusHistoryService.class);
        NotificationDispatcher dispatcher = mock(NotificationDispatcher.class);
        NotificationMetrics metrics = mock(NotificationMetrics.class);
        NotificationOutboxRepository outboxRepository = mock(NotificationOutboxRepository.class);
        AtomicInteger reserveCalls = new AtomicInteger();

        when(keyRepository.reserve(org.mockito.ArgumentMatchers.eq("request-123"), any()))
                .thenAnswer(invocation -> {
                    if (reserveCalls.getAndIncrement() == 0) {
                        key.setPayloadHash(invocation.getArgument(1));
                        key.setNotificationId(notificationId);
                        return 1;
                    }
                    return 0;
                });
        when(keyRepository.findById("request-123")).thenReturn(Optional.of(key));
        when(notificationRepository.save(any(Notification.class))).thenAnswer(invocation -> {
            Notification notification = invocation.getArgument(0);
            notification.setId(notificationId);
            return notification;
        });

        NotificationService service = new NotificationService(
                notificationRepository,
                keyRepository,
                templateService,
                historyService,
                dispatcher,
                metrics,
                new Mapping(),
                outboxRepository);

        service.create("request-123", request("Hello"));

        assertThrows(
                IdempotencyConflictException.class,
                () -> service.create("request-123", request("Different content")));
        verify(outboxRepository, times(1)).save(any(NotificationOutboxEntry.class));
        verify(notificationRepository, never()).findById(notificationId);
    }

    @Test
    void createsNotificationFromDatabaseTemplateAndVariables() {
        UUID notificationId = UUID.randomUUID();
        UUID templateId = UUID.randomUUID();
        NotificationIdempotencyKey key = new NotificationIdempotencyKey();
        key.setIdempotencyKey("template-request");
        NotificationTemplate template = new NotificationTemplate();
        template.setId(templateId);
        template.setChannel(NotificationChannel.EMAIL);
        template.setSubject("Hello {{name}}");
        template.setBody("Welcome, {{name}}.");

        NotificationRepository notificationRepository = mock(NotificationRepository.class);
        NotificationIdempotencyKeyRepository keyRepository = mock(NotificationIdempotencyKeyRepository.class);
        NotificationTemplateService templateService = mock(NotificationTemplateService.class);
        NotificationStatusHistoryService historyService = mock(NotificationStatusHistoryService.class);
        NotificationDispatcher dispatcher = mock(NotificationDispatcher.class);
        NotificationMetrics metrics = mock(NotificationMetrics.class);
        NotificationOutboxRepository outboxRepository = mock(NotificationOutboxRepository.class);
        when(keyRepository.reserve(org.mockito.ArgumentMatchers.eq("template-request"), any()))
                .thenAnswer(invocation -> {
                    key.setPayloadHash(invocation.getArgument(1));
                    return 1;
                });
        when(keyRepository.findById("template-request")).thenReturn(Optional.of(key));
        when(templateService.getEnabled(templateId)).thenReturn(template);
        when(notificationRepository.save(any(Notification.class))).thenAnswer(invocation -> {
            Notification notification = invocation.getArgument(0);
            notification.setId(notificationId);
            return notification;
        });

        NotificationService service = new NotificationService(
                notificationRepository,
                keyRepository,
                templateService,
                historyService,
                dispatcher,
                metrics,
                new Mapping(),
                outboxRepository);
        NotificationRequestDTO request = new NotificationRequestDTO();
        request.setRecipient("person@example.com");
        request.setChannel(NotificationChannel.EMAIL);
        request.setTemplateId(templateId);
        request.setVariables(Map.of("name", "Dana"));

        service.create("template-request", request);

        org.mockito.ArgumentCaptor<Notification> notificationCaptor =
                org.mockito.ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(notificationCaptor.capture());
        assertEquals("Welcome, Dana.", notificationCaptor.getValue().getMessage());
        assertEquals("Hello Dana", notificationCaptor.getValue().getSubject());
    }

    private NotificationRequestDTO request(String message) {
        NotificationRequestDTO request = new NotificationRequestDTO();
        request.setRecipient("person@example.com");
        request.setMessage(message);
        request.setChannel(NotificationChannel.EMAIL);
        return request;
    }
}
