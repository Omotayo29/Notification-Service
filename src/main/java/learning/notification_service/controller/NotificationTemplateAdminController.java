package learning.notification_service.controller;

import jakarta.validation.Valid;
import learning.notification_service.mapping.RequestDTO.NotificationTemplateRequestDTO;
import learning.notification_service.mapping.ResponseDTO.NotificationTemplateResponseDTO;
import learning.notification_service.service.NotificationTemplateService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.DeleteMapping;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/admin/templates")
public class NotificationTemplateAdminController {
    private final NotificationTemplateService templateService;

    public NotificationTemplateAdminController(NotificationTemplateService templateService) {
        this.templateService = templateService;
    }

    @GetMapping
    public List<NotificationTemplateResponseDTO> listEnabled() {
        return templateService.listEnabled();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public NotificationTemplateResponseDTO create(@RequestBody @Valid NotificationTemplateRequestDTO request) {
        return templateService.create(request);
    }

    @PutMapping("/{id}")
    public NotificationTemplateResponseDTO update(
            @PathVariable UUID id,
            @RequestBody @Valid NotificationTemplateRequestDTO request) {
        return templateService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disable(@PathVariable UUID id) {
        templateService.disable(id);
    }
}
