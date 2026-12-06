package com.dokit.notification.service;

import com.dokit.common.event.DocumentProcessedEvent;
import com.dokit.notification.dto.NotificationResponse;
import com.dokit.notification.entity.Notification;
import com.dokit.notification.entity.ProcessedEvent;
import com.dokit.notification.repository.NotificationRepository;
import com.dokit.notification.repository.ProcessedEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;
    @Mock
    private ProcessedEventRepository processedEventRepository;

    @InjectMocks
    private NotificationService notificationService;

    private Notification testNotification;
    private UUID testId;
    private String testUserId;

    @BeforeEach
    void setUp() {
        testId = UUID.randomUUID();
        testUserId = "user-123";

        testNotification = Notification.builder()
                .id(testId)
                .userId(testUserId)
                .title("Test Notification")
                .message("Test message")
                .type("INFO")
                .documentId("doc-123")
                .isRead(false)
                .createdAt(LocalDateTime.now())
                .build();
    }

    @Test
    void createNotification_ShouldSaveAndReturnNotification() {
        when(notificationRepository.save(any(Notification.class))).thenReturn(testNotification);

        NotificationResponse response = notificationService.createNotification(
                testUserId, "Test Notification", "Test message", "INFO", "doc-123");

        assertEquals(testUserId, response.getUserId());
        assertEquals("Test Notification", response.getTitle());
        verify(notificationRepository).save(any(Notification.class));
    }

    @Test
    void createFromProcessedEvent_duplicateEvent_shouldSkip() {
        DocumentProcessedEvent event = DocumentProcessedEvent.builder()
                .eventId("evt-dup")
                .documentId("doc-123")
                .userId(testUserId)
                .fileName("doc.pdf")
                .build();

        when(processedEventRepository.existsById("evt-dup")).thenReturn(true);

        NotificationResponse response = notificationService.createFromProcessedEvent(event);

        assertNull(response);
        verify(notificationRepository, never()).save(any());
    }

    @Test
    void createFromProcessedEvent_newEvent_shouldCreateAndMarkProcessed() {
        DocumentProcessedEvent event = DocumentProcessedEvent.builder()
                .eventId("evt-new")
                .documentId("doc-123")
                .userId(testUserId)
                .fileName("doc.pdf")
                .pageCount(2)
                .wordCount(350)
                .readingTimeMinutes(2)
                .build();

        when(processedEventRepository.existsById("evt-new")).thenReturn(false);
        when(notificationRepository.save(any(Notification.class))).thenReturn(testNotification);

        NotificationResponse response = notificationService.createFromProcessedEvent(event);

        assertNotNull(response);
        verify(processedEventRepository).save(any(ProcessedEvent.class));
    }

    @Test
    void markAsRead_ShouldUpdateNotification() {
        when(notificationRepository.findById(testId)).thenReturn(Optional.of(testNotification));
        Notification updated = Notification.builder()
                .id(testId).userId(testUserId).title("Test Notification")
                .message("Test message").type("INFO").documentId("doc-123")
                .isRead(true).createdAt(testNotification.getCreatedAt()).build();
        when(notificationRepository.save(any(Notification.class))).thenReturn(updated);

        NotificationResponse response = notificationService.markAsRead(testId, testUserId);

        assertTrue(response.isRead());
    }

    @Test
    void markAllAsRead_shouldUpdateAllUnread() {
        when(notificationRepository.findByUserIdAndIsReadFalseOrderByCreatedAtDesc(testUserId))
                .thenReturn(List.of(testNotification));

        notificationService.markAllAsRead(testUserId);

        assertTrue(testNotification.isRead());
        verify(notificationRepository).saveAll(anyList());
    }

    @Test
    void getUnreadCount_ShouldReturnCount() {
        when(notificationRepository.countByUserIdAndIsReadFalse(testUserId)).thenReturn(5L);
        assertEquals(5L, notificationService.getUnreadCount(testUserId));
    }
}
