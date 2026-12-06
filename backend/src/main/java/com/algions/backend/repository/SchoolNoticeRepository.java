package com.algions.backend.repository;

import com.algions.backend.entity.SchoolNotice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SchoolNoticeRepository extends JpaRepository<SchoolNotice, UUID> {

    @Query("""
            select n from SchoolNotice n
            where n.recipient.id = :recipientId
              and n.active = true
              and (n.expiresAt is null or n.expiresAt > :now)
            order by n.publishedAt desc
            """)
    List<SchoolNotice> findActiveForRecipient(@Param("recipientId") UUID recipientId, @Param("now") Instant now);

    @Query("""
            select n from SchoolNotice n
            where n.id = :noticeId
              and n.recipient.id = :recipientId
              and n.active = true
              and (n.expiresAt is null or n.expiresAt > :now)
            """)
    Optional<SchoolNotice> findActiveByIdAndRecipient(
            @Param("noticeId") UUID noticeId,
            @Param("recipientId") UUID recipientId,
            @Param("now") Instant now
    );

    boolean existsByRecipient_IdAndSeedKey(UUID recipientId, String seedKey);
}
