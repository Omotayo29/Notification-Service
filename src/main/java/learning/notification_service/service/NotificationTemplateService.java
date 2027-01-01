package learning.notification_service.service;

import learning.notification_service.exception.NotificationTemplateNotFoundException;
import learning.notification_service.exception.NotificationTemplateConflictException;
import learning.notification_service.mapping.Mapping;
import learning.notification_service.mapping.RequestDTO.NotificationTemplateRequestDTO;
import learning.notification_service.mapping.ResponseDTO.NotificationTemplateResponseDTO;
import learning.notification_service.exception.InvalidNotificationRequestException;
import learning.notification_service.model.NotificationTemplate;
import learning.notification_service.model.NotificationChannel;
import learning.notification_service.repo.NotificationTemplateRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class NotificationTemplateService {
    private final NotificationTemplateRepository repository;
    private final Mapping mapping;

    public NotificationTemplateService(NotificationTemplateRepository repository, Mapping mapping) {
        this.repository = repository;
        this.mapping = mapping;
    }

    public NotificationTemplateResponseDTO create(NotificationTemplateRequestDTO request) {
        if (repository.existsByName(request.getName())) {
            throw new NotificationTemplateConflictException(
                    "A notification template with this name already exists");
        }
        validateTemplate(request);

        NotificationTemplate template = new NotificationTemplate();
        template.setName(request.getName());
        template.setChannel(request.getChannel());
        template.setSubject(request.getSubject());
        template.setBody(request.getBody());
        template.setEnabled(true);
        return mapping.notificationTemplateToResponseDTO(repository.save(template));
    }

    public NotificationTemplateResponseDTO update(UUID id, NotificationTemplateRequestDTO request) {
        NotificationTemplate template = repository.findById(id)
                .orElseThrow(() -> new NotificationTemplateNotFoundException(
                        "Notification template not found: " + id));
        if (repository.existsByNameAndIdNot(request.getName(), id)) {
            throw new NotificationTemplateConflictException(
                    "A notification template with this name already exists");
        }
        validateTemplate(request);
        template.setName(request.getName());
        template.setChannel(request.getChannel());
        template.setSubject(request.getSubject());
        template.setBody(request.getBody());
        template.setEnabled(true);
        return mapping.notificationTemplateToResponseDTO(repository.save(template));
    }

    public void disable(UUID id) {
        NotificationTemplate template = repository.findById(id)
                .orElseThrow(() -> new NotificationTemplateNotFoundException(
                        "Notification template not found: " + id));
        template.setEnabled(false);
        repository.save(template);
    }

    public List<NotificationTemplateResponseDTO> listEnabled() {
        return repository.findByEnabledTrueOrderByNameAsc().stream()
                .map(mapping::notificationTemplateToResponseDTO)
                .toList();
    }

    public NotificationTemplate getEnabled(UUID id) {
        NotificationTemplate template = repository.findById(id)
                .orElseThrow(() -> new NotificationTemplateNotFoundException(
                        "Notification template not found: " + id));
        if (!template.isEnabled()) {
            throw new NotificationTemplateNotFoundException("Notification template is disabled: " + id);
        }
        return template;
    }

    private void validateTemplate(NotificationTemplateRequestDTO request) {
        if (request.getChannel() == NotificationChannel.EMAIL
                && (request.getSubject() == null || request.getSubject().isBlank())) {
            throw new InvalidNotificationRequestException("Email templates require a subject");
        }
    }
}
