package com.foodrescue.notification.service;

import com.foodrescue.notification.dto.NotificationResponse;
import com.foodrescue.notification.dto.SubscriptionResponse;
import com.foodrescue.notification.exception.ApiException;
import com.foodrescue.notification.model.Notification;
import com.foodrescue.notification.model.Subscriber;
import com.foodrescue.notification.repository.NotificationRepository;
import com.foodrescue.notification.repository.SubscriberRepository;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationManager {

    private static final Logger log = LoggerFactory.getLogger(NotificationManager.class);

    private final NotificationRepository notificationRepository;
    private final SubscriberRepository subscriberRepository;

    public NotificationManager(
            NotificationRepository notificationRepository,
            SubscriberRepository subscriberRepository) {
        this.notificationRepository = notificationRepository;
        this.subscriberRepository = subscriberRepository;
    }

    @Transactional(readOnly = true)
    public Page<NotificationResponse> mine(UUID userId, Pageable pageable) {
        return notificationRepository.findAllByUserIdOrderByCreatedAtDesc(userId, pageable)
                .map(NotificationManager::toResponse);
    }

    @Transactional
    public NotificationResponse markRead(UUID userId, UUID notificationId) {
        Notification notification = notificationRepository.findByIdAndUserId(notificationId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Notification not found"));
        notification.markRead();
        return toResponse(notification);
    }

    @Transactional
    public SubscriptionResponse updateCity(UUID userId, String city) {
        Subscriber subscriber = subscriberRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Subscriber profile not found"));
        subscriber.updateCity(city.trim());
        return new SubscriptionResponse(userId, subscriber.getCity());
    }

    @Transactional
    public void addNotification(UUID userId, String email, String type, String title, String message) {
        notificationRepository.save(new Notification(userId, type, title, message));
        log.info("[EMAIL-SIMULATION] to={} subject={}", email == null ? userId : email, title);
    }

    private static NotificationResponse toResponse(Notification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getUserId(),
                notification.getType(),
                notification.getTitle(),
                notification.getMessage(),
                notification.isRead(),
                notification.getCreatedAt());
    }
}
