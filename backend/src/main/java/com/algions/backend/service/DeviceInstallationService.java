package com.algions.backend.service;

import com.algions.backend.dto.notifications.DeviceInstallationResponse;
import com.algions.backend.dto.notifications.OperationStatusResponse;
import com.algions.backend.dto.notifications.RegisterInstallationRequest;
import com.algions.backend.dto.notifications.UnregisterInstallationRequest;
import com.algions.backend.entity.DeviceInstallation;
import com.algions.backend.entity.Teacher;
import com.algions.backend.repository.DeviceInstallationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeviceInstallationService {

    private final DeviceInstallationRepository deviceInstallationRepository;
    private final TeacherLookupService teacherLookupService;

    public DeviceInstallationService(
            DeviceInstallationRepository deviceInstallationRepository,
            TeacherLookupService teacherLookupService) {
        this.deviceInstallationRepository = deviceInstallationRepository;
        this.teacherLookupService = teacherLookupService;
    }

    /**
     * Upserts the Firebase Installation ID and binds ownership exclusively to
     * the currently authenticated teacher (preventing delivery to a previous user).
     */
    @Transactional
    public DeviceInstallationResponse registerInstallation(
            String teacherEmail,
            RegisterInstallationRequest request) {

        Teacher teacher = teacherLookupService.requireActiveTeacherByEmail(teacherEmail);
        DeviceInstallation installation = deviceInstallationRepository
                .findByInstallationId(request.installationId())
                .orElseGet(DeviceInstallation::new);

        installation.setTeacher(teacher);
        installation.setInstallationId(request.installationId());
        installation.setPlatform(request.platform());
        installation.setAppVersion(request.appVersion());
        installation.setActive(true);

        DeviceInstallation saved = deviceInstallationRepository.save(installation);
        return toResponse(saved);
    }

    /**
     * Deactivates the installation only if it belongs to the signed-in teacher.
     * Already-absent or other-teacher entries return idempotent success without
     * mutating another teacher's registration.
     */
    @Transactional
    public OperationStatusResponse unregisterInstallation(
            String teacherEmail,
            UnregisterInstallationRequest request) {

        Teacher teacher = teacherLookupService.requireActiveTeacherByEmail(teacherEmail);
        deviceInstallationRepository
                .findByInstallationIdAndTeacher_Id(request.installationId(), teacher.getId())
                .ifPresent(installation -> {
                    if (installation.isActive()) {
                        installation.setActive(false);
                        deviceInstallationRepository.save(installation);
                    }
                });

        return new OperationStatusResponse(true, "Device installation unregistered");
    }

    @Transactional(readOnly = true)
    public boolean hasActiveInstallation(String teacherEmail) {
        Teacher teacher = teacherLookupService.requireActiveTeacherByEmail(teacherEmail);
        return deviceInstallationRepository.existsByTeacher_IdAndActiveTrue(teacher.getId());
    }

    private DeviceInstallationResponse toResponse(DeviceInstallation entity) {
        return new DeviceInstallationResponse(
                entity.getId(),
                maskInstallationId(entity.getInstallationId()),
                entity.getPlatform(),
                entity.getAppVersion(),
                entity.isActive(),
                entity.getUpdatedAt()
        );
    }

    private String maskInstallationId(String installationId) {
        if (installationId == null || installationId.length() <= 8) {
            return "****";
        }
        return installationId.substring(0, 4)
                + "…"
                + installationId.substring(installationId.length() - 4);
    }
}
