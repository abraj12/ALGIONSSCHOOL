package com.algions.backend.service;

import com.algions.backend.config.FirebaseProperties;
import com.algions.backend.entity.NotificationDeliveryStatus;
import com.google.firebase.messaging.AndroidConfig;
import com.google.firebase.messaging.AndroidNotification;
import com.google.firebase.messaging.BatchResponse;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.Message;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.Notification;
import com.google.firebase.messaging.SendResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class FirebaseAdminPushSender implements FcmPushSender {

    private static final Logger log = LoggerFactory.getLogger(FirebaseAdminPushSender.class);
    private static final String ANDROID_CHANNEL_ID = "algions_school_updates";
    private static final int MAX_BATCH_SIZE = 500;

    private final FirebaseProperties firebaseProperties;
    private final ObjectProvider<FirebaseMessaging> firebaseMessagingProvider;

    public FirebaseAdminPushSender(
            FirebaseProperties firebaseProperties,
            ObjectProvider<FirebaseMessaging> firebaseMessagingProvider) {
        this.firebaseProperties = firebaseProperties;
        this.firebaseMessagingProvider = firebaseMessagingProvider;
    }

    @Override
    public FcmDispatchResult sendToInstallations(
            List<String> installationIds,
            String title,
            String body,
            Map<String, String> data) {

        FirebaseMessaging messaging = firebaseMessagingProvider.getIfAvailable();
        if (!firebaseProperties.isEnabled() || messaging == null) {
            return new FcmDispatchResult(
                    NotificationDeliveryStatus.NOT_CONFIGURED,
                    null,
                    List.of(),
                    0,
                    0
            );
        }

        List<String> sanitizedIds = installationIds == null
                ? List.of()
                : installationIds.stream()
                        .filter(id -> id != null && !id.isBlank())
                        .distinct()
                        .toList();

        if (sanitizedIds.isEmpty()) {
            return new FcmDispatchResult(
                    NotificationDeliveryStatus.NO_REGISTERED_INSTALLATIONS,
                    null,
                    List.of(),
                    0,
                    0
            );
        }

        Map<String, String> safeData = sanitizeData(data);
        int acceptedCount = 0;
        int failureCount = 0;
        String primaryMessageId = null;
        List<String> unregisteredIds = new ArrayList<>();

        for (int start = 0; start < sanitizedIds.size(); start += MAX_BATCH_SIZE) {
            List<String> batchIds = sanitizedIds.subList(
                    start,
                    Math.min(start + MAX_BATCH_SIZE, sanitizedIds.size())
            );
            List<Message> messages = new ArrayList<>(batchIds.size());
            for (String fid : batchIds) {
                messages.add(buildMessage(fid, title, body, safeData));
            }

            try {
                BatchResponse batchResponse = messaging.sendEach(messages);
                List<SendResponse> responses = batchResponse.getResponses();
                for (int i = 0; i < batchIds.size(); i++) {
                    SendResponse sendResponse = i < responses.size() ? responses.get(i) : null;
                    if (sendResponse != null && sendResponse.isSuccessful()) {
                        acceptedCount++;
                        if (primaryMessageId == null) {
                            primaryMessageId = sendResponse.getMessageId();
                        }
                    } else {
                        failureCount++;
                        FirebaseMessagingException ex = sendResponse != null ? sendResponse.getException() : null;
                        MessagingErrorCode errorCode = ex != null ? ex.getMessagingErrorCode() : null;
                        if (errorCode == MessagingErrorCode.UNREGISTERED
                                || errorCode == MessagingErrorCode.INVALID_ARGUMENT) {
                            unregisteredIds.add(batchIds.get(i));
                        }
                        log.warn("FCM dispatch rejected for an installation (errorCode={}).", errorCode);
                    }
                }
            } catch (FirebaseMessagingException ex) {
                failureCount += batchIds.size();
                log.warn("FCM batch send failed (errorCode={}).", ex.getMessagingErrorCode());
            } catch (RuntimeException ex) {
                failureCount += batchIds.size();
                log.warn("FCM batch send encountered an unexpected error ({}).", ex.getClass().getSimpleName());
            }
        }

        NotificationDeliveryStatus status;
        if (acceptedCount > 0 && failureCount == 0) {
            status = NotificationDeliveryStatus.ACCEPTED_BY_FCM;
        } else if (acceptedCount > 0) {
            status = NotificationDeliveryStatus.PARTIALLY_ACCEPTED;
        } else {
            status = NotificationDeliveryStatus.FAILED;
        }

        return new FcmDispatchResult(
                status,
                primaryMessageId,
                Collections.unmodifiableList(unregisteredIds),
                acceptedCount,
                failureCount
        );
    }

    private Message buildMessage(
            String fid,
            String title,
            String body,
            Map<String, String> data) {

        Message.Builder builder = Message.builder()
                .setFid(fid)
                .setNotification(Notification.builder()
                        .setTitle(title)
                        .setBody(body)
                        .build())
                .setAndroidConfig(AndroidConfig.builder()
                        .setNotification(AndroidNotification.builder()
                                .setChannelId(ANDROID_CHANNEL_ID)
                                .build())
                        .build());

        if (!data.isEmpty()) {
            builder.putAllData(data);
        }
        return builder.build();
    }

    private Map<String, String> sanitizeData(Map<String, String> data) {
        if (data == null || data.isEmpty()) {
            return Map.of();
        }
        Map<String, String> copy = new LinkedHashMap<>();
        data.forEach((key, value) -> {
            if (key != null && !key.isBlank() && value != null) {
                copy.put(key, value);
            }
        });
        return copy;
    }
}
