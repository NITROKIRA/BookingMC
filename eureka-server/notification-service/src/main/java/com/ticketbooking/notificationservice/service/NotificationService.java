package com.ticketbooking.notificationservice.service;

import com.ticketbooking.notificationservice.dto.NotificationRequest;
import com.ticketbooking.notificationservice.dto.NotificationResponse;
import com.ticketbooking.notificationservice.entity.Notification;
import com.ticketbooking.notificationservice.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final Clock clock;

    @Transactional
    public NotificationResponse create(NotificationRequest req) {
        sendEmail(req);
        Notification notification = notificationRepository.save(Notification.builder()
                .userId(req.userId())
                .bookingId(req.bookingId())
                .type(req.type())
                .message(req.message())
                .status("SENT")
                .createdAt(LocalDateTime.now(clock))
                .build());
        return toResponse(notification);
    }

    @Transactional(readOnly = true)
    public NotificationResponse getById(Long id) {
        return notificationRepository.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found: " + id));
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> getByUserId(Long userId) {
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toResponse)
                .toList();
    }

    private void sendEmail(NotificationRequest req) {
        log.info("Mock email sent to user {} for booking {}", req.userId(), req.bookingId());
    }

    private NotificationResponse toResponse(Notification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getUserId(),
                notification.getBookingId(),
                notification.getType(),
                notification.getMessage(),
                notification.getStatus(),
                notification.getCreatedAt()
        );
    }
}
