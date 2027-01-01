package learning.notification_service.controller;

import learning.notification_service.mapping.ResponseDTO.DeadLetterRecordResponseDTO;
import learning.notification_service.mapping.ResponseDTO.NotificationResponseDTO;
import learning.notification_service.service.DeadLetterAdminService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/admin/dead-letters")
public class DeadLetterAdminController {
    private final DeadLetterAdminService deadLetterAdminService;

    public DeadLetterAdminController(DeadLetterAdminService deadLetterAdminService) {
        this.deadLetterAdminService = deadLetterAdminService;
    }

    @GetMapping
    public List<DeadLetterRecordResponseDTO> listUnresolved() {
        return deadLetterAdminService.listUnresolved();
    }

    @PostMapping("/{id}/requeue")
    public ResponseEntity<NotificationResponseDTO> requeue(@PathVariable UUID id) {
        return ResponseEntity.accepted().body(deadLetterAdminService.requeue(id));
    }
}
