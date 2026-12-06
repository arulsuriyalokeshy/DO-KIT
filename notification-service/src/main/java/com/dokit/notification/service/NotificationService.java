package com.dokit.notification.service;

import com.dokit.common.event.DocumentFailedEvent;
import com.dokit.common.event.DocumentProcessedEvent;
import com.dokit.common.exception.ResourceNotFoundException;
import com.dokit.notification.dto.NotificationResponse;
import com.dokit.notification.entity.Notification;
import com.dokit.notification.entity.ProcessedEvent;
import com.dokit.notification.repository.NotificationRepository;
import com.dokit.notification.repository.ProcessedEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final ProcessedEventRepository processedEventRepository;

    @Transactional
    public NotificationResponse createNotification(String userId, String title, String message,
                                                   String type, String documentId) {
        log.info("Creating notification for user: {}, type: {}", userId, type);

        Notification notification = Notification.builder()
                .userId(userId)
                .title(title)
                .message(message)
                .type(type)
                .documentId(documentId)
                .isRead(false)
                .build();

        Notification saved = notificationRepository.save(notification);
        return mapToResponse(saved);
    }

    @Transactional
    public NotificationResponse createFromProcessedEvent(DocumentProcessedEvent event) {
        if (isDuplicateEvent(event.getEventId(), "DOCUMENT_PROCESSED")) {
            return null;
        }
        log.info("Creating success notification for processed document: {}", event.getDocumentId());

        String title = "Document Processed Successfully";
        String message = String.format("Your document '%s' is ready! Pages: %d, Words: %d, Est. read: %d min.",
                event.getFileName(), event.getPageCount(),
                event.getWordCount(), Math.max(1, event.getReadingTimeMinutes()));

        NotificationResponse response = createNotification(
                event.getUserId(), title, message, "SUCCESS", event.getDocumentId());
        markEventProcessed(event.getEventId(), "DOCUMENT_PROCESSED");
        return response;
    }

    @Transactional
    public NotificationResponse createFromFailedEvent(DocumentFailedEvent event) {
        if (isDuplicateEvent(event.getEventId(), "DOCUMENT_FAILED")) {
            return null;
        }
        log.info("Creating failure notification for failed document: {}", event.getDocumentId());

        String title = "Document Processing Failed";
        String message = String.format("Document '%s' failed after %d attempt(s). Error: %s",
                event.getFileName(), event.getRetryCount(), event.getErrorMessage());

        NotificationResponse response = createNotification(
                event.getUserId(), title, message, "FAILURE", event.getDocumentId());
        markEventProcessed(event.getEventId(), "DOCUMENT_FAILED");
        return response;
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> getUserNotifications(String userId) {
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> getUnreadNotifications(String userId) {
        return notificationRepository.findByUserIdAndIsReadFalseOrderByCreatedAtDesc(userId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional
    public NotificationResponse markAsRead(UUID id, String userId) {
        Notification notification = notificationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notification", "id", id));

        if (!notification.getUserId().equals(userId)) {
            throw new ResourceNotFoundException("Notification", "id", id);
        }

        notification.setRead(true);
        Notification saved = notificationRepository.save(notification);
        return mapToResponse(saved);
    }

    @Transactional
    public void markAllAsRead(String userId) {
        List<Notification> unread = notificationRepository.findByUserIdAndIsReadFalseOrderByCreatedAtDesc(userId);
        unread.forEach(n -> n.setRead(true));
        notificationRepository.saveAll(unread);
        log.info("Marked {} notifications as read for user {}", unread.size(), userId);
    }

    @Transactional
    public void deleteNotification(UUID id, String userId) {
        Notification notification = notificationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notification", "id", id));
        if (!notification.getUserId().equals(userId)) {
            throw new ResourceNotFoundException("Notification", "id", id);
        }
        notificationRepository.delete(notification);
    }

    @Transactional(readOnly = true)
    public long getUnreadCount(String userId) {
        return notificationRepository.countByUserIdAndIsReadFalse(userId);
    }

    private boolean isDuplicateEvent(String eventId, String eventType) {
        if (eventId == null || eventId.isBlank()) {
            return false;
        }
        if (processedEventRepository.existsById(eventId)) {
            log.info("Skipping duplicate notification event {} ({})", eventId, eventType);
            return true;
        }
        return false;
    }

    private void markEventProcessed(String eventId, String eventType) {
        if (eventId != null && !eventId.isBlank()) {
            processedEventRepository.save(new ProcessedEvent(eventId, eventType, LocalDateTime.now()));
        }
    }

    private NotificationResponse mapToResponse(Notification notification) {
        return NotificationResponse.builder()
                .id(notification.getId())
                .userId(notification.getUserId())
                .title(notification.getTitle())
                .message(notification.getMessage())
                .type(notification.getType())
                .documentId(notification.getDocumentId())
                .isRead(notification.isRead())
                .createdAt(notification.getCreatedAt())
                .build();
    }
}
