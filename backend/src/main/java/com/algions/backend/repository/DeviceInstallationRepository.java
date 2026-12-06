package com.algions.backend.repository;

import com.algions.backend.entity.DeviceInstallation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DeviceInstallationRepository extends JpaRepository<DeviceInstallation, UUID> {

    Optional<DeviceInstallation> findByInstallationId(String installationId);

    Optional<DeviceInstallation> findByInstallationIdAndTeacher_Id(String installationId, UUID teacherId);

    List<DeviceInstallation> findByTeacher_IdAndActiveTrue(UUID teacherId);

    boolean existsByTeacher_IdAndActiveTrue(UUID teacherId);

    @Modifying
    @Query("update DeviceInstallation d set d.active = false, d.updatedAt = :updatedAt where d.installationId in :ids")
    int deactivateByInstallationIds(@Param("ids") Collection<String> ids, @Param("updatedAt") Instant updatedAt);
}
