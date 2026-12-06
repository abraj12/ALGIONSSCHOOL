package com.algions.backend.service;

import com.algions.backend.entity.NotificationDeliveryStatus;

import java.util.List;
import java.util.Map;

/**
 * Abstraction over FCM push delivery so notification persistence and API
 * behavior stay testable without live Firebase credentials.
 */
public interface FcmPushSender {

    FcmDispatchResult sendToInstallations(
            List<String> installationIds,
            String title,
            String body,
            Map<String, String> data
    );

    record FcmDispatchResult(
            NotificationDeliveryStatus status,
            String primaryMessageId,
            List<String> unregisteredInstallationIds,
            int acceptedCount,
            int failureCount
    ) {}
}
