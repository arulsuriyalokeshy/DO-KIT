package com.dokit.notification.controller;

import com.dokit.common.constants.SecurityHeaders;
import com.dokit.common.dto.ApiResponse;
import com.dokit.common.event.DocumentFailedEvent;
import com.dokit.common.event.DocumentProcessedEvent;
import com.dokit.notification.dto.CreateNotificationRequest;
import com.dokit.notification.dto.NotificationResponse;
import com.dokit.notification.service.NotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<NotificationResponse>>> getUserNotifications(
            @RequestHeader(value = SecurityHeaders.USER_ID, defaultValue = "anonymous") String userId) {
        return ResponseEntity.ok(ApiResponse.success(notificationService.getUserNotifications(userId)));
    }

    @GetMapping("/unread")
    public ResponseEntity<ApiResponse<List<NotificationResponse>>> getUnreadNotifications(
            @RequestHeader(value = SecurityHeaders.USER_ID, defaultValue = "anonymous") String userId) {
        return ResponseEntity.ok(ApiResponse.success(notificationService.getUnreadNotifications(userId)));
    }

    @GetMapping("/unread/count")
    public ResponseEntity<ApiResponse<Long>> getUnreadCount(
            @RequestHeader(value = SecurityHeaders.USER_ID, defaultValue = "anonymous") String userId) {
        return ResponseEntity.ok(ApiResponse.success(notificationService.getUnreadCount(userId)));
    }

    @PutMapping("/{id}/read")
    public ResponseEntity<ApiResponse<NotificationResponse>> markAsRead(
            @PathVariable UUID id,
            @RequestHeader(value = SecurityHeaders.USER_ID, defaultValue = "anonymous") String userId) {
        NotificationResponse notification = notificationService.markAsRead(id, userId);
        return ResponseEntity.ok(ApiResponse.success("Notification marked as read", notification));
    }

    @PutMapping("/read-all")
    public ResponseEntity<ApiResponse<Void>> markAllAsRead(
            @RequestHeader(value = SecurityHeaders.USER_ID, defaultValue = "anonymous") String userId) {
        notificationService.markAllAsRead(userId);
        return ResponseEntity.ok(ApiResponse.success("All notifications marked as read", null));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteNotification(
            @PathVariable UUID id,
            @RequestHeader(value = SecurityHeaders.USER_ID, defaultValue = "anonymous") String userId) {
        notificationService.deleteNotification(id, userId);
        return ResponseEntity.ok(ApiResponse.success("Notification deleted", null));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<NotificationResponse>> createNotification(
            @Valid @RequestBody CreateNotificationRequest request) {
        NotificationResponse notification = notificationService.createNotification(
                request.getUserId(),
                request.getTitle(),
                request.getMessage(),
                request.getType(),
                request.getDocumentId()
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Notification created", notification));
    }

    // ─── Internal inter-service endpoints (No-Docker REST event dispatch) ───

    @PostMapping("/internal/events/processed")
    public ResponseEntity<ApiResponse<Void>> onDocumentProcessed(@RequestBody DocumentProcessedEvent event) {
        notificationService.createFromProcessedEvent(event);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(null));
    }

    @PostMapping("/internal/events/failed")
    public ResponseEntity<ApiResponse<Void>> onDocumentFailed(@RequestBody DocumentFailedEvent event) {
        notificationService.createFromFailedEvent(event);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(null));
    }
}
