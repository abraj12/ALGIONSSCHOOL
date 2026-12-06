package com.algions.backend.controller;

import com.algions.backend.dto.notifications.DeviceInstallationResponse;
import com.algions.backend.dto.notifications.OperationStatusResponse;
import com.algions.backend.dto.notifications.RegisterInstallationRequest;
import com.algions.backend.dto.notifications.UnregisterInstallationRequest;
import com.algions.backend.service.DeviceInstallationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/devices/fcm-installations")
public class DeviceInstallationController {

    private final DeviceInstallationService deviceInstallationService;

    public DeviceInstallationController(DeviceInstallationService deviceInstallationService) {
        this.deviceInstallationService = deviceInstallationService;
    }

    @PostMapping
    public ResponseEntity<DeviceInstallationResponse> registerInstallation(
            @Valid @RequestBody RegisterInstallationRequest request,
            Authentication authentication) {

        return ResponseEntity.ok(
                deviceInstallationService.registerInstallation(authentication.getName(), request)
        );
    }

    @DeleteMapping
    public ResponseEntity<OperationStatusResponse> unregisterInstallation(
            @Valid @RequestBody UnregisterInstallationRequest request,
            Authentication authentication) {

        return ResponseEntity.ok(
                deviceInstallationService.unregisterInstallation(authentication.getName(), request)
        );
    }
}
