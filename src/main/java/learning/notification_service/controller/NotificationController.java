package learning.notification_service.controller;

import jakarta.validation.Valid;
import learning.notification_service.mapping.RequestDTO.NotificationRequestDTO;
import learning.notification_service.mapping.ResponseDTO.NotificationStatusHistoryResponseDTO;
import learning.notification_service.mapping.ResponseDTO.NotificationResponseDTO;
import learning.notification_service.service.NotificationService;
import learning.notification_service.service.NotificationStatusHistoryService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
public class NotificationController {

    private final NotificationService notificationService;
    private final NotificationStatusHistoryService statusHistoryService;

    public NotificationController(
            NotificationService notificationService,
            NotificationStatusHistoryService statusHistoryService) {
        this.notificationService = notificationService;
        this.statusHistoryService = statusHistoryService;
    }

    @PostMapping({"/notifications", "/create"})
    public ResponseEntity<NotificationResponseDTO> create(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestBody @Valid NotificationRequestDTO notificationRequestDTO) {
        return ResponseEntity.accepted().body(notificationService.create(idempotencyKey, notificationRequestDTO));
    }

    @GetMapping({"/notifications/{id}", "/{id}"})
    public ResponseEntity<NotificationResponseDTO> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(notificationService.getById(id));
    }

    @GetMapping("/notifications/{id}/history")
    public List<NotificationStatusHistoryResponseDTO> getHistory(@PathVariable UUID id) {
        return statusHistoryService.getHistory(id);
    }
}
