package com.foodrescue.app.notifications.service;

import com.foodrescue.app.notifications.domain.NotificationJobType;
import com.foodrescue.app.notifications.repository.NotificationRepository;
import com.foodrescue.app.shared.audit.AuditLogService;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationDispatchService {

    private static final Logger log = LoggerFactory.getLogger(NotificationDispatchService.class);
    private static final String DEFAULT_STATUS = "PENDING";

    private final NotificationRepository notificationRepository;

    public NotificationDispatchService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public void enqueueFavoriteStorePublishedNotifications(Long storeId, Long batchId) {
        List<Long> recipients = notificationRepository.findFavoriteStoreNotificationRecipients(storeId);
        OffsetDateTime now = OffsetDateTime.now();

        for (Long userId : recipients) {
            String payload = AuditLogService.toJson(Map.of("userId", userId, "storeId", storeId, "batchId", batchId));
            notificationRepository.enqueueNotificationJob(
                NotificationJobType.FAVORITE_STORE_PUBLISHED.name(),
                DEFAULT_STATUS,
                payload,
                now,
                now
            );
        }
        log.info("Enqueued {} favorite store notifications: storeId={}, batchId={}", recipients.size(), storeId, batchId);
    }

    @Transactional
    public int enqueueDigestNotifications(int batchSize) {
        List<Long> recipients = notificationRepository.findDigestRecipients(batchSize);
        OffsetDateTime now = OffsetDateTime.now();

        for (Long userId : recipients) {
            String payload = AuditLogService.toJson(Map.of("userId", userId));
            notificationRepository.enqueueNotificationJob(
                NotificationJobType.FAVORITE_DIGEST.name(),
                DEFAULT_STATUS,
                payload,
                now,
                now
            );
        }

        log.info("Enqueued {} digest notifications", recipients.size());
        return recipients.size();
    }
}
