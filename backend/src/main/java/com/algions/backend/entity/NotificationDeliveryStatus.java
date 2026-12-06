package com.algions.backend.entity;

/**
 * Tracks whether FCM accepted a push dispatch request.
 * Acceptance by FCM does not prove final device UI display.
 */
public enum NotificationDeliveryStatus {
    NOT_CONFIGURED,
    NO_REGISTERED_INSTALLATIONS,
    SUPPRESSED_BY_PREFERENCE,
    ACCEPTED_BY_FCM,
    PARTIALLY_ACCEPTED,
    FAILED
}
