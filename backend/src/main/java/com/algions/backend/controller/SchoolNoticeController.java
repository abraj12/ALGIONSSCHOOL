package com.algions.backend.controller;

import com.algions.backend.dto.notices.SchoolNoticeResponse;
import com.algions.backend.service.SchoolNoticeService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notices")
public class SchoolNoticeController {

    private final SchoolNoticeService schoolNoticeService;

    public SchoolNoticeController(SchoolNoticeService schoolNoticeService) {
        this.schoolNoticeService = schoolNoticeService;
    }

    @GetMapping
    public ResponseEntity<List<SchoolNoticeResponse>> getNotices(Authentication authentication) {
        return ResponseEntity.ok(
                schoolNoticeService.getNotices(authentication.getName())
        );
    }

    @GetMapping("/{noticeId}")
    public ResponseEntity<SchoolNoticeResponse> getNotice(
            @PathVariable UUID noticeId,
            Authentication authentication) {

        return ResponseEntity.ok(
                schoolNoticeService.getNotice(authentication.getName(), noticeId)
        );
    }
}
