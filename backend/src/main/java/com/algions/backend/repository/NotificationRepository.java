package com.algions.backend.repository;

import com.algions.backend.entity.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    Page<Notification> findByRecipient_IdOrderByCreatedAtDesc(UUID recipientId, Pageable pageable);

    Page<Notification> findByRecipient_IdAndReadFalseOrderByCreatedAtDesc(UUID recipientId, Pageable pageable);

    Optional<Notification> findByIdAndRecipient_Id(UUID id, UUID recipientId);

    Optional<Notification> findByRecipient_IdAndDeduplicationKey(UUID recipientId, String deduplicationKey);

    long countByRecipient_IdAndReadFalse(UUID recipientId);

    long countByRecipient_Id(UUID recipientId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Notification n set n.read = true, n.readAt = :readAt where n.recipient.id = :recipientId and n.read = false")
    int markAllReadForRecipient(@Param("recipientId") UUID recipientId, @Param("readAt") Instant readAt);
}
